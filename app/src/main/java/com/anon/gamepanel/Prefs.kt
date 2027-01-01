package com.anon.gamepanel

import android.content.Context

object Prefs {
    private const val NAME = "panel_prefs"
    private const val KEY_COLOR = "panel_color"
    private const val KEY_PIN = "admin_pin"
    const val DEFAULT_PIN = "1297"
    const val DEFAULT_COLOR = 0xFF1E1E2E.toInt()

    fun getColor(ctx: Context): Int =
        ctx.getSharedPreferences(NAME, 0).getInt(KEY_COLOR, DEFAULT_COLOR)

    fun setColor(ctx: Context, color: Int) =
        ctx.getSharedPreferences(NAME, 0).edit().putInt(KEY_COLOR, color).apply()

    fun getPin(ctx: Context): String =
        ctx.getSharedPreferences(NAME, 0).getString(KEY_PIN, DEFAULT_PIN) ?: DEFAULT_PIN

    fun setPin(ctx: Context, pin: String) =
        ctx.getSharedPreferences(NAME, 0).edit().putString(KEY_PIN, pin).apply()
}
