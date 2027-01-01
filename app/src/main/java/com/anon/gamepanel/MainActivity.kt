package com.anon.gamepanel

import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.BatteryManager
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.view.Gravity
import android.view.View
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity

class MainActivity : AppCompatActivity() {

    private lateinit var root: LinearLayout
    private val detector by lazy { GameDetector(this) }
    private val db by lazy { Db(this) }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        buildUi()
        if (Build.VERSION.SDK_INT >= 33) {
            requestPermissions(arrayOf(android.Manifest.permission.POST_NOTIFICATIONS), 1)
        }
    }

    override fun onResume() {
        super.onResume()
        buildUi()
    }

    private fun dp(v: Int): Int = (v * resources.displayMetrics.density).toInt()

    private fun roundedBg(color: Int, strokeColor: Int, radiusDp: Int = 16): GradientDrawable {
        return GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = dp(radiusDp).toFloat()
            setColor(color)
            setStroke(dp(2), strokeColor)
        }
    }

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
            setPadding(dp(20), dp(48), dp(20), dp(24))
        }

        root.addView(TextView(this).apply {
            text = "GamePanel"
            textSize = 28f
            setTextColor(p.accent)
            gravity = Gravity.CENTER_HORIZONTAL
        })
        root.addView(TextView(this).apply {
            text = "Играй лучше. Панель под рукой."
            textSize = 13f
            setTextColor(p.textDim)
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(0, dp(4), 0, dp(20))
        })

        val pkg = detector.getForegroundPackage()
        val gameName = packageLabel(pkg)
        root.addView(card(p, "Сейчас в игре", if (pkg != null && pkg != packageName) gameName else "Не определено"))

        val overlayOk = Settings.canDrawOverlays(this)
        val usageOk = hasUsageStats()
        val pct = listOf(overlayOk, usageOk).count { it } * 50
        root.addView(card(p, "Оптимизация", "$pct%\nOverlay: ${if (overlayOk) "вкл" else "выкл"} · UsageStats: ${if (usageOk) "вкл" else "выкл"}"))

        root.addView(card(p, "Батарея", batteryInfo()))

        val links = if (pkg != null) db.getForPackage(pkg) else db.getForPackage("*")
        root.addView(card(p, "Моды для этой игры", "Найдено: ${links.size}"))

        root.addView(button(p, "1. Разрешить overlay", p.accentDim, p.accent) {
            startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                Uri.parse("package:$packageName")))
        })
        root.addView(button(p, "2. Разрешить UsageStats", p.accentDim, p.accent) {
            startActivity(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS))
        })
        root.addView(button(p, "3. Запустить панель", p.accentDim, p.accent) {
            if (!Settings.canDrawOverlays(this@MainActivity)) {
                Toast.makeText(this@MainActivity, "Сначала разреши overlay", Toast.LENGTH_SHORT).show()
            } else {
                startForegroundService(Intent(this@MainActivity, OverlayService::class.java))
                Toast.makeText(this@MainActivity, "Панель запущена. Кнопка ≡ слева.", Toast.LENGTH_LONG).show()
            }
        })
        root.addView(button(p, "Открыть админку", 0xFF2A1B3D.toInt(), 0xFFA855F7.toInt()) {
            startActivity(Intent(this@MainActivity, AdminActivity::class.java))
        })
        root.addView(button(p, "Остановить панель", 0xFF3D1B1B.toInt(), 0xFFEF4444.toInt()) {
            stopService(Intent(this@MainActivity, OverlayService::class.java))
        })

        setContentView(root)
    }

    private fun card(p: Theme.Palette, title: String, value: String): LinearLayout {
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
            addView(TextView(this@MainActivity).apply {
                text = value
                textSize = 18f
                setTextColor(p.text)
                setPadding(0, dp(4), 0, 0)
            })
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
        } else {
            appOps.checkOpNoThrow(android.app.AppOpsManager.OPSTR_GET_USAGE_STATS,
                android.os.Process.myUid(), packageName)
        }
        return mode == android.app.AppOpsManager.MODE_ALLOWED
    }
}
