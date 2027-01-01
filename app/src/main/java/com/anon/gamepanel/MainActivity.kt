package com.anon.gamepanel

import android.content.Intent
import android.net.Uri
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

    private fun buildUi() {
        val p = Theme.palette(this)
        root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(p.bg)
            setPadding(32, 64, 32, 32)
        }

        root.addView(TextView(this).apply {
            text = "GamePanel"
            textSize = 26f
            setTextColor(p.accent)
            gravity = Gravity.CENTER_HORIZONTAL
        })
        root.addView(TextView(this).apply {
            text = "Играй лучше. Панель под рукой."
            textSize = 13f
            setTextColor(p.textDim)
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(0, 4, 0, 24)
        })

        val pkg = detector.getForegroundPackage()
        val gameName = packageLabel(pkg)
        root.addView(card(p, "Сейчас в игре", if (pkg != null && pkg != packageName) gameName else "Не определено"))

        val overlayOk = Settings.canDrawOverlays(this)
        val usageOk = hasUsageStats()
        val pct = listOf(overlayOk, usageOk).count { it } * 50
        root.addView(card(p, "Оптимизация", "$pct%\nOverlay: ${if (overlayOk) "вкл" else "выкл"} · UsageStats: ${if (usageOk) "вкл" else "выкл"}"))

        val links = if (pkg != null) db.getForPackage(pkg) else db.getForPackage("*")
        root.addView(card(p, "Моды для этой игры", "Найдено: ${links.size}"))

        root.addView(button(p, "1. Разрешить overlay") {
            startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                Uri.parse("package:$packageName")))
        })
        root.addView(button(p, "2. Разрешить UsageStats") {
            startActivity(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS))
        })
        root.addView(button(p, "3. Запустить панель") {
            if (!Settings.canDrawOverlays(this@MainActivity)) {
                Toast.makeText(this@MainActivity, "Сначала разреши overlay", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }
            startForegroundService(Intent(this@MainActivity, OverlayService::class.java))
            Toast.makeText(this@MainActivity, "Панель запущена. Кнопка ≡ слева.", Toast.LENGTH_LONG).show()
        })
        root.addView(button(p, "Открыть админку") {
            startActivity(Intent(this@MainActivity, AdminActivity::class.java))
        })
        root.addView(button(p, "Остановить панель") {
            stopService(Intent(this@MainActivity, OverlayService::class.java))
        })

        setContentView(root)
    }

    private fun card(p: Theme.Palette, title: String, value: String): LinearLayout {
        return LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(p.cardBg)
            setPadding(24, 20, 24, 20)
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = 16 }
            addView(TextView(this@MainActivity).apply {
                text = title
                textSize = 13f
                setTextColor(p.textDim)
            })
            addView(TextView(this@MainActivity).apply {
                text = value
                textSize = 18f
                setTextColor(p.text)
                setPadding(0, 6, 0, 0)
            })
            setOnClickListener {
                startActivity(Intent(this@MainActivity, AdminActivity::class.java))
            }
        }
    }

    private fun button(p: Theme.Palette, text: String, onClick: View.OnClickListener): Button {
        return Button(this).apply {
            this.text = text
            setTextColor(p.text)
            setBackgroundColor(p.accentDim)
            setOnClickListener(onClick)
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = 12 }
        }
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
