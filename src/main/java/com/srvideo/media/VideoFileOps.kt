// Copyright (C) 2026 Sanggi18
// SPDX-License-Identifier: GPL-3.0-or-later

package com.srvideo.media

import android.content.Context
import android.content.Intent
import android.media.MediaScannerConnection
import android.net.Uri
import android.provider.MediaStore
import androidx.core.content.FileProvider
import java.io.File

object VideoFileOps {
    fun renameTarget(context: Context, target: SelectionTarget, rawNewName: String): Boolean {
        val clean = rawNewName.trim().replace('/', '_').replace('\\', '_')
        if (clean.isEmpty()) return false
        return when (target) {
            is SelectionTarget.FolderTarget -> {
                val src = File(target.folder.path)
                val parent = src.parentFile ?: return false
                val dst = File(parent, clean)
                if (dst.exists()) return false
                val ok = src.renameTo(dst)
                if (ok) {
                    MediaScannerConnection.scanFile(
                        context,
                        arrayOf(src.absolutePath, dst.absolutePath),
                        null,
                        null
                    )
                }
                ok
            }
            is SelectionTarget.VideoTarget -> {
                val src = File(target.video.path)
                val parent = src.parentFile ?: return false
                val ext = src.extension
                val finalName = if (clean.contains('.') || ext.isEmpty()) clean else "$clean.$ext"
                val dst = File(parent, finalName)
                if (dst.exists()) return false
                val ok = src.renameTo(dst)
                if (ok) {
                    MediaScannerConnection.scanFile(
                        context,
                        arrayOf(src.absolutePath, dst.absolutePath),
                        arrayOf("video/*"),
                        null
                    )
                }
                ok
            }
        }
    }

    fun deleteTarget(context: Context, target: SelectionTarget): Boolean {
        return when (target) {
            is SelectionTarget.VideoTarget -> deleteSingleVideo(context, target.video)
            is SelectionTarget.FolderTarget -> {
                var deletedAny = false
                for (video in target.folder.videos) {
                    if (deleteSingleVideo(context, video)) deletedAny = true
                }
                val dir = File(target.folder.path)
                if (dir.exists() && dir.isDirectory && dir.listFiles().isNullOrEmpty()) {
                    dir.delete()
                }
                deletedAny
            }
        }
    }

    private fun deleteSingleVideo(context: Context, video: VideoItem): Boolean {
        val file = File(video.path)
        var ok = if (file.exists()) file.delete() else false
        if (!ok && video.contentUri.scheme == "content") {
            ok = try {
                context.contentResolver.delete(video.contentUri, null, null) > 0
            } catch (_: Exception) {
                false
            }
        } else if (ok) {
            runCatching {
                context.contentResolver.delete(
                    MediaStore.Video.Media.EXTERNAL_CONTENT_URI,
                    "${MediaStore.Video.Media.DATA}=?",
                    arrayOf(video.path)
                )
            }
        }
        return ok
    }

    fun shareTarget(context: Context, target: SelectionTarget): Boolean {
        val authority = "${context.packageName}.fileprovider"
        val uris = ArrayList<Uri>()
        when (target) {
            is SelectionTarget.VideoTarget -> {
                toShareUri(context, authority, target.video)?.let { uris.add(it) }
            }
            is SelectionTarget.FolderTarget -> {
                for (video in target.folder.videos) {
                    toShareUri(context, authority, video)?.let { uris.add(it) }
                }
            }
        }
        if (uris.isEmpty()) return false
        val intent = if (uris.size == 1) {
            Intent(Intent.ACTION_SEND).apply {
                type = "video/*"
                putExtra(Intent.EXTRA_STREAM, uris[0])
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
        } else {
            Intent(Intent.ACTION_SEND_MULTIPLE).apply {
                type = "video/*"
                putParcelableArrayListExtra(Intent.EXTRA_STREAM, uris)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
        }
        context.startActivity(Intent.createChooser(intent, null).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        return true
    }

    private fun toShareUri(context: Context, authority: String, video: VideoItem): Uri? {
        val file = File(video.path)
        return try {
            if (file.exists()) FileProvider.getUriForFile(context, authority, file)
            else if (video.contentUri.scheme == "content") video.contentUri
            else null
        } catch (_: Exception) {
            if (video.contentUri.scheme == "content") video.contentUri else null
        }
    }
}
