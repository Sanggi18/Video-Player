// Copyright (C) 2026 Sanggi18
// SPDX-License-Identifier: GPL-3.0-or-later

package com.srvideo

import android.Manifest
import android.app.PictureInPictureParams
import android.content.Context
import android.content.Intent
import android.content.pm.ActivityInfo
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Environment
import android.provider.OpenableColumns
import android.util.Rational
import androidx.activity.ComponentActivity
import androidx.activity.compose.LocalActivityResultRegistryOwner
import androidx.activity.compose.LocalOnBackPressedDispatcherOwner
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.srvideo.media.VideoFormatters
import com.srvideo.media.VideoItem
import com.srvideo.settings.AppLocaleManager
import com.srvideo.ui.HomeScreen
import com.srvideo.ui.PlayerScreen
import com.srvideo.ui.SettingsScreen
import com.srvideo.ui.VaultScreen
import com.srvideo.ui.theme.SRVideoTheme
import kotlinx.coroutines.delay

class MainActivity : ComponentActivity() {
    private lateinit var viewModel: VideoViewModel
    private val inPipMode = mutableStateOf(false)
    private var lastAllFilesAccess: Boolean = false

    override fun attachBaseContext(base: Context) {
        super.attachBaseContext(AppLocaleManager.wrapBaseContext(base))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        viewModel = ViewModelProvider(this)[VideoViewModel::class.java]
        lastAllFilesAccess = hasAllFilesPermission()
        handleExternalIntent(intent)

        setContent {
            val settings by viewModel.settings.collectAsStateWithLifecycle()
            val activePlaylist by viewModel.activePlaylist.collectAsStateWithLifecycle()
            val activeIndex by viewModel.activeIndex.collectAsStateWithLifecycle()
            val currentVideo = activePlaylist.getOrNull(activeIndex)
            val currentConfig = LocalConfiguration.current

            val localizedContext = remember(settings.languageCode, currentConfig) {
                AppLocaleManager.createLocalizedContext(this@MainActivity, settings.languageCode)
            }
            var showSettings by rememberSaveable { mutableStateOf(false) }
            var showVault by rememberSaveable { mutableStateOf(false) }

            val readPerm = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                Manifest.permission.READ_MEDIA_VIDEO
            } else {
                Manifest.permission.READ_EXTERNAL_STORAGE
            }
            var hasPermission by remember {
                mutableStateOf(
                    ContextCompat.checkSelfPermission(this, readPerm) == PackageManager.PERMISSION_GRANTED
                )
            }
            val permissionLauncher = rememberLauncherForActivityResult(
                ActivityResultContracts.RequestPermission()
            ) { granted ->
                hasPermission = granted
                if (granted) viewModel.refreshLibrary()
            }

            LaunchedEffect(Unit) {
                if (!hasPermission) {
                    permissionLauncher.launch(readPerm)
                } else if (viewModel.folders.value.isEmpty()) {
                    viewModel.refreshLibrary()
                }
            }

            LaunchedEffect(currentVideo == null) {
                if (currentVideo == null) {
                    requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
                    WindowCompat.getInsetsController(window, window.decorView)
                        .show(WindowInsetsCompat.Type.systemBars())
                    ViewCompat.requestApplyInsets(window.decorView)
                    delay(180L)
                    ViewCompat.requestApplyInsets(window.decorView)
                    delay(180L)
                    ViewCompat.requestApplyInsets(window.decorView)
                }
            }

            CompositionLocalProvider(
                LocalContext provides localizedContext,
                LocalConfiguration provides localizedContext.resources.configuration,
                LocalActivityResultRegistryOwner provides this@MainActivity,
                LocalOnBackPressedDispatcherOwner provides this@MainActivity
            ) {
                SRVideoTheme(themeMode = settings.themeMode) {
                    when {
                        currentVideo != null -> {
                            PlayerScreen(
                                viewModel = viewModel,
                                video = currentVideo,
                                hasPrevious = activeIndex > 0,
                                hasNext = activeIndex < activePlaylist.lastIndex,
                                isInPipMode = inPipMode.value,
                                onEnterPip = ::triggerPip,
                                onBack = { viewModel.closePlayer() }
                            )
                        }
                        showVault -> {
                            VaultScreen(
                                viewModel = viewModel,
                                onBack = { showVault = false }
                            )
                        }
                        showSettings -> {
                            SettingsScreen(
                                settingsStore = viewModel.settingsStore,
                                onOpenVault = { showVault = true },
                                onLanguageChanged = { recreate() },
                                onBack = { showSettings = false }
                            )
                        }
                        else -> {
                            HomeScreen(
                                viewModel = viewModel,
                                hasPermission = hasPermission,
                                onRequestPermission = { permissionLauncher.launch(readPerm) },
                                onSettingsClick = { showSettings = true }
                            )
                        }
                    }
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        val readPerm = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            Manifest.permission.READ_MEDIA_VIDEO
        } else {
            Manifest.permission.READ_EXTERNAL_STORAGE
        }
        val granted = ContextCompat.checkSelfPermission(this, readPerm) == PackageManager.PERMISSION_GRANTED
        val currentAllFiles = hasAllFilesPermission()
        val allFilesChanged = currentAllFiles != lastAllFilesAccess
        lastAllFilesAccess = currentAllFiles
        if (granted && viewModel.activeIndex.value < 0 && (viewModel.folders.value.isEmpty() || allFilesChanged)) {
            viewModel.refreshLibrary(showSpinner = false)
        }
    }

    private fun hasAllFilesPermission(): Boolean {
        return Build.VERSION.SDK_INT < Build.VERSION_CODES.R || Environment.isExternalStorageManager()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleExternalIntent(intent)
    }

    override fun onPictureInPictureModeChanged(
        isInPictureInPictureMode: Boolean,
        newConfig: Configuration
    ) {
        super.onPictureInPictureModeChanged(isInPictureInPictureMode, newConfig)
        inPipMode.value = isInPictureInPictureMode
    }

    private fun triggerPip(width: Int, height: Int) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val w = width.coerceAtLeast(16)
        val h = height.coerceAtLeast(9)
        val ratio = Rational(w, h).let {
            val f = it.toFloat()
            when {
                f > 2.38f -> Rational(238, 100)
                f < 0.42f -> Rational(42, 100)
                else -> it
            }
        }
        val params = PictureInPictureParams.Builder()
            .setAspectRatio(ratio)
            .build()
        enterPictureInPictureMode(params)
    }

    private fun handleExternalIntent(intent: Intent?) {
        if (intent?.action != Intent.ACTION_VIEW) return
        val uri: Uri = intent.data ?: return
        val name = queryDisplayName(uri) ?: uri.lastPathSegment ?: "video.mp4"
        if (!VideoFormatters.isVideoFileName(name) && !(intent.type ?: "").startsWith("video/")) return
        viewModel.playExternal(
            VideoItem(
                id = uri.toString().hashCode().toLong(),
                nameWithExt = name,
                nameNoExt = VideoFormatters.stripExtension(name),
                path = uri.path ?: uri.toString(),
                contentUri = uri,
                folderPath = "",
                folderName = "",
                sizeBytes = 0L,
                durationMs = 0L,
                width = 0,
                height = 0
            )
        )
    }

    private fun queryDisplayName(uri: Uri): String? {
        if (uri.scheme != "content") return null
        return try {
            contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
                if (c.moveToFirst()) c.getString(0) else null
            }
        } catch (_: Exception) {
            null
        }
    }
}
