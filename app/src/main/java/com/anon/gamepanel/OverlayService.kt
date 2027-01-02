package com.anon.gamepanel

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
    private var panelLp: WindowManager.LayoutParams? = null
    private var progress = 0f
    private var animator: android.animation.ValueAnimator? = null
    private val handler = android.os.Handler(android.os.Looper.getMainLooper())
    private val tracker = object : Runnable {
        override fun run() {
            try {
                Games.update(this@OverlayService)
            } catch (e: Exception) {
            }
            handler.postDelayed(this, 2000)
        }
    }
    private val db by lazy { Db(this) }

    override fun onCreate() {
        super.onCreate()
        startForeground(1, buildNotification())
        wm = getSystemService(WINDOW_SERVICE) as WindowManager
        Prefs.setPanelRunning(this, true)
        addChip()
        handler.post(tracker)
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
            private var startY = 0
            private var touchX = 0f
            private var touchY = 0f
            private var base = 0f
            private var mode = 0 // 0 тап, 1 свайп панели, 2 перенос язычка

            override fun onTouch(v: View, e: MotionEvent): Boolean {
                val dx = e.rawX - touchX
                val dy = e.rawY - touchY
                when (e.actionMasked) {
                    MotionEvent.ACTION_DOWN -> {
                        startY = lp.y
                        touchX = e.rawX
                        touchY = e.rawY
                        mode = 0
                    }
                    MotionEvent.ACTION_MOVE -> {
                        if (mode == 0 && (abs(dx) > dp(10) || abs(dy) > dp(10))) {
                            mode = if (abs(dx) > abs(dy)) 1 else 2
                            if (mode == 1) {
                                showPanel()
                                animator?.cancel()
                                base = progress
                            }
                        }
                        if (mode == 1) setProgress(base + dx / dp(220))
                        if (mode == 2) {
                            lp.y = startY + dy.toInt()
                            wm.updateViewLayout(chip, lp)
                        }
                    }
                    MotionEvent.ACTION_UP -> {
                        if (mode == 0) togglePanel()
                        if (mode == 1) settle(dx)
                    }
                    MotionEvent.ACTION_CANCEL -> if (mode == 1) settle(0f)
                }
                return true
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

    private fun showPanel() {
        if (panelView != null) return
        val p = Theme.palette(this)
        try {
            Games.update(this)
        } catch (e: Exception) {
        }
        val game = Games.current
        val links = db.getForPackage(game ?: "*")
        val session = Games.format(Games.sessionMs())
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
            text = if (game != null) Games.label(this@OverlayService, game) else "GamePanel"
            textSize = 16f
            setTextColor(p.accent)
        })
        titleCol.addView(TextView(this).apply {
            text = if (game != null) "Сессия: $session" else "Игра не запущена"
            textSize = 12f
            setTextColor(p.textDim)
        })
        if (game != null) {
            headerRow.addView(ImageView(this).apply {
                setImageDrawable(Games.icon(this@OverlayService, game))
                layoutParams = LinearLayout.LayoutParams(dp(44), dp(44)).apply { marginEnd = dp(10) }
            })
        }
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
            setOnClickListener { animateTo(0f) }
        })
        root.addView(headerRow)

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

        root.addView(overlayCard(p, "🔋", "Батарея", batteryInfoShort(),
            details = batteryDetails()))
        root.addView(overlayCard(p, "💡", "Советы и настройки", "Нажми, чтобы открыть",
            details = Games.tips(game)))
        root.addView(overlayCard(p, "🧩", "Моды для этой игры", "Найдено: ${links.size}",
            details = "Найдено: ${links.size}\nСписок модов в разработке"))
        root.addView(overlayCard(p, "📱", "Устройство", "${Build.MANUFACTURER} ${Build.MODEL}",
            details = "${Build.MANUFACTURER} ${Build.MODEL}\nAndroid ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})"))
        root.addView(overlayCard(p, "📶", "Система", systemInfoShort(),
            details = systemDetails()))

        val btnRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(0, dp(6), 0, 0)
        }
        btnRow.addView(TextView(this).apply {
            text = "Остановить"
            textSize = 12f
            gravity = Gravity.CENTER
            setTextColor(0xFFEF4444.toInt())
            background = cardBg(p)
            setPadding(dp(8), dp(8), dp(8), dp(8))
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            setOnClickListener { stopSelf() }
        })
        root.addView(btnRow)

        val recent = Games.history(this).filter { it.pkg != game }
        if (recent.isNotEmpty()) {
            root.addView(TextView(this).apply {
                text = "Недавние"
                textSize = 11f
                setTextColor(p.textDim)
                setPadding(0, dp(8), 0, dp(4))
            })
            val row = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
            recent.take(4).forEach { item ->
                row.addView(LinearLayout(this).apply {
                    orientation = LinearLayout.VERTICAL
                    gravity = Gravity.CENTER_HORIZONTAL
                    layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
                    addView(ImageView(this@OverlayService).apply {
                        setImageDrawable(Games.icon(this@OverlayService, item.pkg))
                        layoutParams = LinearLayout.LayoutParams(dp(40), dp(40))
                    })
                    addView(TextView(this@OverlayService).apply {
                        text = Games.format(item.durationMs)
                        textSize = 10f
                        setTextColor(p.textDim)
                    })
                })
            }
            root.addView(row)
        }

        val scroll = SwipeScroll(this).apply { addView(root) }
        val screen = resources.displayMetrics
        root.measure(
            View.MeasureSpec.makeMeasureSpec(dp(300), View.MeasureSpec.EXACTLY),
            View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED)
        )

        val lp = WindowManager.LayoutParams(
            dp(300),
            minOf(root.measuredHeight, screen.heightPixels - dp(32)),
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.START or Gravity.CENTER_VERTICAL
            x = -dp(300)
        }

        panelView = scroll
        panelLp = lp
        progress = 0f
        wm.addView(scroll, lp)
    }

    private fun setProgress(value: Float) {
        val view = panelView ?: return
        val lp = panelLp ?: return
        progress = value.coerceIn(0f, 1f)
        lp.x = -dp(300) + (progress * dp(356)).toInt()
        view.alpha = progress
        wm.updateViewLayout(view, lp)
    }

    private fun animateTo(target: Float) {
        animator?.cancel()
        animator = android.animation.ValueAnimator.ofFloat(progress, target).apply {
            duration = 180
            addUpdateListener { setProgress(it.animatedValue as Float) }
            addListener(object : android.animation.AnimatorListenerAdapter() {
                private var cancelled = false
                override fun onAnimationCancel(animation: android.animation.Animator) {
                    cancelled = true
                }
                override fun onAnimationEnd(animation: android.animation.Animator) {
                    if (!cancelled && target == 0f) closePanel()
                }
            })
            start()
        }
    }

    // Быстрый свайп решает по направлению, медленный по середине пути
    private fun settle(dx: Float) {
        val target = when {
            dx > dp(60) -> 1f
            dx < -dp(60) -> 0f
            progress > 0.5f -> 1f
            else -> 0f
        }
        animateTo(target)
    }

    // Панель: вертикально прокручивается, свайпом влево закрывается
    private inner class SwipeScroll(ctx: Context) : ScrollView(ctx) {
        private var downX = 0f
        private var downY = 0f

        override fun onInterceptTouchEvent(ev: MotionEvent): Boolean {
            if (ev.actionMasked == MotionEvent.ACTION_DOWN) {
                downX = ev.rawX
                downY = ev.rawY
            }
            val dx = ev.rawX - downX
            if (ev.actionMasked == MotionEvent.ACTION_MOVE &&
                dx < -dp(16) && abs(dx) > abs(ev.rawY - downY)) {
                animator?.cancel()
                return true
            }
            return super.onInterceptTouchEvent(ev)
        }

        override fun onTouchEvent(ev: MotionEvent): Boolean {
            val dx = ev.rawX - downX
            val horizontal = dx < -dp(16) && abs(dx) > abs(ev.rawY - downY)
            when (ev.actionMasked) {
                MotionEvent.ACTION_MOVE -> if (horizontal) {
                    setProgress(1f + dx / dp(220))
                    return true
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> if (progress < 1f) {
                    settle(dx)
                    return true
                }
            }
            return super.onTouchEvent(ev)
        }
    }

    private fun overlayCard(
        p: Theme.Palette, icon: String, title: String, value: String,
        details: String? = null, onClick: (() -> Unit)? = null
    ): LinearLayout {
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
        val valueView = TextView(this).apply {
            text = value
            textSize = 13f
            setTextColor(p.text)
        }
        col.addView(valueView)
        row.addView(col)
        val arrow = TextView(this).apply {
            text = "›"
            textSize = 16f
            setTextColor(p.accent)
            setPadding(dp(4), 0, 0, 0)
        }
        row.addView(arrow)
        row.setOnClickListener {
            if (onClick != null) {
                onClick()
            } else if (details != null) {
                val open = valueView.text.toString() == value
                valueView.text = if (open) details else value
                arrow.rotation = if (open) 90f else 0f
            }
        }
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

    private fun batteryDetails(): String {
        val intent = registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        val status = when (intent?.getIntExtra(BatteryManager.EXTRA_STATUS, -1)) {
            BatteryManager.BATTERY_STATUS_CHARGING -> "заряжается"
            BatteryManager.BATTERY_STATUS_FULL -> "полная"
            BatteryManager.BATTERY_STATUS_DISCHARGING -> "разряжается"
            else -> "—"
        }
        val volts = (intent?.getIntExtra(BatteryManager.EXTRA_VOLTAGE, 0) ?: 0) / 1000f
        return "${batteryInfoShort()}\nСостояние: $status\nНапряжение: ${String.format("%.2f В", volts)}"
    }

    private fun systemDetails(): String {
        val am = getSystemService(ACTIVITY_SERVICE) as ActivityManager
        val mi = ActivityManager.MemoryInfo()
        am.getMemoryInfo(mi)
        val gb = 1024.0 * 1024.0 * 1024.0
        val ram = String.format("RAM свободно: %.2f из %.2f ГБ", mi.availMem / gb, mi.totalMem / gb)
        return "${systemInfoShort()}\n$ram"
    }    private fun systemInfoShort(): String {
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
        panelLp = null
        progress = 0f
        refreshChip()
    }

    private fun togglePanel() {
        if (panelView != null) {
            animateTo(0f)
        } else {
            showPanel()
            animateTo(1f)
        }
    }

    override fun onDestroy() {
        Prefs.setPanelRunning(this, false)
        super.onDestroy()
        handler.removeCallbacks(tracker)
        animator?.cancel()
        Games.finish(this)
        if (::chipView.isInitialized) wm.removeView(chipView)
        panelView?.let { wm.removeView(it) }
    }

    override fun onBind(intent: Intent?): IBinder? = null
}
