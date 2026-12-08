// Copyright (C) 2026 Sanggi18
// SPDX-License-Identifier: GPL-3.0-or-later

package com.srvideo.media

import android.content.ContentUris
import android.content.Context
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Environment
import android.provider.MediaStore
import java.io.File

object VideoScanner {
    fun buildNormal(mediaItems: List<VideoItem>): List<VideoFolder> {
        val nomediaCache = HashMap<String, Boolean>()
        val byPath = LinkedHashMap<String, VideoItem>(mediaItems.size)
        mediaItems.forEach { item ->
            val hasNomedia = nomediaCache.getOrPut(item.folderPath) {
                hasNomediaInHierarchy(item.folderPath)
            }
            if (!hasHiddenSegment(item.path) && !hasNomedia) {
                byPath[item.path] = item
            }
        }
        return groupFolders(byPath.values)
    }

    fun buildAll(mediaItems: List<VideoItem>): List<VideoFolder> {
        val byPath = LinkedHashMap<String, VideoItem>(mediaItems.size + 32)
        mediaItems.forEach { item ->
            byPath[item.path] = item
        }
        @Suppress("DEPRECATION")
        val root = Environment.getExternalStorageDirectory()
        if (root.exists() && root.canRead()) {
            val extraFiles = ArrayList<File>()
            walkVideoFiles(root, extraFiles)
            for (file in extraFiles) {
                val path = file.absolutePath
                if (!byPath.containsKey(path)) {
                    byPath[path] = readVideoFile(file)
                }
            }
        }
        return groupFolders(byPath.values)
    }

    private fun groupFolders(items: Collection<VideoItem>): List<VideoFolder> {
        return items
            .groupBy { it.folderPath }
            .map { (folderPath, group) ->
                val sorted = group.sortedBy { it.nameWithExt.lowercase() }
                val folderName = File(folderPath).name.ifBlank { folderPath }
                val latestMs = sorted.maxOfOrNull { it.dateModifiedMs } ?: File(folderPath).lastModified()
                VideoFolder(
                    name = folderName,
                    path = folderPath,
                    videoCount = sorted.size,
                    totalSizeBytes = sorted.sumOf { it.sizeBytes },
                    videos = sorted,
                    lastModifiedMs = latestMs
                )
            }
            .sortedBy { it.name.lowercase() }
    }

    fun queryMediaStore(context: Context): List<VideoItem> {
        val result = ArrayList<VideoItem>()
        val projection = arrayOf(
            MediaStore.Video.Media._ID,
            MediaStore.Video.Media.DISPLAY_NAME,
            MediaStore.Video.Media.DATA,
            MediaStore.Video.Media.SIZE,
            MediaStore.Video.Media.DURATION,
            MediaStore.Video.Media.WIDTH,
            MediaStore.Video.Media.HEIGHT,
            MediaStore.Video.Media.DATE_MODIFIED
        )
        val sortOrder = "${MediaStore.Video.Media.DISPLAY_NAME} ASC"
        val cursor = try {
            context.contentResolver.query(
                MediaStore.Video.Media.EXTERNAL_CONTENT_URI,
                projection,
                null,
                null,
                sortOrder
            )
        } catch (_: Exception) {
            null
        } ?: return result

        cursor.use { c ->
            val idCol = c.getColumnIndexOrThrow(MediaStore.Video.Media._ID)
            val nameCol = c.getColumnIndexOrThrow(MediaStore.Video.Media.DISPLAY_NAME)
            val dataCol = c.getColumnIndexOrThrow(MediaStore.Video.Media.DATA)
            val sizeCol = c.getColumnIndexOrThrow(MediaStore.Video.Media.SIZE)
            val durCol = c.getColumnIndexOrThrow(MediaStore.Video.Media.DURATION)
            val wCol = c.getColumnIndexOrThrow(MediaStore.Video.Media.WIDTH)
            val hCol = c.getColumnIndexOrThrow(MediaStore.Video.Media.HEIGHT)
            val dateCol = c.getColumnIndexOrThrow(MediaStore.Video.Media.DATE_MODIFIED)

            while (c.moveToNext()) {
                val id = c.getLong(idCol)
                val path = c.getString(dataCol) ?: continue
                val file = File(path)
                val name = (c.getString(nameCol) ?: file.name).ifBlank { continue }
                if (!VideoFormatters.isVideoFileName(name)) continue
                val parent = file.parentFile ?: continue
                result.add(
                    VideoItem(
                        id = id,
                        nameWithExt = name,
                        nameNoExt = VideoFormatters.stripExtension(name),
                        path = path,
                        contentUri = ContentUris.withAppendedId(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, id),
                        folderPath = parent.absolutePath,
                        folderName = parent.name,
                        sizeBytes = c.getLong(sizeCol).coerceAtLeast(file.length()),
                        durationMs = c.getLong(durCol).coerceAtLeast(0L),
                        width = c.getInt(wCol).coerceAtLeast(0),
                        height = c.getInt(hCol).coerceAtLeast(0),
                        dateModifiedMs = (c.getLong(dateCol) * 1000L).takeIf { it > 0L } ?: file.lastModified()
                    )
                )
            }
        }
        return result
    }

    private fun walkVideoFiles(dir: File, out: MutableList<File>) {
        val children = dir.listFiles() ?: return
        for (child in children) {
            if (child.isDirectory) {
                val p = child.absolutePath
                if (p.endsWith("/Android/data") || p.endsWith("/Android/obb")) continue
                walkVideoFiles(child, out)
            } else if (child.isFile && VideoFormatters.isVideoFileName(child.name)) {
                out.add(child)
            }
        }
    }

    private fun readVideoFile(file: File): VideoItem {
        var duration = 0L
        var width = 0
        var height = 0
        val retriever = MediaMetadataRetriever()
        try {
            retriever.setDataSource(file.absolutePath)
            duration = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
            width = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)?.toIntOrNull() ?: 0
            height = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)?.toIntOrNull() ?: 0
        } catch (_: Exception) {
        } finally {
            runCatching { retriever.release() }
        }
        val parent = file.parentFile
        return VideoItem(
            id = file.absolutePath.hashCode().toLong(),
            nameWithExt = file.name,
            nameNoExt = VideoFormatters.stripExtension(file.name),
            path = file.absolutePath,
            contentUri = Uri.fromFile(file),
            folderPath = parent?.absolutePath ?: "",
            folderName = parent?.name ?: "",
            sizeBytes = file.length(),
            durationMs = duration,
            width = width,
            height = height,
            dateModifiedMs = file.lastModified()
        )
    }

    private fun hasHiddenSegment(path: String): Boolean {
        return path.split('/').any { it.startsWith(".") }
    }

    private fun hasNomediaInHierarchy(folderPath: String): Boolean {
        var current: File? = File(folderPath)
        @Suppress("DEPRECATION")
        val storageRoot = Environment.getExternalStorageDirectory().absolutePath
        while (current != null && current.absolutePath.length >= storageRoot.length) {
            if (File(current, ".nomedia").exists()) return true
            if (current.absolutePath == storageRoot) break
            current = current.parentFile
        }
        return false
    }
}
