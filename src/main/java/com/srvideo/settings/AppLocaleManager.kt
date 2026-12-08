// Copyright (C) 2026 Sanggi18
// SPDX-License-Identifier: GPL-3.0-or-later

package com.srvideo.settings

import android.content.Context
import android.content.res.Configuration
import android.content.res.Resources
import android.os.LocaleList
import java.util.Locale

object AppLocaleManager {
    const val LANGUAGE_ENGLISH = "en"
    const val LANGUAGE_INDONESIAN = "in"

    fun detectSystemLanguageCode(): String {
        val sysLocale = try {
            val locales = Resources.getSystem().configuration.locales
            if (!locales.isEmpty) locales.get(0) else Locale.getDefault()
        } catch (_: Exception) {
            Locale.getDefault()
        }
        return normalizeLanguageCode(sysLocale?.language)
    }

    fun getSavedLanguageCode(context: Context): String {
        val prefs = context.getSharedPreferences("settings", Context.MODE_PRIVATE)
        val saved = prefs.getString("app_language", null)
        return if (saved.isNullOrBlank()) detectSystemLanguageCode() else normalizeLanguageCode(saved)
    }

    fun normalizeLanguageCode(code: String?): String {
        return when (code?.trim()?.lowercase(Locale.ROOT)) {
            "in", "id" -> LANGUAGE_INDONESIAN
            else -> LANGUAGE_ENGLISH
        }
    }

    fun toLocale(languageCode: String): Locale {
        return when (normalizeLanguageCode(languageCode)) {
            LANGUAGE_INDONESIAN -> Locale.forLanguageTag("id")
            else -> Locale.forLanguageTag("en")
        }
    }

    fun createLocalizedContext(base: Context, languageCode: String?): Context {
        val effectiveCode = if (languageCode.isNullOrBlank()) {
            detectSystemLanguageCode()
        } else {
            normalizeLanguageCode(languageCode)
        }
        val locale = toLocale(effectiveCode)
        Locale.setDefault(locale)
        val config = Configuration(base.resources.configuration)
        config.setLocales(LocaleList(locale))
        config.setLayoutDirection(locale)
        return base.createConfigurationContext(config)
    }

    fun wrapBaseContext(base: Context): Context {
        return createLocalizedContext(base, getSavedLanguageCode(base))
    }
}
