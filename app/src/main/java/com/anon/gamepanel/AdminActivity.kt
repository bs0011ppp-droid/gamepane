package com.anon.gamepanel

import android.graphics.Color
import android.os.Bundle
import android.text.InputType
import android.widget.*
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity

class AdminActivity : AppCompatActivity() {

    private lateinit var list: LinearLayout
    private val db by lazy { Db(this) }

    private val categories = arrayOf("Моды", "Гайды", "Новости", "Каналы", "Софт", "Прочее")

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        title = "Админка"

        val scroll = ScrollView(this)
        list = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(32, 32, 32, 32)
        }
        scroll.addView(list)

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            addView(scroll, LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f))
            addView(makeButtons())
        }
        setContentView(root)
        refresh()
    }

    private fun makeButtons(): LinearLayout = LinearLayout(this).apply {
        orientation = LinearLayout.HORIZONTAL
        setPadding(16, 16, 16, 16)

        addView(Button(this@AdminActivity).apply {
            text = "＋ Ссылка"
            setOnClickListener { editLink(null) }
        })
        addView(Button(this@AdminActivity).apply {
            text = "Тема"
            setOnClickListener { pickTheme() }
        })
        addView(Button(this@AdminActivity).apply {
            text = "Прозрачность"
            setOnClickListener { pickAlpha() }
        })
        addView(Button(this@AdminActivity).apply {
            text = "PIN"
            setOnClickListener { changePin() }
        })
    }

    private fun refresh() {
        list.removeAllViews()
        val all = db.getAll()
        if (all.isEmpty()) {
            list.addView(TextView(this).apply { text = "Ссылок нет" })
            return
        }
        all.forEach { link ->
            list.addView(TextView(this).apply {
                text = "[${link.packageName}] ${link.title}\n${link.category} · ${link.url}\n"
                textSize = 14f
                setPadding(0, 16, 0, 16)
                setOnClickListener { editLink(link) }
            })
        }
    }

    private fun editLink(existing: GameLink?) {
        val pkg = EditText(this).apply { hint = "Пакет игры (или * для всех)"; setText(existing?.packageName ?: "") }
        val title = EditText(this).apply { hint = "Название"; setText(existing?.title ?: "") }
        val url = EditText(this).apply { hint = "URL"; setText(existing?.url ?: "") }
        val note = EditText(this).apply { hint = "Заметка (необяз.)"; setText(existing?.note ?: "") }
        val cat = EditText(this).apply { hint = "Категория"; setText(existing?.category ?: "Прочее") }

        val box = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(32, 16, 32, 16)
            addView(pkg); addView(title); addView(url); addView(note); addView(cat)
        }

        AlertDialog.Builder(this)
            .setTitle(if (existing == null) "Новая ссылка" else "Редактировать")
            .setView(box)
            .setPositiveButton("Сохранить") { _, _ ->
                val p = pkg.text.toString().ifBlank { "*" }
                val t = title.text.toString()
                val u = url.text.toString()
                val c = cat.text.toString().ifBlank { "Прочее" }
                if (t.isBlank() || u.isBlank()) return@setPositiveButton
                if (existing == null) db.insert(GameLink(packageName = p, title = t, url = u, note = note.text.toString(), category = c))
                else db.update(existing.copy(packageName = p, title = t, url = u, note = note.text.toString(), category = c))
                refresh()
            }
            .setNeutralButton(if (existing != null) "Удалить" else "Отмена") { _, _ ->
                if (existing != null) { db.delete(existing.id); refresh() }
            }
            .show()
    }

    private fun pickTheme() {
        val names = arrayOf("Голубая (Cyan)", "Фиолетовая (Purple)", "Зелёная (Green)", "Свой HEX")
        AlertDialog.Builder(this)
            .setTitle("Тема")
            .setItems(names) { _, i ->
                when (i) {
                    0 -> Prefs.setTheme(this, Prefs.THEME_CYAN)
                    1 -> Prefs.setTheme(this, Prefs.THEME_PURPLE)
                    2 -> Prefs.setTheme(this, Prefs.THEME_GREEN)
                    3 -> customAccent()
                }
                Toast.makeText(this, "Тема сохранена", Toast.LENGTH_SHORT).show()
            }
            .show()
    }

    private fun customAccent() {
        val input = EditText(this).apply {
            hint = "#RRGGBB"
            setText(String.format("#%06X", Prefs.getCustomAccent(this@AdminActivity) and 0xFFFFFF))
        }
        AlertDialog.Builder(this)
            .setTitle("Свой цвет акцента")
            .setView(input)
            .setPositiveButton("OK") { _, _ ->
                try {
                    val hex = input.text.toString().trim().removePrefix("#")
                    Prefs.setCustomAccent(this, Color.parseColor("#$hex"))
                    Prefs.setTheme(this, Prefs.THEME_CUSTOM)
                    Toast.makeText(this, "Цвет сохранён", Toast.LENGTH_SHORT).show()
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
            setPadding(32, 16, 32, 16)
            addView(seek)
        }
        AlertDialog.Builder(this)
            .setTitle("Прозрачность панели (${current})")
            .setView(box)
            .setPositiveButton("OK") { _, _ ->
                Prefs.setPanelAlpha(this, 100 + seek.progress)
                Toast.makeText(this, "Прозрачность сохранена", Toast.LENGTH_SHORT).show()
            }
            .setNegativeButton("Отмена", null)
            .show()
    }

    private fun changePin() {
        val input = EditText(this).apply { inputType = InputType.TYPE_CLASS_NUMBER; hint = "Новый PIN" }
        AlertDialog.Builder(this)
            .setTitle("Сменить PIN")
            .setView(input)
            .setPositiveButton("OK") { _, _ ->
                val p = input.text.toString()
                if (p.length >= 4) { Prefs.setPin(this, p); Toast.makeText(this, "PIN изменён", Toast.LENGTH_SHORT).show() }
                else Toast.makeText(this, "Минимум 4 цифры", Toast.LENGTH_SHORT).show()
            }
            .setNegativeButton("Отмена", null)
            .show()
    }
}
