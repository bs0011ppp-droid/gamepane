package com.anon.gamepanel

import android.animation.ObjectAnimator
import android.app.*
import android.content.*
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.os.BatteryManager
import android.os.Build
import android.os.IBinder
import android.view.*
import android.widget.*
import androidx.core.app.NotificationCompat
import kotlin.math.abs

class OverlayService : Service() {

    private lateinit var wm: WindowManager
    private lateinit var chipView: View
    private var panelView: View? = null
    private val detector by lazy { GameDetector(this) }
    private val db by lazy { Db(this) }

    override fun onCreate() {
        super.onCreate()
        startForeground(1, buildNotification())
        wm = getSystemService(WINDOW_SERVICE) as WindowManager
        addChip()
        Prefs.setPanelRunning(this, true)
    }

    private fun dp(v: Int): Int = (v * resources.displayMetrics.density).toInt()

    private fun buildNotification(): Notification {
        val ch = NotificationChannel("panel", "Panel", NotificationManager.IMPORTANCE_LOW)
        (getSystemService(NOTIFICATION_SERVICE) as NotificationManager).createNotificationChannel(ch)
        return NotificationCompat.Builder(this, "panel")
            .setContentTitle("GamePanel активна")
            .setSmallIcon(android.R.drawable.ic_menu_manage)
            .build()
    }

    private fun panelBg(p: Theme.Palette): GradientDrawable {
        val alpha = Prefs.getPanelAlpha(this)
        val custom = Prefs.getPanelColor(this)
        val base = if (custom != 0) custom else p.cardBg
        val base2 = if (custom != 0) Theme.dim(custom, 0.7f) else p.bg
        val top = Color.argb(alpha, Color.red(base), Color.green(base), Color.blue(base))
        val bottom = Color.argb(alpha, Color.red(base2), Color.green(base2), Color.blue(base2))
        return GradientDrawable(
            GradientDrawable.Orientation.TOP_BOTTOM,
            intArrayOf(top, bottom)
        ).apply {
            cornerRadius = dp(18).toFloat()
            setStroke(dp(2), p.accent)
        }
    }

    private fun cardBg(p: Theme.Palette): GradientDrawable {
        return GradientDrawable().apply {
            cornerRadius = dp(14).toFloat()
            setColor(p.cardBg)
            setStroke(dp(1), Theme.dim(p.accent, 0.4f))
        }
    }

    private fun chipBg(p: Theme.Palette): GradientDrawable {
        val alpha = Prefs.getPanelAlpha(this)
        val custom = Prefs.getPanelColor(this)
        val base = if (custom != 0) custom else p.cardBg
        return GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = dp(16).toFloat()
            setColor(Color.argb(alpha, Color.red(base), Color.green(base), Color.blue(base)))
            setStroke(dp(2), p.accent)
        }
    }

    private fun calcPct(): Int {
        val overlayOk = android.provider.Settings.canDrawOverlays(this)
        val usageOk = hasUsageStats()
        val panelRunning = Prefs.isPanelRunning(this)
        val batteryOpt = isIgnoringBatteryOptimizations()
        return listOf(overlayOk, usageOk, panelRunning, batteryOpt).count { it } * 25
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

    private fun isIgnoringBatteryOptimizations(): Boolean {
        return try {
            val pm = getSystemService(POWER_SERVICE) as android.os.PowerManager
            pm.isIgnoringBatteryOptimizations(packageName)
        } catch (e: Exception) {
            false
        }
    }

    private fun addChip() {
        val p = Theme.palette(this)

        val chip = TextView(this).apply {
            text = "›\n${calcPct()}%"
            textSize = 13f
            gravity = Gravity.CENTER
            setTextColor(p.accent)
            width = dp(44)
            height = dp(72)
            background = chipBg(p)
        }

        val lp = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.START or Gravity.CENTER_VERTICAL
            x = dp(8)
            y = 0
        }

        chip.setOnTouchListener(object : View.OnTouchListener {
            private var initialX = 0
            private var initialY = 0
            private var touchX = 0f
            private var touchY = 0f
            private var moved = false
            private var swiped = false

            override fun onTouch(v: View, e: MotionEvent): Boolean {
                when (e.action) {
                    MotionEvent.ACTION_DOWN -> {
                        initialX = lp.x
                        initialY = lp.y
                        touchX = e.rawX
                        touchY = e.rawY
                        moved = false
                        swiped = false
                        return true
                    }
                    MotionEvent.ACTION_MOVE -> {
                        val dx = e.rawX - touchX
                        val dy = e.rawY - touchY
                        if (!swiped && abs(dy) < dp(40)) {
                            if (dx > dp(60)) { swiped = true; openPanel(); return true }
                            if (dx < -dp(60)) { swiped = true; closePanel(); return true }
                        }
                        if (dx * dx + dy * dy > dp(10) * dp(10)) moved = true
                        lp.x = initialX + dx.toInt()
                        lp.y = initialY + dy.toInt()
                        wm.updateViewLayout(chip, lp)
                        return true
                    }
                    MotionEvent.ACTION_UP -> {
                        if (!moved && !swiped) togglePanel()
                        return true
                    }
                }
                return false
            }
        })

        chipView = chip
        wm.addView(chipView, lp)
    }

    private fun refreshChip() {
        if (::chipView.isInitialized) {
            val p = Theme.palette(this)
            chipView.background = chipBg(p)
            (chipView as? TextView)?.apply {
                setTextColor(p.accent)
                text = "›\n${calcPct()}%"
            }
        }
    }

    private fun openPanel() {
        if (panelView != null) return
        val p = Theme.palette(this)
        val pkg = detector.getForegroundPackage() ?: "*"
        val links = db.getForPackage(pkg)
        val session = detector.getSessionText()
        val pct = calcPct()

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = panelBg(p)
            setPadding(dp(14), dp(14), dp(14), dp(14))
        }

        val headerRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        val titleCol = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        }
        titleCol.addView(TextView(this).apply {
            text = "GamePanel"
            textSize = 16f
            setTextColor(p.accent)
        })
        titleCol.addView(TextView(this).apply {
            text = "Сессия: $session"
            textSize = 12f
            setTextColor(p.textDim)
        })
        headerRow.addView(titleCol)
        headerRow.addView(TextView(this).apply {
            text = "⚙"
            textSize = 18f
            setTextColor(p.accent)
            setPadding(dp(8), 0, dp(8), 0)
            setOnClickListener {
                startActivity(Intent(this@OverlayService, SettingsActivity::class.java)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            }
        })
        headerRow.addView(TextView(this).apply {
            text = "×"
            textSize = 20f
            setTextColor(p.text)
            setPadding(dp(4), 0, dp(4), 0)
            setOnClickListener { closePanel() }
        })
        root.addView(headerRow)

        root.addView(overlayCard(p, "🎮", "Сейчас в игре", if (pkg != "*") pkg else "Не определено"))

        val optRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            background = cardBg(p)
            setPadding(dp(10), dp(8), dp(10), dp(8))
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = dp(6) }
        }
        optRow.addView(TextView(this).apply {
            text = "⚡"
            textSize = 20f
            setTextColor(p.accent)
        })
        val optCol = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(10), 0, 0, 0)
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        }
        optCol.addView(TextView(this).apply {
            text = "Оптимизация: $pct%"
            textSize = 13f
            setTextColor(p.accent)
        })
        optCol.addView(TextView(this).apply {
            text = "Overlay: ${if (android.provider.Settings.canDrawOverlays(this@OverlayService)) "вкл" else "выкл"} · UsageStats: ${if (hasUsageStats()) "вкл" else "выкл"}"
            textSize = 11f
            setTextColor(p.textDim)
        })
        optCol.addView(TextView(this).apply {
            val wmLocal = getSystemService(WINDOW_SERVICE) as WindowManager
            val hz = try {
                String.format("%.0f Гц", wmLocal.defaultDisplay.refreshRate)
            } catch (e: Exception) {
                "н/д"
            }
            text = "Экран: $hz"
            textSize = 11f
            setTextColor(p.textDim)
        })
        optRow.addView(optCol)
        root.addView(optRow)

        root.addView(overlayCard(p, "🔋", "Батарея", batteryInfoShort()))
        root.addView(overlayCard(p, "🧩", "Моды для этой игры", "Найдено: ${links.size}"))
        root.addView(overlayCard(p, "📱", "Устройство", "${Build.MANUFACTURER} ${Build.MODEL}"))
        root.addView(overlayCard(p, "📶", "Система", systemInfoShort()))

        val btnRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(0, dp(6), 0, 0)
        }
        btnRow.addView(TextView(this).apply {
            text = "Запустить панель"
            textSize = 12f
            gravity = Gravity.CENTER
            setTextColor(p.accent)
            background = cardBg(p)
            setPadding(dp(8), dp(8), dp(8), dp(8))
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
                marginEnd = dp(4)
            }
            setOnClickListener { openPanel() }
        })
        btnRow.addView(TextView(this).apply {
            text = "Остановить"
            textSize = 12f
            gravity = Gravity.CENTER
            setTextColor(0xFFEF4444.toInt())
            background = cardBg(p)
            setPadding(dp(8), dp(8), dp(8), dp(8))
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            setOnClickListener { closePanel() }
        })
        root.addView(btnRow)

        val lp = WindowManager.LayoutParams(
            dp(300),
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.START or Gravity.CENTER_VERTICAL
            x = -dp(300)
            y = 0
        }

        panelView = root
        wm.addView(root, lp)

        ObjectAnimator.ofInt(lp, "x", -dp(300), dp(56)).apply {
            duration = 180
            start()
            addListener(object : android.animation.AnimatorListenerAdapter() {
                override fun onAnimationEnd(animation: android.animation.Animator) {
                    if (panelView != null) wm.updateViewLayout(root, lp)
                }
            })
        }.start()
    }

    private fun overlayCard(p: Theme.Palette, icon: String, title: String, value: String): LinearLayout {
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            background = cardBg(p)
            setPadding(dp(10), dp(8), dp(10), dp(8))
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = dp(6) }
        }
        row.addView(TextView(this).apply {
            text = icon
            textSize = 18f
            setTextColor(p.accent)
            width = dp(28)
        })
        val col = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(6), 0, 0, 0)
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        }
        col.addView(TextView(this).apply {
            text = title
            textSize = 11f
            setTextColor(p.accent)
        })
        col.addView(TextView(this).apply {
            text = value
            textSize = 13f
            setTextColor(p.text)
        })
        row.addView(col)
        row.addView(TextView(this).apply {
            text = "›"
            textSize = 16f
            setTextColor(p.accent)
            setPadding(dp(4), 0, 0, 0)
        })
        return row
    }

    private fun batteryInfoShort(): String {
        val bm = getSystemService(BATTERY_SERVICE) as BatteryManager
        val level = bm.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY)
        val intent = registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        val tempTenths = intent?.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, -1) ?: -1
        val temp = if (tempTenths > 0) String.format("%.1f°C", tempTenths / 10f) else "н/д"
        return "$level% · $temp"
    }

    private fun systemInfoShort(): String {
        val wmLocal = getSystemService(WINDOW_SERVICE) as WindowManager
        val hz = try {
            String.format("%.0f Гц", wmLocal.defaultDisplay.refreshRate)
        } catch (e: Exception) {
            "н/д"
        }
        return "Экран: $hz"
    }

    private fun closePanel() {
        panelView?.let { wm.removeView(it) }
        panelView = null
        refreshChip()
    }

    private fun togglePanel() {
        if (panelView != null) closePanel() else openPanel()
    }

    override fun onDestroy() {
        Prefs.setPanelRunning(this, false)
        super.onDestroy()
        if (::chipView.isInitialized) wm.removeView(chipView)
        panelView?.let { wm.removeView(it) }
    }

    override fun onBind(intent: Intent?): IBinder? = null
}
