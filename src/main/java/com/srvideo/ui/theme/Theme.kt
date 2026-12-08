// Copyright (C) 2026 Sanggi18
// SPDX-License-Identifier: GPL-3.0-or-later

package com.srvideo.ui.theme

import android.app.Activity
import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import com.srvideo.settings.ThemeMode

private class AppliedSystemBarsState(
    var isDark: Boolean? = null,
    var backgroundArgb: Int? = null
)

@Composable
fun SRVideoTheme(
    themeMode: ThemeMode,
    dynamicColor: Boolean = true,
    content: @Composable () -> Unit
) {
    val systemDark = isSystemInDarkTheme()
    val darkTheme = when (themeMode) {
        ThemeMode.SYSTEM -> systemDark
        ThemeMode.LIGHT -> false
        ThemeMode.DARK, ThemeMode.AMOLED -> true
    }
    val amoled = themeMode == ThemeMode.AMOLED
    val appContext = LocalContext.current.applicationContext

    val colorScheme = remember(darkTheme, amoled, dynamicColor, appContext) {
        val base = when {
            dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
                if (darkTheme) dynamicDarkColorScheme(appContext) else dynamicLightColorScheme(appContext)
            }
            darkTheme -> darkColorScheme()
            else -> lightColorScheme()
        }
        if (amoled) {
            base.copy(
                background = Color.Black,
                surface = Color.Black,
                surfaceContainerLowest = Color.Black,
                surfaceContainerLow = Color(0xFF0A0A0A),
                surfaceContainer = Color(0xFF101010),
                surfaceContainerHigh = Color(0xFF181818),
                surfaceContainerHighest = Color(0xFF222222)
            )
        } else {
            base
        }
    }

    val targetBgArgb = colorScheme.background.toArgb()
    val view = LocalView.current

    if (!view.isInEditMode) {
        val appliedState = remember { AppliedSystemBarsState() }
        SideEffect {
            if (appliedState.isDark != darkTheme || appliedState.backgroundArgb != targetBgArgb) {
                val window = (view.context as? Activity)?.window ?: return@SideEffect
                if (appliedState.backgroundArgb != targetBgArgb) {
                    window.decorView.setBackgroundColor(targetBgArgb)
                }
                if (appliedState.isDark == null) {
                    WindowCompat.setDecorFitsSystemWindows(window, false)
                    @Suppress("DEPRECATION")
                    window.statusBarColor = android.graphics.Color.TRANSPARENT
                    @Suppress("DEPRECATION")
                    window.navigationBarColor = android.graphics.Color.TRANSPARENT
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                        window.isStatusBarContrastEnforced = false
                        window.isNavigationBarContrastEnforced = false
                    }
                }
                WindowCompat.getInsetsController(window, window.decorView).apply {
                    isAppearanceLightStatusBars = !darkTheme
                    isAppearanceLightNavigationBars = !darkTheme
                }
                appliedState.isDark = darkTheme
                appliedState.backgroundArgb = targetBgArgb
            }
        }
    }

    MaterialTheme(
        colorScheme = colorScheme,
        content = content
    )
}
