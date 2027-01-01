package com.anon.gamepanel

import android.app.Dialog
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.*
import androidx.appcompat.app.AppCompatActivity

class SettingsActivity : AppCompatActivity() {

    private lateinit var root: LinearLayout

    private val paletteColors = intArrayOf(
        0xFFFFFFFF.toInt(), 0xFFE6E6E6.toInt(), 0xFF22D3EE.toInt(), 0xFFA855F7.toInt(),
        0xFF22C55E.toInt(), 0xFFEF4444.toInt(), 0xFFF59E0B.toInt(), 0xFF3B82F6.toInt(),
        0xFFEC4899.toInt(), 0xFF0F1620.toInt()
    )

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
        root.addView(button(p, "🖌 Свой цвет акцента") { pickAccentPalette() })
        root.addView(button(p, "🧱 Цвет панели") { pickColor("Цвет панели") { c -> Prefs.setPanelColor(this, c); restartOverlay(); buildUi() } })
        root.addView(button(p, "⚙ Цвет шестерёнки") { pickColor("Цвет шестерёнки") { c -> Prefs.setGearColor(this, c); buildUi() } })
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

    private fun themedDialog(title: String): Pair<Dialog, LinearLayout> {
        val p = Theme.palette(this)
        val dialog = Dialog(this)
        val box = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = gradBg(p.cardBg, p.bg, p.accent, 20)
            setPadding(dp(20), dp(18), dp(20), dp(18))
        }
        box.addView(TextView(this).apply {
            text = title
            textSize = 18f
            setTextColor(p.accent)
            setPadding(0, 0, 0, dp(12))
        })
        dialog.setContentView(box)
        dialog.window?.setLayout(
            (resources.displayMetrics.widthPixels * 0.88).toInt(),
            ViewGroup.LayoutParams.WRAP_CONTENT
        )
        return Pair(dialog, box)
    }

    private fun pickTheme() {
        val p = Theme.palette(this)
        val (dialog, box) = themedDialog("Тема")
        val names = arrayOf("Голубая", "Фиолетовая", "Зелёная", "Серая (моно)", "Свой HEX")
        names.forEachIndexed { i, name ->
            box.addView(TextView(this).apply {
                text = name
                textSize = 16f
                setTextColor(p.text)
                setPadding(0, dp(10), 0, dp(10))
                setOnClickListener {
                    when (i) {
                        0 -> Prefs.setTheme(this, Prefs.THEME_CYAN)
                        1 -> Prefs.setTheme(this, Prefs.THEME_PURPLE)
                        2 -> Prefs.setTheme(this, Prefs.THEME_GREEN)
                        3 -> Prefs.setTheme(this, Prefs.THEME_GRAY)
                        4 -> { dialog.dismiss(); customAccent(); return@setOnClickListener }
                    }
                    restartOverlay()
                    dialog.dismiss()
                    buildUi()
                }
            })
        }
        dialog.show()
    }

    private fun pickAccentPalette() {
        val p = Theme.palette(this)
        val (dialog, box) = themedDialog("Цвет акцента")
        box.addView(paletteRow(p) { c ->
            Prefs.setCustomAccent(this, c)
            Prefs.setTheme(this, Prefs.THEME_CUSTOM)
            restartOverlay()
            dialog.dismiss()
            buildUi()
        })
        box.addView(TextView(this).apply {
            text = "Свой HEX"
            textSize = 14f
            setTextColor(p.accent)
            setPadding(0, dp(12), 0, 0)
            setOnClickListener { dialog.dismiss(); customAccent() }
        })
        dialog.show()
    }

    private fun pickColor(title: String, onPick: (Int) -> Unit) {
        val p = Theme.palette(this)
        val (dialog, box) = themedDialog(title)
        box.addView(paletteRow(p) { c ->
            onPick(c)
            dialog.dismiss()
        })
        box.addView(TextView(this).apply {
            text = "По теме"
            textSize = 14f
            setTextColor(p.accent)
            setPadding(0, dp(12), 0, 0)
            setOnClickListener { onPick(0); dialog.dismiss() }
        })
        dialog.show()
    }

    private fun paletteRow(p: Theme.Palette, onPick: (Int) -> Unit): LinearLayout {
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
        }
        paletteColors.forEach { c ->
            val v = View(this).apply {
                layoutParams = LinearLayout.LayoutParams(dp(26), dp(26)).apply {
                    marginEnd = dp(5)
                }
                background = GradientDrawable().apply {
                    shape = GradientDrawable.RECTANGLE
                    cornerRadius = dp(7).toFloat()
                    setColor(c)
                    setStroke(dp(2), p.accent)
                }
                setOnClickListener { onPick(c) }
            }
            row.addView(v)
        }
        return row
    }

    private fun customAccent() {
        val p = Theme.palette(this)
        val (dialog, box) = themedDialog("Свой цвет акцента")
        val input = EditText(this).apply {
            hint = "#RRGGBB"
            setTextColor(p.text)
            setHintTextColor(p.textDim)
            setText(String.format("#%06X", Prefs.getCustomAccent(this@SettingsActivity) and 0xFFFFFF))
        }
        box.addView(input)
        val btnRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.END }
        btnRow.addView(TextView(this).apply {
            text = "ОТМЕНА"
            setTextColor(p.accent)
            setPadding(dp(12), dp(10), dp(12), dp(10))
            setOnClickListener { dialog.dismiss() }
        })
        btnRow.addView(TextView(this).apply {
            text = "ОК"
            setTextColor(p.accent)
            setPadding(dp(12), dp(10), dp(12), dp(10))
            setOnClickListener {
                try {
                    val hex = input.text.toString().trim().removePrefix("#")
                    Prefs.setCustomAccent(this, Color.parseColor("#$hex"))
                    Prefs.setTheme(this, Prefs.THEME_CUSTOM)
                    restartOverlay()
                    dialog.dismiss()
                    buildUi()
                } catch (e: Exception) {
                    Toast.makeText(this@SettingsActivity, "Неверный HEX", Toast.LENGTH_SHORT).show()
                }
            }
        })
        box.addView(btnRow)
        dialog.show()
    }

    private fun pickAlpha() {
        val p = Theme.palette(this)
        val current = Prefs.getPanelAlpha(this)
        val (dialog, box) = themedDialog("Прозрачность панели ($current)")
        val seek = SeekBar(this).apply {
            max = 155
            progress = (current - 100).coerceIn(0, 155)
        }
        box.addView(seek)
        val btnRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.END }
        btnRow.addView(TextView(this).apply {
            text = "ОТМЕНА"
            setTextColor(p.accent)
            setPadding(dp(12), dp(10), dp(12), dp(10))
            setOnClickListener { dialog.dismiss() }
        })
        btnRow.addView(TextView(this).apply {
            text = "ОК"
            setTextColor(p.accent)
            setPadding(dp(12), dp(10), dp(12), dp(10))
            setOnClickListener {
                Prefs.setPanelAlpha(this, 100 + seek.progress)
                restartOverlay()
                dialog.dismiss()
                buildUi()
            }
        })
        box.addView(btnRow)
        dialog.show()
    }

    private fun restartOverlay() {
        try {
            stopService(android.content.Intent(this, OverlayService::class.java))
        } catch (e: Exception) {
        }
    }
}
