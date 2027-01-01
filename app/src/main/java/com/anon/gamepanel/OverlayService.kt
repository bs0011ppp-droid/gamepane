package com.anon.gamepanel

import android.animation.ObjectAnimator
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

    private fun addChip() {
        val p = Theme.palette(this)

        val chip = TextView(this).apply {
            text = "‹"
            textSize = 22f
            gravity = Gravity.CENTER
            setTextColor(p.accent)
            width = dp(40)
            height = dp(68)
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
                        if (dx > dp(60) && Math.abs(dy) < dp(40) && !swiped) {
                            swiped = true
                            togglePanel()
                            return true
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

    private fun refreshChipColors() {
        if (::chipView.isInitialized) {
            val p = Theme.palette(this)
            chipView.background = chipBg(p)
            (chipView as? TextView)?.setTextColor(p.accent)
        }
    }

    private fun togglePanel() {
        if (panelView != null) {
            wm.removeView(panelView)
            panelView = null
            refreshChipColors()
            return
        }

        val p = Theme.palette(this)
        val pkg = detector.getForegroundPackage() ?: "*"
        val links = db.getForPackage(pkg)
        val session = detector.getSessionText()

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = panelBg(p)
            setPadding(dp(12), dp(12), dp(12), dp(12))
        }

        // Шапка: название + сессия, крестик, шестерёнка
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
            textSize = 14f
            setTextColor(p.accent)
        })
        titleCol.addView(TextView(this).apply {
            text = "Сессия: $session"
            textSize = 11f
            setTextColor(p.textDim)
        })
        headerRow.addView(titleCol)
        headerRow.addView(TextView(this).apply {
            text = "⚙"
            textSize = 16f
            setTextColor(p.accent)
            setPadding(dp(8), 0, dp(8), 0)
            setOnClickListener {
                startActivity(Intent(this@OverlayService, SettingsActivity::class.java)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            }
        })
        headerRow.addView(TextView(this).apply {
            text = "×"
            textSize = 18f
            setTextColor(p.text)
            setPadding(dp(4), 0, dp(4), 0)
            setOnClickListener { togglePanel() }
        })
        root.addView(headerRow)

        root.addView(TextView(this).apply {
            text = "Игра: $pkg"
            textSize = 11f
            setTextColor(p.textDim)
            setPadding(0, dp(4), 0, dp(6))
        })

        if (links.isEmpty()) {
            root.addView(TextView(this).apply {
                text = "Ссылок нет. Добавь в админке."
                setTextColor(p.textDim)
                textSize = 13f
                setPadding(0, dp(4), 0, dp(4))
            })
        } else {
            val grouped = links.groupBy { it.category }
            grouped.forEach { (category, items) ->
                root.addView(TextView(this).apply {
                    text = category
                    setTextColor(p.accent)
                    textSize = 12f
                    setPadding(0, dp(8), 0, dp(2))
                })
                items.forEach { link ->
                    root.addView(TextView(this).apply {
                        text = "▸ ${link.title}" + if (link.note.isNotBlank()) "\n   ${link.note}" else ""
                        setTextColor(p.text)
                        textSize = 14f
                        setPadding(0, dp(6), 0, dp(6))
                        setOnClickListener {
                            startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(link.url))
                                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                        }
                    })
                }
            }
        }

        // Кнопка "+ Добавить" (через PIN)
        root.addView(TextView(this).apply {
            text = "＋ Добавить"
            textSize = 14f
            gravity = Gravity.CENTER
            setTextColor(p.accent)
            setPadding(0, dp(10), 0, dp(4))
            setOnClickListener { promptPin() }
        })

        val lp = WindowManager.LayoutParams(
            dp(230),
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.START or Gravity.CENTER_VERTICAL
            x = -dp(230)
            y = 0
        }

        panelView = root
        wm.addView(root, lp)

        ObjectAnimator.ofInt(lp, "x", -dp(230), dp(48)).apply {
            duration = 180
            start()
            addListener(object : android.animation.AnimatorListenerAdapter() {
                override fun onAnimationEnd(animation: android.animation.Animator) {
                    if (panelView != null) wm.updateViewLayout(root, lp)
                }
            })
        }.start()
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
