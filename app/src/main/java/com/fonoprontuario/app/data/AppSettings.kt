package com.fonoprontuario.app.data

import android.content.Context
import androidx.core.content.edit
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class ThemeMode { LIGHT, DARK, SYSTEM }

class AppSettings(context: Context) {
    private val preferences = context.getSharedPreferences("settings", Context.MODE_PRIVATE)

    var reminderLeadMinutes: Int
        get() = preferences.getInt(KEY_REMINDER_LEAD, DEFAULT_REMINDER_LEAD_MINUTES)
        set(value) = preferences.edit { putInt(KEY_REMINDER_LEAD, value) }

    /** Printed on the PDF header, such as the professional's name and council registration. */
    var professionalName: String
        get() = preferences.getString(KEY_PROFESSIONAL_NAME, null).orEmpty()
        set(value) = preferences.edit { putString(KEY_PROFESSIONAL_NAME, value) }

    private val mutableThemeMode = MutableStateFlow(readThemeMode())
    val themeMode: StateFlow<ThemeMode> = mutableThemeMode.asStateFlow()

    fun changeThemeMode(mode: ThemeMode) {
        preferences.edit { putString(KEY_THEME_MODE, mode.name) }
        mutableThemeMode.value = mode
    }

    private fun readThemeMode(): ThemeMode {
        val saved = preferences.getString(KEY_THEME_MODE, null)
        return ThemeMode.entries.find { it.name == saved } ?: ThemeMode.LIGHT
    }

    private companion object {
        const val KEY_THEME_MODE = "theme_mode"
        const val KEY_REMINDER_LEAD = "reminder_lead_minutes"
        const val KEY_PROFESSIONAL_NAME = "professional_name"
        const val DEFAULT_REMINDER_LEAD_MINUTES = 60
    }
}
