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
            text = "Цвет"
            setOnClickListener { pickColor() }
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
                text = "[${link.packageName}] ${link.title}\n${link.url}\n"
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
        val box = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(32, 16, 32, 16)
            addView(pkg); addView(title); addView(url); addView(note)
        }

        AlertDialog.Builder(this)
            .setTitle(if (existing == null) "Новая ссылка" else "Редактировать")
            .setView(box)
            .setPositiveButton("Сохранить") { _, _ ->
                val p = pkg.text.toString().ifBlank { "*" }
                val t = title.text.toString()
                val u = url.text.toString()
                if (t.isBlank() || u.isBlank()) return@setPositiveButton
                if (existing == null) db.insert(GameLink(packageName = p, title = t, url = u, note = note.text.toString()))
                else db.update(existing.copy(packageName = p, title = t, url = u, note = note.text.toString()))
                refresh()
            }
            .setNeutralButton(if (existing != null) "Удалить" else "Отмена") { _, _ ->
                if (existing != null) { db.delete(existing.id); refresh() }
            }
            .show()
    }

    private fun pickColor() {
        val colors = intArrayOf(
            0xFF1E1E2E.toInt(), 0xFF2E1E1E.toInt(), 0xFF1E2E1E.toInt(),
            0xFF1E1E4A.toInt(), 0xFF000000.toInt(), 0xFF8B0000.toInt(),
            0xFF006400.toInt(), 0xFF4B0082.toInt(), 0xFFFF8C00.toInt(),
            0xFFFFFFFF.toInt()
        )
        val names = arrayOf("Тёмный","Красный тёмн","Зелёный тёмн","Синий тёмн",
            "Чёрный","Бордо","Тёмно-зел","Индиго","Оранжевый","Белый")

        AlertDialog.Builder(this)
            .setTitle("Цвет панели")
            .setItems(names) { _, i -> Prefs.setColor(this, colors[i]); Toast.makeText(this, "Цвет сохранён", Toast.LENGTH_SHORT).show() }
            .setNeutralButton("Свой HEX") { _, _ -> customHex() }
            .show()
    }

    private fun customHex() {
        val input = EditText(this).apply {
            hint = "#RRGGBB"
            setText(String.format("#%06X", Prefs.getColor(this@AdminActivity) and 0xFFFFFF))
        }
        AlertDialog.Builder(this)
            .setTitle("Свой цвет")
            .setView(input)
            .setPositiveButton("OK") { _, _ ->
                try {
                    val hex = input.text.toString().trim().removePrefix("#")
                    Prefs.setColor(this, Color.parseColor("#$hex"))
                    Toast.makeText(this, "Цвет сохранён", Toast.LENGTH_SHORT).show()
                } catch (e: Exception) {
                    Toast.makeText(this, "Неверный HEX", Toast.LENGTH_SHORT).show()
                }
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
