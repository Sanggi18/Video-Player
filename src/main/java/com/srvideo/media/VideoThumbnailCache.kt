// Copyright (C) 2026 Sanggi18
// SPDX-License-Identifier: GPL-3.0-or-later

package com.srvideo.media

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaMetadataRetriever
import android.os.Build
import android.util.LruCache
import android.util.Size
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.security.MessageDigest

object VideoThumbnailCache {
    private data class CachedThumb(val image: ImageBitmap, val kb: Int)

    private val cache = object : LruCache<String, CachedThumb>(24 * 1024) {
        override fun sizeOf(key: String, value: CachedThumb): Int = value.kb.coerceAtLeast(1)
    }
    private val decodeSemaphore = Semaphore(4)

    fun peek(path: String): ImageBitmap? = cache.get(path)?.image

    fun clear() {
        cache.evictAll()
    }

    suspend fun load(context: Context, video: VideoItem): ImageBitmap? {
        cache.get(video.path)?.let { return it.image }
        val appContext = context.applicationContext
        val thumbFile = diskFile(appContext, video)

        val diskImage = withContext(Dispatchers.IO) { readDiskThumb(thumbFile) }
        if (diskImage != null) {
            cache.put(video.path, diskImage)
            return diskImage.image
        }

        return decodeSemaphore.withPermit {
            cache.get(video.path)?.let { return@withPermit it.image }
            withContext(Dispatchers.IO) {
                readDiskThumb(thumbFile)?.let {
                    cache.put(video.path, it)
                    return@withContext it.image
                }
                val raw = decodeFast(appContext, video) ?: return@withContext null
                val scaled = ensureMaxThumbSize(raw, 512, 512)
                writeDiskThumb(thumbFile, scaled)
                val img = scaled.asImageBitmap()
                val kb = (scaled.allocationByteCount / 1024).coerceAtLeast(1)
                cache.put(video.path, CachedThumb(img, kb))
                img
            }
        }
    }

    private fun decodeFast(context: Context, video: VideoItem): Bitmap? {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && video.contentUri.scheme == "content") {
            val quick = try {
                context.contentResolver.loadThumbnail(video.contentUri, Size(512, 512), null)
            } catch (_: Exception) {
                null
            }
            if (quick != null) return quick
        }
        val retriever = MediaMetadataRetriever()
        return try {
            if (video.contentUri.scheme == "content") {
                retriever.setDataSource(context, video.contentUri)
            } else {
                retriever.setDataSource(video.path)
            }
            retriever.getScaledFrameAtTime(
                1_000_000L,
                MediaMetadataRetriever.OPTION_CLOSEST_SYNC,
                512,
                512
            ) ?: retriever.getFrameAtTime(0L, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
        } catch (_: Exception) {
            null
        } finally {
            runCatching { retriever.release() }
        }
    }

    private fun diskFile(context: Context, video: VideoItem): File {
        val dir = File(context.cacheDir, "thumbs").apply { if (!exists()) mkdirs() }
        val digest = MessageDigest.getInstance("SHA-256")
            .digest("${video.path}_${video.sizeBytes}".toByteArray())
        val hex = StringBuilder(32)
        for (i in 0 until 16) {
            hex.append(String.format("%02x", digest[i]))
        }
        return File(dir, "$hex.jpg")
    }

    private fun readDiskThumb(file: File): CachedThumb? {
        if (!file.isFile || file.length() <= 0L) return null
        val bmp = BitmapFactory.decodeFile(file.absolutePath) ?: return null
        val kb = (bmp.allocationByteCount / 1024).coerceAtLeast(1)
        return CachedThumb(bmp.asImageBitmap(), kb)
    }

    private fun writeDiskThumb(file: File, bitmap: Bitmap) {
        val tmp = File(file.parentFile, "${file.name}.tmp")
        try {
            FileOutputStream(tmp).use { out ->
                bitmap.compress(Bitmap.CompressFormat.JPEG, 82, out)
            }
            if (file.exists()) file.delete()
            tmp.renameTo(file)
        } catch (_: Exception) {
            tmp.delete()
        }
    }

    private fun ensureMaxThumbSize(src: Bitmap, maxW: Int, maxH: Int): Bitmap {
        if (src.width <= maxW && src.height <= maxH) return src
        val ratio = minOf(maxW.toFloat() / src.width, maxH.toFloat() / src.height)
        val w = (src.width * ratio).toInt().coerceAtLeast(1)
        val h = (src.height * ratio).toInt().coerceAtLeast(1)
        val scaled = Bitmap.createScaledBitmap(src, w, h, true)
        if (scaled != src) src.recycle()
        return scaled
    }
}
