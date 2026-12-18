package com.example.ui.theme

import android.content.Context

enum class AppThemeMode(val labelPt: String) {
    SYSTEM("Automático"),
    LIGHT("Claro"),
    DARK("Escuro");

    companion object {
        fun fromRaw(raw: String?): AppThemeMode =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: SYSTEM
    }
}

/**
 * Lightweight local UI preferences (theme mode and onboarding guide dismissal).
 * Uses SharedPreferences for synchronous, flicker-free startup in both Guest and signed-in modes.
 */
object UiPreferences {
    private const val PREFS_NAME = "poupamais_ui_prefs"
    private const val KEY_THEME_MODE = "app_theme_mode"
    private const val KEY_GUIDE_DISMISSED = "getting_started_dismissed"

    private fun prefs(context: Context) =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun getThemeMode(context: Context): AppThemeMode =
        AppThemeMode.fromRaw(prefs(context).getString(KEY_THEME_MODE, AppThemeMode.SYSTEM.name))

    fun setThemeMode(context: Context, mode: AppThemeMode) {
        prefs(context).edit().putString(KEY_THEME_MODE, mode.name).apply()
    }

    fun isGettingStartedDismissed(context: Context): Boolean =
        prefs(context).getBoolean(KEY_GUIDE_DISMISSED, false)

    fun setGettingStartedDismissed(context: Context, dismissed: Boolean) {
        prefs(context).edit().putBoolean(KEY_GUIDE_DISMISSED, dismissed).apply()
    }
}
