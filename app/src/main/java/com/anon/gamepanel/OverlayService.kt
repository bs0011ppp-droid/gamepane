package com.anon.gamepanel

import android.app.*
import android.content.*
import android.graphics.PixelFormat
import android.net.Uri
import android.os.IBinder
import android.text.InputType
import android.view.*
import android.widget.*
import androidx.core.app.NotificationCompat

class OverlayService : Service() {

    private lateinit var wm: WindowManager
    private lateinit var buttonView: View
    private var panelView: View? = null
    private val detector by lazy { GameDetector(this) }
    private val db by lazy { Db(this) }

    override fun onCreate() {
        super.onCreate()
        startForeground(1, buildNotification())
        wm = getSystemService(WINDOW_SERVICE) as WindowManager
        addFloatingButton()
    }

    private fun buildNotification(): Notification {
        val ch = NotificationChannel("panel", "Panel", NotificationManager.IMPORTANCE_LOW)
        (getSystemService(NOTIFICATION_SERVICE) as NotificationManager).createNotificationChannel(ch)
        return NotificationCompat.Builder(this, "panel")
            .setContentTitle("GamePanel активна")
            .setSmallIcon(android.R.drawable.ic_menu_manage)
            .build()
    }

    private fun addFloatingButton() {
        val lp = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
            PixelFormat.TRANSLUCENT
        ).apply { gravity = Gravity.START or Gravity.CENTER_VERTICAL; x = 0 }

        buttonView = TextView(this).apply {
            text = "≡"
            textSize = 22f
            setTextColor(0xFFFFFFFF.toInt())
            setBackgroundColor(Prefs.getColor(this@OverlayService))
            setPadding(28, 18, 28, 18)
            setOnClickListener { togglePanel() }
        }
        wm.addView(buttonView, lp)
    }

    private fun togglePanel() {
        if (panelView != null) { wm.removeView(panelView); panelView = null; return }

        val pkg = detector.getForegroundPackage() ?: "*"
        val links = db.getForPackage(pkg)

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Prefs.getColor(this@OverlayService))
            setPadding(24, 24, 24, 24)
        }

        val header = TextView(this).apply {
            text = "Игра: $pkg\n(долгий тап — админка)"
            setTextColor(0xFFFFFFFF.toInt())
            textSize = 13f
        }
        root.addView(header)

        if (links.isEmpty()) {
            root.addView(TextView(this).apply {
                text = "Ссылок нет. Добавь в админке."
                setTextColor(0xFFAAAAAA.toInt())
                setPadding(0, 16, 0, 0)
            })
        }

        links.forEach { link ->
            root.addView(TextView(this).apply {
                text = "▸ ${link.title}" + if (link.note.isNotBlank()) "\n   ${link.note}" else ""
                setTextColor(0xFF80CBC4.toInt())
                textSize = 16f
                setPadding(0, 16, 0, 16)
                setOnClickListener {
                    startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(link.url))
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                }
            })
        }

        header.setOnLongClickListener { promptPin(); true }

        val lp = WindowManager.LayoutParams(
            600,
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
            PixelFormat.TRANSLUCENT
        ).apply { gravity = Gravity.START or Gravity.CENTER_VERTICAL; x = 90 }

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
                } else Toast.makeText(this, "Неверный PIN", Toast.LENGTH_SHORT).show()
            }
            .setNegativeButton("Отмена", null)
            .show()
    }

    override fun onDestroy() {
        super.onDestroy()
        if (::buttonView.isInitialized) wm.removeView(buttonView)
        panelView?.let { wm.removeView(it) }
    }

    override fun onBind(intent: Intent?): IBinder? = null
}
