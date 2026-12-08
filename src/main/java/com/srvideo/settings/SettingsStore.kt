// Copyright (C) 2026 Sanggi18
// SPDX-License-Identifier: GPL-3.0-or-later

package com.srvideo.settings

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.security.MessageDigest

enum class ThemeMode {
    SYSTEM, LIGHT, DARK, AMOLED
}

enum class DefaultRotation {
    VIDEO, PORTRAIT, LANDSCAPE
}

enum class LockType {
    NONE, PIN, PATTERN
}

enum class SortBy {
    TITLE, DATE, SIZE
}

enum class SortOrder {
    ASCENDING, DESCENDING
}

data class SettingsState(
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val defaultRotation: DefaultRotation = DefaultRotation.VIDEO,
    val respectNomedia: Boolean = true,
    val showHiddenFiles: Boolean = false,
    val languageCode: String? = null,
    val isGridMode: Boolean = false,
    val autoBrightness: Boolean = true,
    val manualBrightness: Float = 0.5f,
    val lastVideoPath: String? = null,
    val lockType: LockType = LockType.NONE,
    val lockHash: String = "",
    val lockLength: Int = 0,
    val biometricEnabled: Boolean = false,
    val lockedFolderPaths: Set<String> = emptySet(),
    val hideLockedFromHome: Boolean = false,
    val showClockBattery: Boolean = false,
    val showPlaybackTime: Boolean = false,
    val subtitleSizeSp: Float = 15f,
    val sortBy: SortBy = SortBy.TITLE,
    val sortOrder: SortOrder = SortOrder.ASCENDING
)

class SettingsStore(context: Context) {
    private val prefs = context.getSharedPreferences("settings", Context.MODE_PRIVATE)
    private val _settings = MutableStateFlow(load())
    val settings: StateFlow<SettingsState> = _settings.asStateFlow()

    private fun load(): SettingsState {
        val mode = try {
            ThemeMode.valueOf(prefs.getString("theme_mode", ThemeMode.SYSTEM.name) ?: ThemeMode.SYSTEM.name)
        } catch (_: Exception) {
            ThemeMode.SYSTEM
        }
        val rotation = try {
            DefaultRotation.valueOf(
                prefs.getString("default_rotation", DefaultRotation.VIDEO.name) ?: DefaultRotation.VIDEO.name
            )
        } catch (_: Exception) {
            DefaultRotation.VIDEO
        }
        val lockType = try {
            LockType.valueOf(prefs.getString("vault_lock_type", LockType.NONE.name) ?: LockType.NONE.name)
        } catch (_: Exception) {
            LockType.NONE
        }
        val lockHash = prefs.getString("vault_lock_hash", "") ?: ""
        val lockLength = prefs.getInt("vault_lock_length", 0)
        val effectiveLockType = if (lockHash.isEmpty()) LockType.NONE else lockType
        val nomedia = prefs.getBoolean("respect_nomedia", true)
        val hidden = if (nomedia) false else prefs.getBoolean("show_hidden_files", true)
        val lockedFolders = prefs.getStringSet("vault_locked_folders", emptySet())?.toSet() ?: emptySet()
        val sortBy = try {
            SortBy.valueOf(prefs.getString("sort_by", SortBy.TITLE.name) ?: SortBy.TITLE.name)
        } catch (_: Exception) {
            SortBy.TITLE
        }
        val sortOrder = try {
            SortOrder.valueOf(prefs.getString("sort_order", SortOrder.ASCENDING.name) ?: SortOrder.ASCENDING.name)
        } catch (_: Exception) {
            SortOrder.ASCENDING
        }
        return SettingsState(
            themeMode = mode,
            defaultRotation = rotation,
            respectNomedia = nomedia,
            showHiddenFiles = hidden,
            languageCode = prefs.getString("app_language", null),
            isGridMode = prefs.getBoolean("is_grid_mode", false),
            autoBrightness = true,
            manualBrightness = 0.5f,
            lastVideoPath = prefs.getString("last_video_path", null),
            lockType = effectiveLockType,
            lockHash = lockHash,
            lockLength = lockLength,
            biometricEnabled = prefs.getBoolean("vault_biometric", false),
            lockedFolderPaths = lockedFolders,
            hideLockedFromHome = prefs.getBoolean("vault_hide_home", false),
            showClockBattery = prefs.getBoolean("player_clock_battery", false),
            showPlaybackTime = prefs.getBoolean("player_playback_time", false),
            subtitleSizeSp = prefs.getFloat("subtitle_size_sp", 15f).coerceIn(15f, 40f),
            sortBy = sortBy,
            sortOrder = sortOrder
        )
    }

    fun setThemeMode(mode: ThemeMode) {
        prefs.edit().putString("theme_mode", mode.name).apply()
        _settings.value = _settings.value.copy(themeMode = mode)
    }

    fun setDefaultRotation(rotation: DefaultRotation) {
        prefs.edit().putString("default_rotation", rotation.name).apply()
        _settings.value = _settings.value.copy(defaultRotation = rotation)
    }

    fun setRespectNomedia(enabled: Boolean) {
        val hidden = !enabled
        prefs.edit()
            .putBoolean("respect_nomedia", enabled)
            .putBoolean("show_hidden_files", hidden)
            .apply()
        _settings.value = _settings.value.copy(respectNomedia = enabled, showHiddenFiles = hidden)
    }

    fun setShowHiddenFiles(enabled: Boolean) {
        val nomedia = !enabled
        prefs.edit()
            .putBoolean("show_hidden_files", enabled)
            .putBoolean("respect_nomedia", nomedia)
            .apply()
        _settings.value = _settings.value.copy(showHiddenFiles = enabled, respectNomedia = nomedia)
    }

    fun setLanguage(code: String?) {
        if (code == null) prefs.edit().remove("app_language").commit()
        else prefs.edit().putString("app_language", code).commit()
        _settings.value = _settings.value.copy(languageCode = code)
    }

    fun setGridMode(grid: Boolean) {
        prefs.edit().putBoolean("is_grid_mode", grid).apply()
        _settings.value = _settings.value.copy(isGridMode = grid)
    }

    fun setSortBy(sortBy: SortBy) {
        prefs.edit().putString("sort_by", sortBy.name).apply()
        _settings.value = _settings.value.copy(sortBy = sortBy)
    }

    fun setSortOrder(sortOrder: SortOrder) {
        prefs.edit().putString("sort_order", sortOrder.name).apply()
        _settings.value = _settings.value.copy(sortOrder = sortOrder)
    }

    fun setAutoBrightness(auto: Boolean) {
        _settings.value = _settings.value.copy(autoBrightness = auto)
    }

    fun setManualBrightness(value: Float) {
        val clamped = value.coerceIn(0f, 1f)
        _settings.value = _settings.value.copy(manualBrightness = clamped, autoBrightness = false)
    }

    fun setShowClockBattery(enabled: Boolean) {
        prefs.edit().putBoolean("player_clock_battery", enabled).apply()
        _settings.value = _settings.value.copy(showClockBattery = enabled)
    }

    fun setShowPlaybackTime(enabled: Boolean) {
        prefs.edit().putBoolean("player_playback_time", enabled).apply()
        _settings.value = _settings.value.copy(showPlaybackTime = enabled)
    }

    fun setSubtitleSizeSp(sizeSp: Float) {
        val clamped = sizeSp.coerceIn(15f, 40f)
        prefs.edit().putFloat("subtitle_size_sp", clamped).apply()
        _settings.value = _settings.value.copy(subtitleSizeSp = clamped)
    }

    fun setLastVideoPath(path: String?) {
        if (path == null) prefs.edit().remove("last_video_path").apply()
        else prefs.edit().putString("last_video_path", path).apply()
        _settings.value = _settings.value.copy(lastVideoPath = path)
    }

    fun setVaultLock(type: LockType, secret: String, biometric: Boolean) {
        val hash = hashSecret(secret)
        prefs.edit()
            .putString("vault_lock_type", type.name)
            .putString("vault_lock_hash", hash)
            .putInt("vault_lock_length", secret.length)
            .putBoolean("vault_biometric", biometric)
            .apply()
        _settings.value = _settings.value.copy(
            lockType = type,
            lockHash = hash,
            lockLength = secret.length,
            biometricEnabled = biometric
        )
    }

    fun setBiometricEnabled(enabled: Boolean) {
        prefs.edit().putBoolean("vault_biometric", enabled).apply()
        _settings.value = _settings.value.copy(biometricEnabled = enabled)
    }

    fun toggleLockedFolder(path: String) {
        val next = _settings.value.lockedFolderPaths.toMutableSet()
        if (!next.add(path)) next.remove(path)
        val immutable = next.toSet()
        prefs.edit().putStringSet("vault_locked_folders", immutable).apply()
        _settings.value = _settings.value.copy(lockedFolderPaths = immutable)
    }

    fun setHideLockedFromHome(hide: Boolean) {
        prefs.edit().putBoolean("vault_hide_home", hide).apply()
        _settings.value = _settings.value.copy(hideLockedFromHome = hide)
    }

    fun verifyVaultSecret(secret: String): Boolean {
        val saved = _settings.value.lockHash
        return saved.isNotEmpty() && hashSecret(secret) == saved
    }

    private fun hashSecret(secret: String): String {
        val bytes = MessageDigest.getInstance("SHA-256").digest("srvideo_vault:$secret".toByteArray())
        val sb = StringBuilder(bytes.size * 2)
        for (b in bytes) sb.append(String.format("%02x", b))
        return sb.toString()
    }
}
