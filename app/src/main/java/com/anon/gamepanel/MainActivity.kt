package com.anon.gamepanel

import android.app.ActivityManager
import android.app.Dialog
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.BatteryManager
import android.os.Build
import android.os.Bundle
import android.os.PowerManager
import android.provider.Settings
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import java.net.InetSocketAddress
import java.net.Socket

class ProgressRing(context: Context, private var percent: Int, private val ringColor: Int, private val textColor: Int, private val bgColor: Int) : View(context) {

    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val rect = RectF()

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val w = width.toFloat()
        val h = height.toFloat()
        val size = minOf(w, h)
        val stroke = size * 0.12f
        val r = (size - stroke) / 2f
        rect.set(size / 2 - r, size / 2 - r, size / 2 + r, size / 2 + r)

        paint.style = Paint.Style.STROKE
        paint.strokeWidth = stroke
        paint.color = bgColor
        canvas.drawArc(rect, -90f, 360f, false, paint)

        paint.color = ringColor
        canvas.drawArc(rect, -90f, 360f * (percent / 100f), false, paint)

        paint.style = Paint.Style.FILL
        paint.color = textColor
        paint.textAlign = Paint.Align.CENTER
        paint.textSize = size * 0.28f
        val text = "$percent%"
        val y = size / 2f - (paint.descent() + paint.ascent()) / 2f
        canvas.drawText(text, size / 2f, y, paint)
    }
}

class MainActivity : AppCompatActivity() {

    private lateinit var root: LinearLayout
    private lateinit var systemCard: TextView
    private val detector by lazy { GameDetector(this) }
    private val db by lazy { Db(this) }

    private val manualQuestions = listOf(
        "Закрыты все окна и фоновые приложения, кроме нашей панели и игры?",
        "Вы не играете на зарядке?",
        "Энергосбережение отключено?",
        "Wi-Fi 5 ГГц / стабильный интернет?",
        "Чехол снят, телефон не перегревается?",
        "Анимации отключены (0.5x) в «Для разработчиков»?"
    )

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        buildUi()
        if (Build.VERSION.SDK_INT >= 33) {
            requestPermissions(arrayOf(android.Manifest.permission.POST_NOTIFICATIONS), 1)
        }
        measurePing()
    }

    override fun onResume() {
        super.onResume()
        buildUi()
    }

    private fun dp(v: Int): Int = (v * resources.displayMetrics.density).toInt()

    private fun gradBg(top: Int, bottom: Int, stroke: Int, radiusDp: Int = 16): GradientDrawable {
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
            setPadding(dp(20), dp(40), dp(20), dp(24))
        }

        val gearColor = if (Prefs.getGearColor(this) != 0) Prefs.getGearColor(this) else p.accent

        val header = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
        }
        header.addView(TextView(this).apply {
            text = "GamePanel"
            textSize = 28f
            setTextColor(p.accent)
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        })
        header.addView(TextView(this).apply {
            text = "⚙"
            textSize = 24f
            setTextColor(gearColor)
            setPadding(dp(12), dp(4), dp(4), dp(4))
            setOnClickListener {
                startActivity(Intent(this@MainActivity, SettingsActivity::class.java))
            }
        })
        root.addView(header)

        root.addView(TextView(this).apply {
            text = deviceLine()
            textSize = 12f
            setTextColor(p.textDim)
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(0, dp(4), 0, dp(16))
        })

        val pkg = detector.getForegroundPackage()
        val gameName = packageLabel(pkg)
        val inGame = pkg != null && pkg != packageName
        val session = detector.getSessionText()
        root.addView(card(p, "🎮 Сейчас в игре", if (inGame) "$gameName\nСессия: $session" else "Не определено"))

        root.addView(optimizationCard(p))

        root.addView(card(p, "🔋 Батарея", batteryInfo()))

        val links = if (inGame && pkg != null) db.getForPackage(pkg) else db.getForPackage("*")
        root.addView(card(p, "🧩 ${if (inGame) "Моды для этой игры" else "Общие моды"}", "Найдено: ${links.size}"))

        root.addView(card(p, "📱 Устройство", deviceInfo()))

        systemCard = TextView(this).apply {
            text = systemInfo()
            textSize = 16f
            setTextColor(p.text)
            setPadding(0, dp(4), 0, 0)
        }
        root.addView(cardView(p, "📶 Система", systemCard))

        root.addView(button(p, "🚀 Запустить панель", p.accentDim, p.accent) {
            if (!Settings.canDrawOverlays(this@MainActivity)) {
                Toast.makeText(this@MainActivity, "Разреши показ поверх других окон", Toast.LENGTH_SHORT).show()
                startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                    Uri.parse("package:$packageName")))
            } else if (!hasUsageStats()) {
                Toast.makeText(this@MainActivity, "Разреши доступ к статистике", Toast.LENGTH_SHORT).show()
                startActivity(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS))
            } else {
                startForegroundService(Intent(this@MainActivity, OverlayService::class.java))
                Toast.makeText(this@MainActivity, "Панель запущена. Язычок слева.", Toast.LENGTH_LONG).show()
            }
        })
        root.addView(button(p, "⚙️ Открыть админку", 0xFF2A1B3D.toInt(), 0xFFA855F7.toInt()) {
            startActivity(Intent(this@MainActivity, AdminActivity::class.java))
        })
        root.addView(button(p, "⏹ Остановить панель", 0xFF3D1B1B.toInt(), 0xFFEF4444.toInt()) {
            stopService(Intent(this@MainActivity, OverlayService::class.java))
        })

        setContentView(root)
    }

    private fun getCheckedManual(): Set<Int> {
        val s = Prefs.getChecklist(this)
        if (s.isBlank()) return emptySet()
        return s.split(",").mapNotNull { it.trim().toIntOrNull() }.toSet()
    }

    private fun saveCheckedManual(set: Set<Int>) {
        Prefs.setChecklist(this, set.joinToString(","))
    }

    private fun calcPct(): Int {
        val overlayOk = Settings.canDrawOverlays(this)
        val usageOk = hasUsageStats()
        val panelRunning = Prefs.isPanelRunning(this)
        val batteryOpt = isIgnoringBatteryOptimizations()
        val auto = listOf(overlayOk, usageOk, panelRunning, batteryOpt).count { it }
        val manual = getCheckedManual().size
        val total = 4 + manualQuestions.size
        return ((auto + manual) * 100 / total).coerceIn(0, 100)
    }

    private fun optimizationCard(p: Theme.Palette): LinearLayout {
        val pct = calcPct()
        val overlayOk = Settings.canDrawOverlays(this)
        val usageOk = hasUsageStats()
        val panelRunning = Prefs.isPanelRunning(this)
        val batteryOpt = isIgnoringBatteryOptimizations()
        val fps = if (ShizukuHelper.hasPermission()) {
            val pkgNow = detector.getForegroundPackage()
            if (pkgNow != null) ShizukuHelper.readFpsValue(pkgNow) else -1
        } else -1

        val rootCard = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = gradBg(p.cardBg, 0xFF0A1018.toInt(), p.border, 18)
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = dp(12) }
            setPadding(dp(12), dp(10), dp(12), dp(10))
        }

        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }

        val ring = ProgressRing(this, pct, p.accent, p.text, Theme.dim(p.accent, 0.25f)).apply {
            layoutParams = LinearLayout.LayoutParams(dp(84), dp(84))
        }
        row.addView(ring)

        val hz = try {
            String.format("%.0f Гц", windowManager.defaultDisplay.refreshRate)
        } catch (e: Exception) {
            "н/д"
        }

        val textCol = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(14), 0, 0, 0)
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        }
        textCol.addView(TextView(this).apply {
            text = "⚡ Оптимизация"
            textSize = 13f
            setTextColor(p.accent)
        })
        textCol.addView(TextView(this).apply {
            text = "Overlay: ${if (overlayOk) "вкл" else "выкл"} · UsageStats: ${if (usageOk) "вкл" else "выкл"}"
            textSize = 12f
            setTextColor(p.textDim)
            setPadding(0, dp(4), 0, 0)
        })
        textCol.addView(TextView(this).apply {
            text = "Панель: ${if (panelRunning) "вкл" else "выкл"} · Батарея: ${if (batteryOpt) "ок" else "нет"}"
            textSize = 12f
            setTextColor(p.textDim)
            setPadding(0, dp(2), 0, 0)
        })
        textCol.addView(TextView(this).apply {
            text = "Экран: $hz"
            textSize = 12f
            setTextColor(p.textDim)
            setPadding(0, dp(2), 0, 0)
        })
        textCol.addView(TextView(this).apply {
            text = if (fps > 0) "FPS: $fps" else "FPS: н/д"
            textSize = 12f
            setTextColor(p.textDim)
            setPadding(0, dp(2), 0, 0)
        })
        row.addView(textCol)

        row.addView(TextView(this).apply {
            text = "!"
            textSize = 18f
            setTextColor(p.accent)
            setPadding(dp(8), 0, 0, 0)
            setOnClickListener { showTips() }
        })

        rootCard.addView(row)

        val checked = getCheckedManual()
        manualQuestions.forEachIndexed { i, q ->
            val isChecked = checked.contains(i)
            val item = TextView(this)
            item.text = "${if (isChecked) "☑" else "☐"} $q"
            item.textSize = 12f
            item.setTextColor(if (isChecked) p.accent else p.textDim)
            item.setPadding(0, dp(4), 0, dp(4))
            item.setOnClickListener {
                val newSet = checked.toMutableSet()
                if (newSet.contains(i)) newSet.remove(i) else newSet.add(i)
                saveCheckedManual(newSet)
                buildUi()
            }
            rootCard.addView(item)
        }

        return rootCard
    }

    private fun getTips(): List<String> {
        val tips = mutableListOf<String>()
        if (!Settings.canDrawOverlays(this)) tips.add("Разреши показ поверх других окон — иначе панель не появится.")
        if (!hasUsageStats()) tips.add("Разреши доступ к статистике использования — иначе игра не определится.")
        if (!Prefs.isPanelRunning(this)) tips.add("Нажми «Запустить панель» — сейчас сервис не работает.")
        if (!isIgnoringBatteryOptimizations()) tips.add("Исключи GamePanel из оптимизации батареи — сервис не будет убиваться.")
        val intent = registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        val tempTenths = intent?.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, -1) ?: -1
        if (tempTenths > 400) tips.add("Телефон греется (${tempTenths / 10f}°C) — снизь яркость, сними чехол, не заряжай во время игры.")
        tips.add("Снизь яркость экрана в игре — меньше нагрев и стабильнее FPS.")
        tips.add("Играй на Wi-Fi 5 ГГц — ниже пинг и стабильнее соединение.")
        tips.add("Не заряжай телефон во время игры — меньше нагрев и троттлинг.")
        tips.add("Сними чехол на долгих сессиях — лучше отвод тепла.")
        tips.add("Отключи анимации в «Для разработчиков» (0.5x) — интерфейс быстрее.")
        tips.add("Включи «Не беспокоить» в игре — меньше отвлечений.")
        tips.add("Закрой фоновые приложения перед игрой — освободи RAM.")
        tips.add("Держи 20–80% заряда — батарея служит дольше и меньше греется.")
        return tips
    }

    private fun showTips() {
        val p = Theme.palette(this)
        val dialog = Dialog(this)
        val box = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = gradBg(p.cardBg, p.bg, p.accent, 20)
            setPadding(dp(20), dp(18), dp(20), dp(18))
        }
        box.addView(TextView(this).apply {
            text = "💡 Советы"
            textSize = 18f
            setTextColor(p.accent)
            setPadding(0, 0, 0, dp(10))
        })
        val scroll = ScrollView(this)
        val tipsCol = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        getTips().forEach { tip ->
            tipsCol.addView(TextView(this).apply {
                text = "• $tip"
                textSize = 14f
                setTextColor(p.text)
                setPadding(0, dp(5), 0, dp(5))
            })
        }
        scroll.addView(tipsCol)
        box.addView(scroll, LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            dp(320)
        ))
        box.addView(TextView(this).apply {
            text = "ОК"
            textSize = 15f
            setTextColor(p.accent)
            gravity = Gravity.END
            setPadding(dp(12), dp(12), dp(12), 0)
            setOnClickListener { dialog.dismiss() }
        })
        dialog.setContentView(box)
        dialog.window?.setLayout(
            (resources.displayMetrics.widthPixels * 0.88).toInt(),
            ViewGroup.LayoutParams.WRAP_CONTENT
        )
        dialog.show()
    }

    private fun isIgnoringBatteryOptimizations(): Boolean {
        return try {
            val pm = getSystemService(Context.POWER_SERVICE) as PowerManager
            pm.isIgnoringBatteryOptimizations(packageName)
        } catch (e: Exception) {
            false
        }
    }

    private fun deviceLine(): String = "${Build.MANUFACTURER} ${Build.MODEL} · Android ${Build.VERSION.RELEASE}"

    private fun deviceInfo(): String {
        return "${Build.MANUFACTURER} ${Build.MODEL}\nAndroid ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})"
    }

    private fun systemInfo(): String {
        val am = getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
        val mi = ActivityManager.MemoryInfo()
        am.getMemoryInfo(mi)
        val totalGb = mi.totalMem / (1024.0 * 1024.0 * 1024.0)
        val availGb = mi.availMem / (1024.0 * 1024.0 * 1024.0)
        val usedGb = totalGb - availGb

        val hz = try {
            val display = windowManager.defaultDisplay
            String.format("%.0f Гц", display.refreshRate)
        } catch (e: Exception) {
            "н/д"
        }

        return String.format("RAM: %.2f / %.2f ГБ\nЭкран: %s", usedGb, totalGb, hz)
    }

    private fun measurePing() {
        Thread {
            val ms = try {
                val s = Socket()
                val t0 = System.nanoTime()
                s.connect(InetSocketAddress("8.8.8.8", 53), 1500)
                val dt = (System.nanoTime() - t0) / 1_000_000
                s.close()
                dt
            } catch (e: Exception) {
                -1L
            }
            runOnUiThread {
                if (::systemCard.isInitialized) {
                    val text = if (ms >= 0) "Пинг: ${ms} мс" else "Пинг: н/д"
                    systemCard.text = "${systemInfo()}\n$text"
                }
            }
        }.start()
    }

    private fun card(p: Theme.Palette, title: String, value: String): LinearLayout {
        val valueView = TextView(this).apply {
            text = value
            textSize = 16f
            setTextColor(p.text)
            setPadding(0, dp(4), 0, 0)
        }
        return cardView(p, title, valueView)
    }

    private fun cardView(p: Theme.Palette, title: String, valueView: TextView): LinearLayout {
        return LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = gradBg(p.cardBg, 0xFF0A1018.toInt(), p.border, 18)
            setPadding(dp(18), dp(14), dp(18), dp(14))
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = dp(12) }
            addView(TextView(this@MainActivity).apply {
                text = title
                textSize = 12f
                setTextColor(p.accent)
            })
            addView(valueView)
            setOnClickListener {
                startActivity(Intent(this@MainActivity, AdminActivity::class.java))
            }
        }
    }

    private fun button(p: Theme.Palette, text: String, bgColor: Int, strokeColor: Int, onClick: View.OnClickListener): Button {
        return Button(this).apply {
            this.text = text
            setTextColor(p.text)
            background = gradBg(bgColor, Theme.dim(bgColor, 0.6f), strokeColor, 22)
            setOnClickListener(onClick)
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = dp(10) }
        }
    }

    private fun batteryInfo(): String {
        val bm = getSystemService(Context.BATTERY_SERVICE) as BatteryManager
        val level = bm.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY)
        val intent = registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        val tempTenths = intent?.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, -1) ?: -1
        val temp = if (tempTenths > 0) String.format("%.1f°C", tempTenths / 10f) else "н/д"
        val status = when (intent?.getIntExtra(BatteryManager.EXTRA_STATUS, -1)) {
            BatteryManager.BATTERY_STATUS_CHARGING -> "заряжается"
            BatteryManager.BATTERY_STATUS_FULL -> "полная"
            BatteryManager.BATTERY_STATUS_DISCHARGING -> "разряжается"
            else -> "—"
        }
        return "$level%\nТемпература: $temp · $status"
    }

    private fun packageLabel(pkg: String?): String {
        if (pkg == null) return "Не определено"
        return try {
            val info = packageManager.getApplicationInfo(pkg, 0)
            packageManager.getApplicationLabel(info).toString()
        } catch (e: Exception) {
            pkg
        }
    }

    private fun hasUsageStats(): Boolean {
        val appOps = getSystemService(APP_OPS_SERVICE) as android.app.AppOpsManager
        val mode = if (Build.VERSION.SDK_INT >= 29) {
            appOps.unsafeCheckOpNoThrow(android.app.AppOpsManager.OPSTR_GET_USAGE_STATS,
                android.os.Process.myUid(), packageName)
        }         } else {
            appOps.checkOpNoThrow(android.app.AppOpsManager.OPSTR_GET_USAGE_STATS,
                android.os.Process.myUid(), packageName)
        }
        return mode == android.app.AppOpsManager.MODE_ALLOWED
    }
}
