package com.goodser.app.ui.theme

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

enum class AppThemeMode(val key: String, val label: String) {
    SYSTEM("system", "跟随系统"),
    LIGHT("light", "浅色"),
    DARK("dark", "深色");

    companion object {
        fun fromKey(key: String?): AppThemeMode =
            entries.firstOrNull { it.key == key } ?: SYSTEM
    }
}

/** 轻量的全局主题状态，设置页修改后立即生效并持久化。 */
object ThemeController {
    private const val PREFS = "goodser_settings"
    private const val KEY_THEME_MODE = "theme_mode"

    private val _mode = MutableStateFlow(AppThemeMode.SYSTEM)
    val mode: StateFlow<AppThemeMode> = _mode

    fun init(context: Context) {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        _mode.value = AppThemeMode.fromKey(prefs.getString(KEY_THEME_MODE, null))
    }

    fun setMode(context: Context, mode: AppThemeMode) {
        _mode.value = mode
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_THEME_MODE, mode.key)
            .apply()
    }
}
