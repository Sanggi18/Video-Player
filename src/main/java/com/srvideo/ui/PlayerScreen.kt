// Copyright (C) 2026 Sanggi18
// SPDX-License-Identifier: GPL-3.0-or-later

package com.srvideo.ui

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.pm.ActivityInfo
import android.media.AudioManager
import android.os.Build
import android.provider.Settings
import android.view.ViewGroup
import android.view.WindowManager
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AspectRatio
import androidx.compose.material.icons.rounded.BrightnessAuto
import androidx.compose.material.icons.rounded.BrightnessHigh
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PictureInPictureAlt
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.ScreenRotation
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.NightsStay
import androidx.compose.material.icons.rounded.VolumeUp
import android.os.BatteryManager
import androidx.compose.material.icons.rounded.AccessTime
import androidx.compose.material.icons.rounded.Timer
import java.text.SimpleDateFormat
import java.util.Date
import androidx.media3.ui.CaptionStyleCompat
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.VideoSize
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.SeekParameters
import androidx.media3.ui.PlayerView
import com.srvideo.R
import com.srvideo.VideoViewModel
import com.srvideo.media.ResizeOption
import com.srvideo.media.VideoFormatters
import com.srvideo.media.VideoItem
import com.srvideo.settings.DefaultRotation
import kotlinx.coroutines.delay
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

private enum class MoreMenuMode { NONE, MAIN, SPEED }

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

private fun readSystemBrightness(context: Context): Float {
    val raw = try {
        Settings.System.getInt(context.contentResolver, Settings.System.SCREEN_BRIGHTNESS, 128)
    } catch (_: Exception) {
        128
    }
    val maxVal = if (raw > 255) 4095f else 255f
    return (raw / maxVal).coerceIn(0.05f, 1f)
}

private fun formatSpeed(speed: Float): String {
    val hundredths = (speed * 100f).roundToInt()
    return when {
        hundredths % 100 == 0 -> "${hundredths / 100}x"
        hundredths % 10 == 0 -> String.format(Locale.US, "%.1fx", speed)
        else -> String.format(Locale.US, "%.2fx", speed)
    }
}

@OptIn(UnstableApi::class)
@Composable
fun PlayerScreen(
    viewModel: VideoViewModel,
    video: VideoItem,
    hasPrevious: Boolean,
    hasNext: Boolean,
    isInPipMode: Boolean,
    onEnterPip: (Int, Int) -> Unit,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val view = LocalView.current
    val activity = remember(context, view) { view.context.findActivity() ?: context.findActivity() }
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val audioManager = remember { context.applicationContext.getSystemService(Context.AUDIO_SERVICE) as AudioManager }

    val player = remember {
        val loadControl = DefaultLoadControl.Builder()
            .setBufferDurationsMs(8_000, 16_000, 500, 1_000)
            .build()
        ExoPlayer.Builder(context.applicationContext)
            .setLoadControl(loadControl)
            .build()
            .apply { setSeekParameters(SeekParameters.CLOSEST_SYNC) }
    }

    var isPlaying by remember { mutableStateOf(true) }
    var positionMs by remember { mutableLongStateOf(0L) }
    var durationMs by remember { mutableLongStateOf(0L) }
    var showControls by remember { mutableStateOf(true) }
    var isLocked by remember { mutableStateOf(false) }
    var showUnlockPopup by remember { mutableStateOf(false) }
    var isUnlockDragging by remember { mutableStateOf(false) }
    var resizeOption by remember { mutableStateOf(ResizeOption.FIT) }
    var showResizeToast by remember { mutableStateOf(false) }
    var menuMode by remember { mutableStateOf(MoreMenuMode.NONE) }
    var showInfoDialog by remember { mutableStateOf(false) }
    var nightMode by remember { mutableStateOf(false) }
    var clockBatteryText by remember { mutableStateOf("") }
    var playbackSpeed by remember { mutableFloatStateOf(1f) }
    var wasPlayingBeforeBarSeek by remember { mutableStateOf<Boolean?>(null) }
    var userRotatedManually by remember(video.contentUri) { mutableStateOf(false) }
    var isLandscape by remember(video.contentUri, settings.defaultRotation) {
        mutableStateOf(
            when (settings.defaultRotation) {
                DefaultRotation.LANDSCAPE -> true
                DefaultRotation.PORTRAIT -> false
                DefaultRotation.VIDEO -> video.width > video.height && video.width > 0
            }
        )
    }

    var seekOverlayDeltaSec by remember { mutableIntStateOf(0) }
    var lastTapSide by remember { mutableIntStateOf(0) }
    var lastDoubleTapAt by remember { mutableLongStateOf(0L) }

    var swipeSeekTargetMs by remember { mutableStateOf<Long?>(null) }
    var swipeSeekDeltaSec by remember { mutableIntStateOf(0) }

    var showBrightnessPreview by remember { mutableStateOf(false) }
    var brightnessFraction by remember { mutableFloatStateOf(settings.manualBrightness) }

    var showVolumePreview by remember { mutableStateOf(false) }
    val maxVolume = remember { audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1) }
    var volumeFraction by remember {
        mutableFloatStateOf(audioManager.getStreamVolume(AudioManager.STREAM_MUSIC) / maxVolume.toFloat())
    }

    val currentAutoBrightness by rememberUpdatedState(settings.autoBrightness)
    val currentManualBrightness by rememberUpdatedState(settings.manualBrightness)
    val currentHasNext by rememberUpdatedState(hasNext)
    val currentOnBack by rememberUpdatedState(onBack)

    fun finishOrAdvance() {
        if (currentHasNext) viewModel.playNext() else currentOnBack()
    }

    val currentDefaultRotation by rememberUpdatedState(settings.defaultRotation)
    val currentUserRotated by rememberUpdatedState(userRotatedManually)

    BackHandler(enabled = true) {
        when {
            showInfoDialog -> showInfoDialog = false
            menuMode == MoreMenuMode.SPEED -> menuMode = MoreMenuMode.MAIN
            menuMode == MoreMenuMode.MAIN -> menuMode = MoreMenuMode.NONE
            isLocked -> showUnlockPopup = true
            else -> onBack()
        }
    }

    DisposableEffect(activity) {
        val window = activity?.window
        var prevLightStatus = true
        var prevLightNav = true
        if (window != null) {
            window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            val controller = WindowCompat.getInsetsController(window, window.decorView)
            prevLightStatus = controller.isAppearanceLightStatusBars
            prevLightNav = controller.isAppearanceLightNavigationBars
            controller.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            controller.isAppearanceLightStatusBars = false
            controller.isAppearanceLightNavigationBars = false
        }
        val listener = object : Player.Listener {
            override fun onIsPlayingChanged(playing: Boolean) {
                isPlaying = playing
            }

            override fun onVideoSizeChanged(videoSize: VideoSize) {
                if (currentDefaultRotation == DefaultRotation.VIDEO &&
                    !currentUserRotated &&
                    videoSize.width > 0 &&
                    videoSize.height > 0
                ) {
                    isLandscape = videoSize.width > videoSize.height
                }
            }

            override fun onPlaybackStateChanged(playbackState: Int) {
                if (playbackState == Player.STATE_READY) {
                    durationMs = player.duration.coerceAtLeast(0L)
                } else if (playbackState == Player.STATE_ENDED) {
                    finishOrAdvance()
                }
            }
        }
        player.addListener(listener)
        onDispose {
            player.removeListener(listener)
            player.release()
            if (window != null) {
                window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                val lp = window.attributes
                lp.screenBrightness = WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE
                window.attributes = lp
                val controller = WindowCompat.getInsetsController(window, window.decorView)
                controller.isAppearanceLightStatusBars = prevLightStatus
                controller.isAppearanceLightNavigationBars = prevLightNav
                controller.show(WindowInsetsCompat.Type.systemBars())
                ViewCompat.requestApplyInsets(window.decorView)
                window.decorView.post { ViewCompat.requestApplyInsets(window.decorView) }
            }
            activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        }
    }

    LaunchedEffect(activity, showControls, isLocked, isInPipMode) {
        val window = activity?.window ?: return@LaunchedEffect
        val controller = WindowCompat.getInsetsController(window, window.decorView)
        controller.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        controller.isAppearanceLightStatusBars = false
        if (showControls && !isLocked && !isInPipMode) {
            controller.show(WindowInsetsCompat.Type.statusBars())
            controller.hide(WindowInsetsCompat.Type.navigationBars())
        } else {
            controller.hide(WindowInsetsCompat.Type.systemBars())
        }
    }

    LaunchedEffect(video.contentUri) {
        userRotatedManually = false
        player.setMediaItem(MediaItem.fromUri(video.contentUri))
        player.prepare()
        player.playWhenReady = true
    }

    LaunchedEffect(activity, settings.autoBrightness, settings.manualBrightness) {
        val window = activity?.window ?: return@LaunchedEffect
        val lp = window.attributes
        lp.screenBrightness = if (settings.autoBrightness) {
            WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE
        } else {
            settings.manualBrightness.coerceIn(0.001f, 1f)
        }
        window.attributes = lp
    }

    LaunchedEffect(activity, isLandscape) {
        activity?.requestedOrientation = if (isLandscape) {
            ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
        } else {
            ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
        }
    }

    LaunchedEffect(showControls, isInPipMode, settings.showClockBattery) {
        if (!showControls && !isInPipMode && settings.showClockBattery) {
            val bm = context.applicationContext.getSystemService(Context.BATTERY_SERVICE) as? BatteryManager
            val formatter = SimpleDateFormat("HH:mm", Locale.getDefault())
            while (true) {
                val pct = bm?.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY)?.takeIf { it in 0..100 }
                val timeStr = formatter.format(Date())
                clockBatteryText = if (pct != null) "$timeStr • $pct%" else timeStr
                delay(15_000L)
            }
        }
    }

    LaunchedEffect(player, isPlaying, showControls, isInPipMode, settings.showPlaybackTime) {
        positionMs = player.currentPosition.coerceAtLeast(0L)
        durationMs = player.duration.coerceAtLeast(0L)
        if (!isPlaying) return@LaunchedEffect
        if (showControls) {
            while (true) {
                withFrameNanos {
                    positionMs = player.currentPosition.coerceAtLeast(0L)
                    val dur = player.duration.coerceAtLeast(0L)
                    if (dur != durationMs) durationMs = dur
                }
            }
        } else if (!isInPipMode && settings.showPlaybackTime) {
            while (true) {
                delay(1_000L)
                positionMs = player.currentPosition.coerceAtLeast(0L)
                val dur = player.duration.coerceAtLeast(0L)
                if (dur != durationMs) durationMs = dur
            }
        }
    }

    LaunchedEffect(showControls, isPlaying, isLocked, menuMode, showInfoDialog) {
        if (showControls && isPlaying && !isLocked && menuMode == MoreMenuMode.NONE && !showInfoDialog) {
            delay(3_500L)
            showControls = false
        }
    }

    LaunchedEffect(seekOverlayDeltaSec) {
        if (seekOverlayDeltaSec != 0) {
            delay(1_200L)
            seekOverlayDeltaSec = 0
            lastTapSide = 0
        }
    }

    LaunchedEffect(showUnlockPopup, isUnlockDragging) {
        if (showUnlockPopup && !isUnlockDragging) {
            delay(1_600L)
            showUnlockPopup = false
        }
    }

    LaunchedEffect(showResizeToast) {
        if (showResizeToast) {
            delay(1_200L)
            showResizeToast = false
        }
    }

    val touchSlopPx = with(LocalDensity.current) { 10.dp.toPx() }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
    ) {
        AndroidView(
            factory = { ctx ->
                PlayerView(ctx).apply {
                    useController = false
                    this.player = player
                    subtitleView?.apply {
                        setApplyEmbeddedStyles(false)
                        setApplyEmbeddedFontSizes(false)
                        setStyle(
                            CaptionStyleCompat(
                                android.graphics.Color.WHITE,
                                android.graphics.Color.TRANSPARENT,
                                android.graphics.Color.TRANSPARENT,
                                CaptionStyleCompat.EDGE_TYPE_DROP_SHADOW,
                                android.graphics.Color.BLACK,
                                android.graphics.Typeface.DEFAULT_BOLD
                            )
                        )
                        setFixedTextSize(android.util.TypedValue.COMPLEX_UNIT_SP, settings.subtitleSizeSp)
                        setBottomPaddingFraction(0.06f)
                    }
                    layoutParams = ViewGroup.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.MATCH_PARENT
                    )
                }
            },
            update = { pv ->
                pv.resizeMode = resizeOption.frameMode
                pv.subtitleView?.setFixedTextSize(android.util.TypedValue.COMPLEX_UNIT_SP, settings.subtitleSizeSp)
            },
            modifier = Modifier.fillMaxSize()
        )

        val dimAlpha = if (!settings.autoBrightness && settings.manualBrightness < 0.15f) {
            ((0.15f - settings.manualBrightness) / 0.15f).coerceIn(0f, 1f) * 0.68f
        } else {
            0f
        }
        if (dimAlpha > 0f || nightMode) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Color(0xFF0E0803).copy(
                            alpha = maxOf(dimAlpha, if (nightMode) 0.42f else 0f)
                        )
                    )
            )
        }

        if (!isInPipMode) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(isLocked) {
                        detectTapGestures(
                            onTap = {
                                when {
                                    isLocked -> showUnlockPopup = !showUnlockPopup
                                    menuMode != MoreMenuMode.NONE -> menuMode = MoreMenuMode.NONE
                                    else -> showControls = !showControls
                                }
                            },
                            onDoubleTap = { offset ->
                                if (isLocked) return@detectTapGestures
                                val side = if (offset.x >= size.width / 2f) 1 else -1
                                val now = System.currentTimeMillis()
                                val accumulated = if (lastTapSide == side && now - lastDoubleTapAt < 1_500L) {
                                    seekOverlayDeltaSec + side * 5
                                } else {
                                    side * 5
                                }
                                lastTapSide = side
                                lastDoubleTapAt = now
                                seekOverlayDeltaSec = accumulated
                                val target = (player.currentPosition + side * 5_000L)
                                    .coerceIn(0L, player.duration.coerceAtLeast(0L))
                                player.seekTo(target)
                                positionMs = target
                            }
                        )
                    }
                    .pointerInput(isLocked, touchSlopPx) {
                        if (isLocked) return@pointerInput
                        awaitEachGesture {
                            val down = awaitFirstDown(requireUnconsumed = false)
                            var totalDx = 0f
                            var totalDy = 0f
                            var mode = 0
                            var startPosMs = 0L
                            var startBrightness = 0.5f
                            var startVolume = 0f
                            var dragSide = 0
                            var lastLiveSeekAt = 0L
                            var wasPlayingBeforeSwipe = false

                            while (true) {
                                val event = awaitPointerEvent()
                                val change = event.changes.firstOrNull { it.id == down.id }
                                if (change == null || !change.pressed) {
                                    if (mode == 1) {
                                        val finalTarget = swipeSeekTargetMs
                                        val dur = durationMs.coerceAtLeast(player.duration.coerceAtLeast(0L))
                                        swipeSeekTargetMs = null
                                        swipeSeekDeltaSec = 0
                                        if (finalTarget != null && dur > 0L && finalTarget >= dur - 300L) {
                                            finishOrAdvance()
                                        } else {
                                            finalTarget?.let { target ->
                                                player.seekTo(target)
                                                positionMs = target
                                            }
                                            if (wasPlayingBeforeSwipe) {
                                                player.play()
                                            }
                                        }
                                    } else if (mode == 2) {
                                        showBrightnessPreview = false
                                        showVolumePreview = false
                                    }
                                    break
                                }

                                val stepX = change.position.x - change.previousPosition.x
                                val stepY = change.position.y - change.previousPosition.y
                                totalDx += stepX
                                totalDy += stepY

                                if (mode == 0) {
                                    val absX = abs(totalDx)
                                    val absY = abs(totalDy)
                                    if (absX > touchSlopPx && absX > absY) {
                                        mode = 1
                                        startPosMs = player.currentPosition.coerceAtLeast(0L)
                                        wasPlayingBeforeSwipe = player.isPlaying || player.playWhenReady
                                        if (wasPlayingBeforeSwipe) {
                                            player.pause()
                                        }
                                        change.consume()
                                    } else if (absY > touchSlopPx && absY > absX) {
                                        mode = 2
                                        dragSide = if (down.position.x < size.width / 2f) -1 else 1
                                        if (dragSide == -1) {
                                            startBrightness = if (!currentAutoBrightness) {
                                                currentManualBrightness
                                            } else {
                                                readSystemBrightness(context)
                                            }
                                            brightnessFraction = startBrightness
                                            showBrightnessPreview = true
                                        } else {
                                            startVolume = audioManager.getStreamVolume(AudioManager.STREAM_MUSIC) / maxVolume.toFloat()
                                            volumeFraction = startVolume
                                            showVolumePreview = true
                                        }
                                        change.consume()
                                    }
                                } else if (mode == 1) {
                                    change.consume()
                                    val dur = player.duration.coerceAtLeast(0L)
                                    val spanMs = minOf(dur.coerceAtLeast(30_000L), 120_000L)
                                    val deltaMs = (totalDx / size.width.coerceAtLeast(1) * spanMs).toLong()
                                    val target = (startPosMs + deltaMs).coerceIn(0L, dur)
                                    swipeSeekTargetMs = target
                                    positionMs = target
                                    swipeSeekDeltaSec = ((target - startPosMs) / 1000L).toInt()
                                    val now = System.currentTimeMillis()
                                    if (now - lastLiveSeekAt >= 90L) {
                                        lastLiveSeekAt = now
                                        player.seekTo(target)
                                    }
                                } else if (mode == 2) {
                                    change.consume()
                                    val deltaFrac = -totalDy / (size.height * 0.65f).coerceAtLeast(200f)
                                    if (dragSide == -1) {
                                        val next = (startBrightness + deltaFrac).coerceIn(0f, 1f)
                                        brightnessFraction = next
                                        viewModel.settingsStore.setManualBrightness(next)
                                    } else {
                                        val next = (startVolume + deltaFrac).coerceIn(0f, 1f)
                                        volumeFraction = next
                                        val volIndex = (next * maxVolume).roundToInt().coerceIn(0, maxVolume)
                                        audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, volIndex, 0)
                                    }
                                }
                            }
                        }
                    }
            )

            if (swipeSeekTargetMs != null) {
                val target = swipeSeekTargetMs!!
                val sign = if (swipeSeekDeltaSec >= 0) "+" else ""
                Surface(
                    modifier = Modifier.align(Alignment.Center),
                    shape = RoundedCornerShape(16.dp),
                    color = Color.Black.copy(alpha = 0.72f)
                ) {
                    Text(
                        text = "${VideoFormatters.formatDuration(target)} ($sign${swipeSeekDeltaSec}s)",
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontWeight = FontWeight.Bold,
                            fontFeatureSettings = "tnum"
                        ),
                        color = Color.White,
                        modifier = Modifier.padding(horizontal = 18.dp, vertical = 10.dp)
                    )
                }
            } else if (seekOverlayDeltaSec != 0) {
                val isRight = seekOverlayDeltaSec > 0
                Surface(
                    modifier = Modifier
                        .align(if (isRight) Alignment.CenterEnd else Alignment.CenterStart)
                        .padding(horizontal = 40.dp),
                    shape = RoundedCornerShape(16.dp),
                    color = Color.Black.copy(alpha = 0.65f)
                ) {
                    Text(
                        text = if (isRight) "+${seekOverlayDeltaSec}s" else "${seekOverlayDeltaSec}s",
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontWeight = FontWeight.Bold,
                            fontFeatureSettings = "tnum"
                        ),
                        color = Color.White,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)
                    )
                }
            }

            if (showBrightnessPreview) {
                VerticalPreviewBar(
                    fraction = brightnessFraction,
                    icon = Icons.Rounded.BrightnessHigh,
                    modifier = Modifier
                        .align(Alignment.CenterEnd)
                        .padding(end = 28.dp)
                )
            }

            if (showVolumePreview) {
                VerticalPreviewBar(
                    fraction = volumeFraction,
                    icon = Icons.Rounded.VolumeUp,
                    modifier = Modifier
                        .align(Alignment.CenterStart)
                        .padding(start = 28.dp)
                )
            }

            if (showResizeToast) {
                Surface(
                    modifier = Modifier.align(Alignment.Center),
                    shape = RoundedCornerShape(14.dp),
                    color = Color.Black.copy(alpha = 0.68f)
                ) {
                    val label = when (resizeOption) {
                        ResizeOption.FIT -> stringResource(R.string.resize_fit)
                        ResizeOption.ZOOM -> stringResource(R.string.resize_zoom)
                        ResizeOption.STRETCH -> stringResource(R.string.resize_stretch)
                    }
                    Text(
                        text = label,
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = Color.White,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                    )
                }
            }

            if (!showControls && !isLocked && (settings.showPlaybackTime || settings.showClockBattery)) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .windowInsetsPadding(WindowInsets.safeDrawing)
                        .padding(horizontal = 16.dp, vertical = 12.dp)
                ) {
                    if (settings.showPlaybackTime) {
                        Surface(
                            modifier = Modifier.align(Alignment.TopStart),
                            shape = RoundedCornerShape(10.dp),
                            color = Color.Black.copy(alpha = 0.45f),
                            tonalElevation = 0.dp,
                            shadowElevation = 0.dp
                        ) {
                            Text(
                                text = "${VideoFormatters.formatDuration(positionMs)} / ${VideoFormatters.formatDuration(durationMs)}",
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontWeight = FontWeight.SemiBold,
                                    fontFeatureSettings = "tnum"
                                ),
                                color = Color.White,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                    }

                    if (settings.showClockBattery && clockBatteryText.isNotEmpty()) {
                        Surface(
                            modifier = Modifier.align(Alignment.TopEnd),
                            shape = RoundedCornerShape(10.dp),
                            color = Color.Black.copy(alpha = 0.45f),
                            tonalElevation = 0.dp,
                            shadowElevation = 0.dp
                        ) {
                            Text(
                                text = clockBatteryText,
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontWeight = FontWeight.SemiBold,
                                    fontFeatureSettings = "tnum"
                                ),
                                color = Color.White,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                    }
                }
            }

            AnimatedVisibility(
                visible = showControls && !isLocked,
                enter = fadeIn(),
                exit = fadeOut()
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                0.0f to Color.Black.copy(alpha = 0.68f),
                                0.28f to Color.Transparent,
                                0.70f to Color.Transparent,
                                1.0f to Color.Black.copy(alpha = 0.74f)
                            )
                        )
                        .windowInsetsPadding(WindowInsets.safeDrawing)
                        .padding(horizontal = 16.dp, vertical = 10.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        PlayerCircleButton(onClick = onBack) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                contentDescription = stringResource(R.string.back),
                                tint = Color.White
                            )
                        }

                        Row(
                            modifier = Modifier.weight(1f),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Surface(
                                modifier = Modifier
                                    .weight(1f, fill = false)
                                    .height(38.dp),
                                shape = RoundedCornerShape(19.dp),
                                color = Color.White.copy(alpha = 0.16f)
                            ) {
                                Box(
                                    modifier = Modifier.padding(horizontal = 14.dp),
                                    contentAlignment = Alignment.CenterStart
                                ) {
                                    Text(
                                        text = video.nameNoExt,
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                        color = Color.White,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }

                        PlayerCircleButton(
                            onClick = {
                                if (settings.autoBrightness) {
                                    val current = readSystemBrightness(context)
                                    brightnessFraction = current
                                    viewModel.settingsStore.setManualBrightness(current)
                                } else {
                                    viewModel.settingsStore.setAutoBrightness(true)
                                }
                            }
                        ) {
                            Icon(
                                imageVector = if (settings.autoBrightness) Icons.Rounded.BrightnessAuto else Icons.Rounded.BrightnessHigh,
                                contentDescription = stringResource(
                                    if (settings.autoBrightness) R.string.brightness_auto else R.string.brightness_manual
                                ),
                                tint = Color.White
                            )
                        }

                        PlayerCircleButton(
                            onClick = {
                                userRotatedManually = true
                                isLandscape = !isLandscape
                            }
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.ScreenRotation,
                                contentDescription = stringResource(R.string.rotate_screen),
                                tint = Color.White
                            )
                        }

                        PlayerCircleButton(
                            onClick = {
                                menuMode = if (menuMode == MoreMenuMode.NONE) MoreMenuMode.MAIN else MoreMenuMode.NONE
                            }
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.MoreVert,
                                contentDescription = stringResource(R.string.playback_speed),
                                tint = Color.White
                            )
                        }
                    }

                    Column(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        RoundedProgressBar(
                            positionProvider = { swipeSeekTargetMs ?: positionMs },
                            durationMs = durationMs,
                            onSeekPreview = {
                                if (wasPlayingBeforeBarSeek == null) {
                                    val playing = player.isPlaying || player.playWhenReady
                                    wasPlayingBeforeBarSeek = playing
                                    if (playing) player.pause()
                                }
                                player.seekTo(it)
                                positionMs = it
                            },
                            onSeek = { targetMs ->
                                val dur = durationMs.coerceAtLeast(player.duration.coerceAtLeast(0L))
                                if (dur > 0L && targetMs >= dur - 300L) {
                                    wasPlayingBeforeBarSeek = null
                                    finishOrAdvance()
                                } else {
                                    player.seekTo(targetMs)
                                    positionMs = targetMs
                                    if (wasPlayingBeforeBarSeek == true) {
                                        player.play()
                                    }
                                    wasPlayingBeforeBarSeek = null
                                }
                            }
                        )

                        Box(
                            modifier = Modifier.fillMaxWidth(),
                            contentAlignment = Alignment.Center
                        ) {
                            PlayerCircleButton(
                                modifier = Modifier.align(Alignment.CenterStart),
                                onClick = {
                                    menuMode = MoreMenuMode.NONE
                                    isLocked = true
                                    showControls = false
                                    showUnlockPopup = true
                                }
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Lock,
                                    contentDescription = stringResource(R.string.lock_screen),
                                    tint = Color.White
                                )
                            }

                            Row(
                                modifier = Modifier.align(Alignment.Center),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(16.dp)
                            ) {
                                PlayerCircleButton(
                                    enabled = hasPrevious,
                                    onClick = viewModel::playPrevious
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.SkipPrevious,
                                        contentDescription = stringResource(R.string.previous_video),
                                        tint = if (hasPrevious) Color.White else Color.White.copy(alpha = 0.35f),
                                        modifier = Modifier.size(26.dp)
                                    )
                                }

                                Surface(
                                    modifier = Modifier
                                        .size(50.dp)
                                        .clip(CircleShape)
                                        .clickable {
                                            if (player.isPlaying) player.pause() else player.play()
                                        },
                                    shape = CircleShape,
                                    color = Color.White.copy(alpha = 0.24f)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                            contentDescription = stringResource(R.string.play_pause),
                                            tint = Color.White,
                                            modifier = Modifier.size(30.dp)
                                        )
                                    }
                                }

                                PlayerCircleButton(
                                    enabled = hasNext,
                                    onClick = viewModel::playNext
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.SkipNext,
                                        contentDescription = stringResource(R.string.next_video),
                                        tint = if (hasNext) Color.White else Color.White.copy(alpha = 0.35f),
                                        modifier = Modifier.size(26.dp)
                                    )
                                }
                            }

                            Row(
                                modifier = Modifier.align(Alignment.CenterEnd),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                                    PlayerCircleButton(
                                        onClick = {
                                            val format = player.videoFormat
                                            onEnterPip(format?.width ?: video.width, format?.height ?: video.height)
                                        }
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.PictureInPictureAlt,
                                            contentDescription = stringResource(R.string.pip_mode),
                                            tint = Color.White
                                        )
                                    }
                                }
                                PlayerCircleButton(
                                    onClick = {
                                        val values = ResizeOption.entries
                                        resizeOption = values[(resizeOption.ordinal + 1) % values.size]
                                        showResizeToast = true
                                    }
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.AspectRatio,
                                        contentDescription = stringResource(R.string.resize_fit),
                                        tint = Color.White
                                    )
                                }
                            }
                        }
                    }
                }
            }

            if (menuMode != MoreMenuMode.NONE) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .pointerInput(Unit) {
                            detectTapGestures { menuMode = MoreMenuMode.NONE }
                        }
                )
            }

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .windowInsetsPadding(WindowInsets.safeDrawing)
                    .padding(top = 54.dp, end = 16.dp),
                contentAlignment = Alignment.TopEnd
            ) {
                AnimatedVisibility(
                    visible = menuMode != MoreMenuMode.NONE,
                    enter = fadeIn(tween(140, easing = FastOutSlowInEasing)) +
                        scaleIn(
                            initialScale = 0.92f,
                            transformOrigin = TransformOrigin(1f, 0f),
                            animationSpec = tween(160, easing = FastOutSlowInEasing)
                        ),
                    exit = fadeOut(tween(110)) +
                        scaleOut(
                            targetScale = 0.92f,
                            transformOrigin = TransformOrigin(1f, 0f),
                            animationSpec = tween(110)
                        )
                ) {
                    AnimatedContent(
                        targetState = menuMode,
                        transitionSpec = {
                            fadeIn(tween(140)) togetherWith fadeOut(tween(100))
                        },
                        label = "moreMenuContent"
                    ) { mode ->
                        when (mode) {
                            MoreMenuMode.MAIN -> {
                                Column(
                                    modifier = Modifier.width(IntrinsicSize.Max),
                                    verticalArrangement = Arrangement.spacedBy(3.dp)
                                ) {
                                    PlayerMenuOptionCard(
                                        icon = Icons.Rounded.Speed,
                                        label = stringResource(R.string.playback_speed),
                                        trailingText = formatSpeed(playbackSpeed),
                                        shape = RoundedCornerShape(
                                            topStart = 18.dp,
                                            topEnd = 18.dp,
                                            bottomStart = 4.dp,
                                            bottomEnd = 4.dp
                                        ),
                                        onClick = { menuMode = MoreMenuMode.SPEED }
                                    )
                                    PlayerMenuOptionCard(
                                        icon = Icons.Rounded.NightsStay,
                                        label = stringResource(R.string.night_mode),
                                        trailingText = null,
                                        active = nightMode,
                                        shape = RoundedCornerShape(4.dp),
                                        onClick = { nightMode = !nightMode }
                                    )
                                    PlayerMenuOptionCard(
                                        icon = Icons.Rounded.AccessTime,
                                        label = stringResource(R.string.show_clock_battery),
                                        trailingText = null,
                                        active = settings.showClockBattery,
                                        shape = RoundedCornerShape(4.dp),
                                        onClick = { viewModel.settingsStore.setShowClockBattery(!settings.showClockBattery) }
                                    )
                                    PlayerMenuOptionCard(
                                        icon = Icons.Rounded.Timer,
                                        label = stringResource(R.string.show_playback_time),
                                        trailingText = null,
                                        active = settings.showPlaybackTime,
                                        shape = RoundedCornerShape(4.dp),
                                        onClick = { viewModel.settingsStore.setShowPlaybackTime(!settings.showPlaybackTime) }
                                    )
                                    PlayerMenuOptionCard(
                                        icon = Icons.Rounded.Info,
                                        label = stringResource(R.string.video_info),
                                        trailingText = null,
                                        shape = RoundedCornerShape(
                                            topStart = 4.dp,
                                            topEnd = 4.dp,
                                            bottomStart = 18.dp,
                                            bottomEnd = 18.dp
                                        ),
                                        onClick = {
                                            menuMode = MoreMenuMode.NONE
                                            showInfoDialog = true
                                        }
                                    )
                                }
                            }
                            MoreMenuMode.SPEED -> {
                                PlayerSpeedCard(
                                    speed = playbackSpeed,
                                    onSpeedChange = { speed ->
                                        playbackSpeed = speed
                                        player.setPlaybackSpeed(speed)
                                    }
                                )
                            }
                            MoreMenuMode.NONE -> Unit
                        }
                    }
                }
            }

            AnimatedVisibility(
                visible = isLocked && showUnlockPopup,
                enter = fadeIn(tween(140)),
                exit = fadeOut(tween(140)),
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .windowInsetsPadding(WindowInsets.safeDrawing)
                    .padding(bottom = 28.dp)
            ) {
                SlideToUnlockPopup(
                    onDragStateChange = { isUnlockDragging = it },
                    onUnlocked = {
                        isUnlockDragging = false
                        isLocked = false
                        showUnlockPopup = false
                        showControls = true
                    }
                )
            }
        }
    }

    if (showInfoDialog) {
        val format = player.videoFormat
        val w = format?.width?.takeIf { it > 0 } ?: video.width
        val h = format?.height?.takeIf { it > 0 } ?: video.height
        val dur = if (durationMs > 0L) durationMs else video.durationMs
        AlertDialog(
            onDismissRequest = { showInfoDialog = false },
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            shape = RoundedCornerShape(24.dp),
            title = {
                Text(
                    text = stringResource(R.string.video_info),
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.SemiBold)
                )
            },
            text = {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    PlayerInfoLine(stringResource(R.string.info_name), video.nameWithExt)
                    if (video.sizeBytes > 0L) {
                        PlayerInfoLine(stringResource(R.string.info_size), VideoFormatters.formatSize(video.sizeBytes))
                    }
                    PlayerInfoLine(stringResource(R.string.info_quality), VideoFormatters.formatQuality(w, h))
                    PlayerInfoLine(stringResource(R.string.info_duration), VideoFormatters.formatDuration(dur))
                    PlayerInfoLine(stringResource(R.string.info_path), video.path)
                }
            },
            confirmButton = {}
        )
    }
}

@Composable
private fun PlayerSpeedCard(
    speed: Float,
    onSpeedChange: (Float) -> Unit
) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        tonalElevation = 0.dp,
        shadowElevation = 0.dp,
        modifier = Modifier.width(248.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(R.string.playback_speed),
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = formatSpeed(speed),
                    style = MaterialTheme.typography.titleSmall.copy(
                        fontWeight = FontWeight.Bold,
                        fontFeatureSettings = "tnum"
                    ),
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .clickable { onSpeedChange(1.0f) }
                        .padding(horizontal = 6.dp, vertical = 2.dp)
                )
            }
            CompactSlider(
                value = speed,
                valueRange = 0.25f..3.0f,
                onValueChange = { raw ->
                    val snapped = (raw * 20f).roundToInt() / 20f
                    onSpeedChange(snapped.coerceIn(0.25f, 3.0f))
                }
            )
        }
    }
}

@Composable
private fun PlayerMenuOptionCard(
    icon: ImageVector,
    label: String,
    trailingText: String?,
    shape: RoundedCornerShape,
    active: Boolean = false,
    onClick: () -> Unit
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .clickable(onClick = onClick),
        shape = shape,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        tonalElevation = 0.dp,
        shadowElevation = 0.dp
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(18.dp)
            )
            Text(
                text = label,
                modifier = Modifier.weight(1f),
                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                color = MaterialTheme.colorScheme.onSurface
            )
            if (trailingText != null) {
                Spacer(modifier = Modifier.widthIn(min = 12.dp))
                Text(
                    text = trailingText,
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontWeight = FontWeight.SemiBold,
                        fontFeatureSettings = "tnum"
                    ),
                    color = MaterialTheme.colorScheme.primary
                )
            } else if (active) {
                Spacer(modifier = Modifier.widthIn(min = 12.dp))
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primary)
                )
            }
        }
    }
}

@Composable
private fun PlayerInfoLine(label: String, value: String) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}

@Composable
private fun PlayerCircleButton(
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    onClick: () -> Unit,
    content: @Composable () -> Unit
) {
    Surface(
        modifier = modifier
            .size(38.dp)
            .clip(CircleShape)
            .clickable(enabled = enabled, onClick = onClick),
        shape = CircleShape,
        color = Color.White.copy(alpha = 0.16f)
    ) {
        Box(contentAlignment = Alignment.Center) {
            content()
        }
    }
}

@Composable
private fun VerticalPreviewBar(
    fraction: Float,
    icon: ImageVector,
    modifier: Modifier = Modifier
) {
    val barFill = fraction.coerceIn(0f, 1f)
    Surface(
        modifier = modifier
            .width(42.dp)
            .height(172.dp),
        shape = RoundedCornerShape(21.dp),
        color = Color.Black.copy(alpha = 0.65f)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier.size(18.dp)
            )
            Box(
                modifier = Modifier
                    .weight(1f)
                    .width(8.dp)
                    .clip(RoundedCornerShape(4.dp))
                    .background(Color.White.copy(alpha = 0.25f)),
                contentAlignment = Alignment.BottomCenter
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .fillMaxHeight(barFill)
                        .clip(RoundedCornerShape(4.dp))
                        .background(MaterialTheme.colorScheme.primary)
                )
            }
            Text(
                text = "${(fraction * 100).roundToInt()}",
                style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                color = Color.White
            )
        }
    }
}

@Composable
private fun SlideToUnlockPopup(
    onDragStateChange: (Boolean) -> Unit,
    onUnlocked: () -> Unit
) {
    val trackWidthDp = 200.dp
    val thumbSizeDp = 34.dp
    val density = LocalDensity.current
    val maxOffsetPx = with(density) { (trackWidthDp - thumbSizeDp - 8.dp).toPx() }
    var dragX by remember { mutableFloatStateOf(0f) }

    Surface(
        modifier = Modifier
            .width(trackWidthDp)
            .height(42.dp),
        shape = RoundedCornerShape(21.dp),
        color = Color.Black.copy(alpha = 0.78f)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(4.dp),
            contentAlignment = Alignment.CenterStart
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Spacer(modifier = Modifier.width(24.dp))
                Text(
                    text = stringResource(R.string.slide_to_unlock),
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = Color.White.copy(alpha = 0.85f)
                )
                Icon(
                    imageVector = Icons.Rounded.ChevronRight,
                    contentDescription = null,
                    tint = Color.White.copy(alpha = 0.7f),
                    modifier = Modifier.size(16.dp)
                )
            }

            Surface(
                modifier = Modifier
                    .offset { IntOffset(dragX.roundToInt(), 0) }
                    .size(thumbSizeDp)
                    .pointerInput(Unit) {
                        detectHorizontalDragGestures(
                            onDragStart = { onDragStateChange(true) },
                            onHorizontalDrag = { change, dragAmount ->
                                change.consume()
                                dragX = (dragX + dragAmount).coerceIn(0f, maxOffsetPx)
                                if (dragX >= maxOffsetPx * 0.88f) {
                                    onUnlocked()
                                }
                            },
                            onDragEnd = {
                                onDragStateChange(false)
                                if (dragX >= maxOffsetPx * 0.85f) {
                                    onUnlocked()
                                } else {
                                    dragX = 0f
                                }
                            },
                            onDragCancel = {
                                onDragStateChange(false)
                                dragX = 0f
                            }
                        )
                    },
                shape = CircleShape,
                color = MaterialTheme.colorScheme.primary
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Rounded.LockOpen,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }
}
