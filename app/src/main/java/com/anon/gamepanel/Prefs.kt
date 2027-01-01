package com.anon.gamepanel

import android.content.Context

object Prefs {
    private const val NAME = "panel_prefs"
    private const val KEY_COLOR = "panel_color"
    private const val KEY_PIN = "admin_pin"
    private const val KEY_THEME = "theme_id"
    private const val KEY_ACCENT = "theme_accent"
    private const val KEY_ALPHA = "panel_alpha"
    private const val KEY_PANEL_COLOR = "panel_bg_color"
    private const val KEY_GEAR_COLOR = "gear_color"
    private const val KEY_PANEL_RUNNING = "panel_running"
    private const val KEY_SESSION_PKG = "session_pkg"
    private const val KEY_SESSION_START = "session_start"
    private const val KEY_CHECKLIST = "checklist"

    const val DEFAULT_PIN = "1297"

    const val THEME_CYAN = 0
    const val THEME_PURPLE = 1
    const val THEME_GREEN = 2
    const val THEME_GRAY = 3
    const val THEME_CUSTOM = 4

    fun getColor(ctx: Context): Int =
        ctx.getSharedPreferences(NAME, 0).getInt(KEY_COLOR, 0xFF1E1E2E.toInt())

    fun setColor(ctx: Context, color: Int) =
        ctx.getSharedPreferences(NAME, 0).edit().putInt(KEY_COLOR, color).apply()

    fun getPin(ctx: Context): String =
        ctx.getSharedPreferences(NAME, 0).getString(KEY_PIN, DEFAULT_PIN) ?: DEFAULT_PIN

    fun setPin(ctx: Context, pin: String) =
        ctx.getSharedPreferences(NAME, 0).edit().putString(KEY_PIN, pin).apply()

    fun getTheme(ctx: Context): Int =
        ctx.getSharedPreferences(NAME, 0).getInt(KEY_THEME, THEME_CYAN)

    fun setTheme(ctx: Context, theme: Int) =
        ctx.getSharedPreferences(NAME, 0).edit().putInt(KEY_THEME, theme).apply()

    fun getCustomAccent(ctx: Context): Int =
        ctx.getSharedPreferences(NAME, 0).getInt(KEY_ACCENT, 0xFF22D3EE.toInt())

    fun setCustomAccent(ctx: Context, color: Int) =
        ctx.getSharedPreferences(NAME, 0).edit().putInt(KEY_ACCENT, color).apply()

    fun getPanelAlpha(ctx: Context): Int =
        ctx.getSharedPreferences(NAME, 0).getInt(KEY_ALPHA, 200)

    fun setPanelAlpha(ctx: Context, alpha: Int) =
        ctx.getSharedPreferences(NAME, 0).edit().putInt(KEY_ALPHA, alpha).apply()

    fun getPanelColor(ctx: Context): Int =
        ctx.getSharedPreferences(NAME, 0).getInt(KEY_PANEL_COLOR, 0)

    fun setPanelColor(ctx: Context, color: Int) =
        ctx.getSharedPreferences(NAME, 0).edit().putInt(KEY_PANEL_COLOR, color).apply()

    fun getGearColor(ctx: Context): Int =
        ctx.getSharedPreferences(NAME, 0).getInt(KEY_GEAR_COLOR, 0)

    fun setGearColor(ctx: Context, color: Int) =
        ctx.getSharedPreferences(NAME, 0).edit().putInt(KEY_GEAR_COLOR, color).apply()

    fun isPanelRunning(ctx: Context): Boolean =
        ctx.getSharedPreferences(NAME, 0).getBoolean(KEY_PANEL_RUNNING, false)

    fun setPanelRunning(ctx: Context, running: Boolean) =
        ctx.getSharedPreferences(NAME, 0).edit().putBoolean(KEY_PANEL_RUNNING, running).apply()

    fun getSessionPkg(ctx: Context): String? =
        ctx.getSharedPreferences(NAME, 0).getString(KEY_SESSION_PKG, null)

    fun setSessionPkg(ctx: Context, pkg: String?) =
        ctx.getSharedPreferences(NAME, 0).edit().putString(KEY_SESSION_PKG, pkg).apply()

    fun getSessionStart(ctx: Context): Long =
        ctx.getSharedPreferences(NAME, 0).getLong(KEY_SESSION_START, 0L)

    fun setSessionStart(ctx: Context, t: Long) =
        ctx.getSharedPreferences(NAME, 0).edit().putLong(KEY_SESSION_START, t).apply()

    fun getChecklist(ctx: Context): String =
        ctx.getSharedPreferences(NAME, 0).getString(KEY_CHECKLIST, "") ?: ""

    fun setChecklist(ctx: Context, value: String) =
        ctx.getSharedPreferences(NAME, 0).edit().putString(KEY_CHECKLIST, value).apply()
}
