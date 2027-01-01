package com.anon.gamepanel

import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.widget.*
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity

class SettingsActivity : AppCompatActivity() {

    private lateinit var root: LinearLayout

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        buildUi()
    }

    private fun dp(v: Int): Int = (v * resources.displayMetrics.density).toInt()

    private fun gradBg(top: Int, bottom: Int, stroke: Int, radiusDp: Int = 18): GradientDrawable {
        return GradientDrawable(
            GradientDrawable.Orientation.TOP_BOTTOM,
            intArrayOf(top, bottom)
        ).apply {
            cornerRadius = dp(radiusDp).toFloat()
            setStroke(dp(2), stroke)
        }
    }

    private fun buildUi() {
        val p = Theme.palette(this)
        root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(p.bg)
            setPadding(dp(20), dp(48), dp(20), dp(24))
        }

        root.addView(TextView(this).apply {
            text = "Настройки"
            textSize = 26f
            setTextColor(p.accent)
            setPadding(0, 0, 0, dp(20))
        })

        root.addView(button(p, "🎨 Тема") { pickTheme() })
        root.addView(button(p, "🖌 Свой цвет акцента") { customAccent() })
        root.addView(button(p, "🧱 Цвет панели") { pickPanelColor() })
        root.addView(button(p, "⚙ Цвет шестерёнки") { pickGearColor() })
        root.addView(button(p, "🫥 Прозрачность панели") { pickAlpha() })

        setContentView(root)
    }

    private fun button(p: Theme.Palette, text: String, onClick: () -> Unit): Button {
        return Button(this).apply {
            this.text = text
            setTextColor(p.text)
            background = gradBg(p.accentDim, Theme.dim(p.accentDim, 0.55f), p.accent, 22)
            setOnClickListener { onClick() }
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = dp(10) }
        }
    }

    private fun pickTheme() {
        val names = arrayOf("Голубая", "Фиолетовая", "Зелёная", "Свой HEX")
        AlertDialog.Builder(this)
            .setTitle("Тема")
            .setItems(names) { _, i ->
                when (i) {
                    0 -> Prefs.setTheme(this, Prefs.THEME_CYAN)
                    1 -> Prefs.setTheme(this, Prefs.THEME_PURPLE)
                    2 -> Prefs.setTheme(this, Prefs.THEME_GREEN)
                    3 -> customAccent()
                }
                restartOverlay()
                buildUi()
            }
            .show()
    }

    private fun customAccent() {
        val input = EditText(this).apply {
            hint = "#RRGGBB"
            setText(String.format("#%06X", Prefs.getCustomAccent(this@SettingsActivity) and 0xFFFFFF))
        }
        AlertDialog.Builder(this)
            .setTitle("Свой цвет акцента")
            .setView(input)
            .setPositiveButton("OK") { _, _ ->
                try {
                    val hex = input.text.toString().trim().removePrefix("#")
                    Prefs.setCustomAccent(this, Color.parseColor("#$hex"))
                    Prefs.setTheme(this, Prefs.THEME_CUSTOM)
                    restartOverlay()
                    buildUi()
                } catch (e: Exception) {
                    Toast.makeText(this, "Неверный HEX", Toast.LENGTH_SHORT).show()
                }
            }
            .setNegativeButton("Отмена", null)
            .show()
    }

    private fun pickPanelColor() {
        val input = EditText(this).apply {
            hint = "#RRGGBB (0 — по теме)"
            val c = Prefs.getPanelColor(this@SettingsActivity)
            setText(if (c == 0) "0" else String.format("#%06X", c and 0xFFFFFF))
        }
        AlertDialog.Builder(this)
            .setTitle("Цвет фона панели")
            .setView(input)
            .setPositiveButton("OK") { _, _ ->
                try {
                    val s = input.text.toString().trim()
                    if (s == "0") Prefs.setPanelColor(this, 0)
                    else Prefs.setPanelColor(this, Color.parseColor("#" + s.removePrefix("#")))
                    restartOverlay()
                    buildUi()
                } catch (e: Exception) {
                    Toast.makeText(this, "Неверный HEX", Toast.LENGTH_SHORT).show()
                }
            }
            .setNegativeButton("Отмена", null)
            .show()
    }

    private fun pickGearColor() {
        val input = EditText(this).apply {
            hint = "#RRGGBB (0 — по теме)"
            val c = Prefs.getGearColor(this@SettingsActivity)
            setText(if (c == 0) "0" else String.format("#%06X", c and 0xFFFFFF))
        }
        AlertDialog.Builder(this)
            .setTitle("Цвет шестерёнки")
            .setView(input)
            .setPositiveButton("OK") { _, _ ->
                try {
                    val s = input.text.toString().trim()
                    if (s == "0") Prefs.setGearColor(this, 0)
                    else Prefs.setGearColor(this, Color.parseColor("#" + s.removePrefix("#")))
                    buildUi()
                } catch (e: Exception) {
                    Toast.makeText(this, "Неверный HEX", Toast.LENGTH_SHORT).show()
                }
            }
            .setNegativeButton("Отмена", null)
            .show()
    }

    private fun pickAlpha() {
        val current = Prefs.getPanelAlpha(this)
        val seek = SeekBar(this).apply {
            max = 155
            progress = (current - 100).coerceIn(0, 155)
        }
        val box = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(8), dp(16), dp(8))
            addView(seek)
        }
        AlertDialog.Builder(this)
            .setTitle("Прозрачность панели (${current})")
            .setView(box)
            .setPositiveButton("OK") { _, _ ->
                Prefs.setPanelAlpha(this, 100 + seek.progress)
                restartOverlay()
                buildUi()
            }
            .setNegativeButton("Отмена", null)
            .show()
    }

    private fun restartOverlay() {
        // чтобы панель перечитала тему/цвета/прозрачность
        try {
            stopService(android.content.Intent(this, OverlayService::class.java))
        } catch (e: Exception) {
        }
    }
}
