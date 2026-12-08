// Copyright (C) 2026 Sanggi18
// SPDX-License-Identifier: GPL-3.0-or-later

package com.srvideo

import android.app.Application
import android.content.Context
import com.srvideo.media.VideoThumbnailCache
import com.srvideo.settings.AppLocaleManager
import com.srvideo.settings.SettingsStore

class VideoApp : Application() {
    val settingsStore: SettingsStore by lazy { SettingsStore(applicationContext) }

    override fun attachBaseContext(base: Context) {
        super.attachBaseContext(AppLocaleManager.wrapBaseContext(base))
    }

    override fun onTrimMemory(level: Int) {
        super.onTrimMemory(level)
        if (level >= TRIM_MEMORY_BACKGROUND) {
            VideoThumbnailCache.clear()
        }
    }
}
