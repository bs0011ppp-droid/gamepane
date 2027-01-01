package com.anon.gamepanel

import android.content.Context
import android.graphics.Color

object Theme {

    data class Palette(
        val accent: Int,
        val accentDim: Int,
        val bg: Int,
        val cardBg: Int,
        val border: Int,
        val text: Int,
        val textDim: Int
    )

    fun palette(ctx: Context): Palette {
        val accent = when (Prefs.getTheme(ctx)) {
            Prefs.THEME_PURPLE -> 0xFFA855F7.toInt()
            Prefs.THEME_GREEN -> 0xFF22C55E.toInt()
            Prefs.THEME_GRAY -> 0xFFE6E6E6.toInt()
            Prefs.THEME_CUSTOM -> Prefs.getCustomAccent(ctx)
            else -> 0xFF22D3EE.toInt()
        }
        return Palette(
            accent = accent,
            accentDim = dim(accent, 0.45f),
            bg = 0xFF070A0F.toInt(),
            cardBg = 0xFF0F1620.toInt(),
            border = dim(accent, 0.35f),
            text = 0xFFE6F7FA.toInt(),
            textDim = 0xFF8AA0AA.toInt()
        )
    }

    fun dim(color: Int, factor: Float): Int {
        val r = (Color.red(color) * factor).toInt().coerceIn(0, 255)
        val g = (Color.green(color) * factor).toInt().coerceIn(0, 255)
        val b = (Color.blue(color) * factor).toInt().coerceIn(0, 255)
        return Color.rgb(r, g, b)
    }

    fun withAlpha(color: Int, alpha: Int): Int =
        Color.argb(alpha.coerceIn(0, 255), Color.red(color), Color.green(color), Color.blue(color))
}
