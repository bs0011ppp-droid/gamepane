package com.anon.gamepanel

import android.app.*
import android.content.*
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.IBinder
import android.text.InputType
import android.view.*
import android.widget.*
import androidx.core.app.NotificationCompat

class OverlayService : Service() {

    private lateinit var wm: WindowManager
    private lateinit var chipView: View
    private var panelView: View? = null
    private val detector by lazy { GameDetector(this) }
    private val db by lazy { Db(this) }

    private var chipX = 0
    private var chipY = 0

    override fun onCreate() {
        super.onCreate()
        startForeground(1, buildNotification())
        wm = getSystemService(WINDOW_SERVICE) as WindowManager
        addChip()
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
        val top = Color.argb(alpha, Color.red(p.cardBg), Color.green(p.cardBg), Color.blue(p.cardBg))
        val bottom = Color.argb(alpha, Color.red(p.bg), Color.green(p.bg), Color.blue(p.bg))
        return GradientDrawable(
            GradientDrawable.Orientation.TOP_BOTTOM,
            intArrayOf(top, bottom)
        ).apply {
            cornerRadius = dp(18).toFloat()
            setStroke(dp(2), p.accent)
        }
    }

    private fun addChip() {
        val p = Theme.palette(this)
        val alpha = Prefs.getPanelAlpha(this)

        val chip = TextView(this).apply {
            text = "‹"
            textSize = 24f
            gravity = Gravity.CENTER
            setTextColor(p.accent)
            width = dp(44)
            height = dp(72)
            background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = dp(16).toFloat()
                setColor(Color.argb(alpha, Color.red(p.cardBg), Color.green(p.cardBg), Color.blue(p.cardBg)))
                setStroke(dp(2), p.accent)
            }
        }

        val lp = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.START or Gravity.CENTER_VERTICAL
            x = 0
            y = 0
        }

        chip.setOnTouchListener(object : View.OnTouchListener {
            private var initialX = 0
            private var initialY = 0
            private var touchX = 0f
            private var touchY = 0f
            private var moved = false

            override fun onTouch(v: View, e: MotionEvent): Boolean {
                when (e.action) {
                    MotionEvent.ACTION_DOWN -> {
                        initialX = lp.x
                        initialY = lp.y
                        touchX = e.rawX
                        touchY = e.rawY
                        moved = false
                        return true
                    }
                    MotionEvent.ACTION_MOVE -> {
                        val dx = e.rawX - touchX
                        val dy = e.rawY - touchY
                        if (dx * dx + dy * dy > dp(10) * dp(10)) moved = true
                        lp.x = initialX + dx.toInt()
                        lp.y = initialY + dy.toInt()
                        wm.updateViewLayout(chip, lp)
                        return true
                    }
                    MotionEvent.ACTION_UP -> {
                        if (!moved) togglePanel()
                        return true
                    }
                }
                return false
            }
        })

        chipView = chip
        wm.addView(chipView, lp)
    }

    private fun togglePanel() {
        if (panelView != null) {
            wm.removeView(panelView)
            panelView = null
            return
        }

        val p = Theme.palette(this)
        val pkg = detector.getForegroundPackage() ?: "*"
        val links = db.getForPackage(pkg)

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = panelBg(p)
            setPadding(dp(18), dp(18), dp(18), dp(18))
        }

        val header = TextView(this).apply {
            text = "Игра: $pkg\n(долгий тап — админка)"
            setTextColor(p.text)
            textSize = 13f
        }
        root.addView(header)

        if (links.isEmpty()) {
            root.addView(TextView(this).apply {
                text = "Ссылок нет. Добавь в админке."
                setTextColor(p.textDim)
                setPadding(0, dp(12), 0, 0)
            })
        } else {
            val grouped = links.groupBy { it.category }
            grouped.forEach { (category, items) ->
                root.addView(TextView(this).apply {
                    text = category
                    setTextColor(p.accent)
                    textSize = 14f
                    setPadding(0, dp(14), 0, dp(4))
                })
                items.forEach { link ->
                    root.addView(TextView(this).apply {
                        text = "▸ ${link.title}" + if (link.note.isNotBlank()) "\n   ${link.note}" else ""
                        setTextColor(p.text)
                        textSize = 15f
                        setPadding(0, dp(10), 0, dp(10))
                        setOnClickListener {
                            startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(link.url))
                                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                        }
                    })
                }
            }
        }

        header.setOnLongClickListener { promptPin(); true }

        val lp = WindowManager.LayoutParams(
            dp(280),
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.START or Gravity.CENTER_VERTICAL
            x = dp(60)
            y = 0
        }

        panelView = root
        wm.addView(root, lp)
    }

    private fun promptPin() {
        val input = EditText(this).apply { inputType = InputType.TYPE_CLASS_NUMBER }
        AlertDialog.Builder(this)
            .setTitle("PIN админа")
            .setView(input)
            .setPositiveButton("OK") { _, _ ->
                if (input.text.toString() == Prefs.getPin(this)) {
                    startActivity(Intent(this, AdminActivity::class.java)
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                } else {
                    Toast.makeText(this, "Неверный PIN", Toast.LENGTH_SHORT).show()
                }
            }
            .setNegativeButton("Отмена", null)
            .show()
    }

    override fun onDestroy() {
        super.onDestroy()
        if (::chipView.isInitialized) wm.removeView(chipView)
        panelView?.let { wm.removeView(it) }
    }

    override fun onBind(intent: Intent?): IBinder? = null
}
