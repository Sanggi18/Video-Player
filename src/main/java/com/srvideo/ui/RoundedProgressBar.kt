// Copyright (C) 2026 Sanggi18
// SPDX-License-Identifier: GPL-3.0-or-later

package com.srvideo.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.LocalMinimumInteractiveComponentSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.srvideo.media.VideoFormatters
import kotlinx.coroutines.delay
import kotlin.math.abs

@Composable
fun RoundedProgressBar(
    positionProvider: () -> Long,
    durationMs: Long,
    onSeekPreview: (Long) -> Unit = {},
    onSeek: (Long) -> Unit,
    modifier: Modifier = Modifier
) {
    val safeDuration = durationMs.coerceAtLeast(1L)
    val currentDuration by rememberUpdatedState(safeDuration)
    val currentPositionProvider by rememberUpdatedState(positionProvider)
    val currentOnSeekPreview by rememberUpdatedState(onSeekPreview)
    val currentOnSeek by rememberUpdatedState(onSeek)
    val activeColor = MaterialTheme.colorScheme.primary

    var isDragging by remember { mutableStateOf(false) }
    var dragFraction by remember { mutableFloatStateOf(0f) }
    var pendingSeekMs by remember { mutableStateOf<Long?>(null) }
    var seekIssuedAt by remember { mutableLongStateOf(0L) }

    LaunchedEffect(pendingSeekMs) {
        val target = pendingSeekMs ?: return@LaunchedEffect
        val startAt = seekIssuedAt
        while (pendingSeekMs == target) {
            val diff = abs(currentPositionProvider() - target)
            val elapsed = System.currentTimeMillis() - startAt
            if (diff <= 800L || elapsed >= 350L) {
                pendingSeekMs = null
                break
            }
            delay(50L)
        }
    }

    val displayedTimeText by remember {
        derivedStateOf {
            val ms = when {
                isDragging -> (dragFraction * currentDuration).toLong()
                pendingSeekMs != null -> pendingSeekMs!!
                else -> currentPositionProvider()
            }
            VideoFormatters.formatDuration(ms)
        }
    }

    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text(
            text = displayedTimeText,
            style = MaterialTheme.typography.labelMedium.copy(
                fontWeight = FontWeight.Medium,
                fontFeatureSettings = "tnum"
            ),
            color = Color.White
        )

        Canvas(
            modifier = Modifier
                .weight(1f)
                .height(32.dp)
                .pointerInput(Unit) {
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        down.consume()
                        val w = size.width.coerceAtLeast(1).toFloat()
                        isDragging = true
                        dragFraction = (down.position.x / w).coerceIn(0f, 1f)
                        var lastPreviewAt = System.currentTimeMillis()
                        currentOnSeekPreview((dragFraction * currentDuration).toLong())
                        while (true) {
                            val event = awaitPointerEvent()
                            val change = event.changes.firstOrNull { it.id == down.id } ?: break
                            if (change.pressed) {
                                change.consume()
                                dragFraction = (change.position.x / w).coerceIn(0f, 1f)
                                val now = System.currentTimeMillis()
                                if (now - lastPreviewAt >= 90L) {
                                    lastPreviewAt = now
                                    currentOnSeekPreview((dragFraction * currentDuration).toLong())
                                }
                            } else {
                                change.consume()
                                break
                            }
                        }
                        val targetMs = (dragFraction * currentDuration).toLong()
                        pendingSeekMs = targetMs
                        seekIssuedAt = System.currentTimeMillis()
                        isDragging = false
                        currentOnSeek(targetMs)
                    }
                }
        ) {
            val ms = when {
                isDragging -> (dragFraction * currentDuration).toLong()
                pendingSeekMs != null -> pendingSeekMs!!
                else -> currentPositionProvider()
            }
            val progress = (ms.toFloat() / currentDuration.toFloat()).coerceIn(0f, 1f)
            val barH = 8.dp.toPx()
            val topY = (size.height - barH) * 0.5f
            val r = barH * 0.5f

            drawRoundRect(
                color = Color.White.copy(alpha = 0.28f),
                topLeft = Offset(0f, topY),
                size = Size(size.width, barH),
                cornerRadius = CornerRadius(r, r)
            )

            val fillW = size.width * progress
            if (fillW > 0f) {
                val fillRadius = minOf(r, fillW * 0.5f)
                drawRoundRect(
                    color = activeColor,
                    topLeft = Offset(0f, topY),
                    size = Size(fillW, barH),
                    cornerRadius = CornerRadius(fillRadius, fillRadius)
                )
            }
        }

        Text(
            text = VideoFormatters.formatDuration(durationMs),
            style = MaterialTheme.typography.labelMedium.copy(
                fontWeight = FontWeight.Medium,
                fontFeatureSettings = "tnum"
            ),
            color = Color.White
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun CompactSlider(
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    onValueChange: (Float) -> Unit,
    modifier: Modifier = Modifier
) {
    val sliderInteractionSource = remember { MutableInteractionSource() }
    val sliderColors = SliderDefaults.colors(
        thumbColor = MaterialTheme.colorScheme.primary,
        activeTrackColor = MaterialTheme.colorScheme.primary,
        inactiveTrackColor = MaterialTheme.colorScheme.surfaceVariant
    )
    CompositionLocalProvider(
        LocalMinimumInteractiveComponentSize provides Dp.Unspecified
    ) {
        Slider(
            value = value,
            onValueChange = onValueChange,
            valueRange = valueRange,
            interactionSource = sliderInteractionSource,
            colors = sliderColors,
            thumb = {
                SliderDefaults.Thumb(
                    interactionSource = sliderInteractionSource,
                    colors = sliderColors,
                    thumbSize = DpSize(4.dp, 18.dp)
                )
            },
            modifier = modifier
                .fillMaxWidth()
                .height(28.dp)
        )
    }
}
