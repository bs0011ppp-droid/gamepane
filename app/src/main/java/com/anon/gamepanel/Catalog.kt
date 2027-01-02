package com.anon.gamepanel

import android.app.Service
import android.content.Context
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView

object Catalog {
    private val games = listOf(
        "com.supercell.brawlstars" to "Brawl Stars",
        "com.mojang.minecraftpe" to "Minecraft",
        "com.axlebolt.standoff2" to "Standoff 2"
    )
    private var window: View? = null

    // Карточка в панели, по нажатию открывает каталог
    fun card(service: Service, p: Theme.Palette, current: String?): View {
        val card = text(service, "🧩  Каталог модов  ›", 14f, p.text).apply {
            background = box(service, p.cardBg, Theme.dim(p.accent, 0.4f))
            setPadding(dp(service, 12), dp(service, 14), dp(service, 12), dp(service, 14))
            layoutParams = rowParams(service)
            setOnClickListener {
                if (window == null) open(service, p, current) else close(service)
            }
        }
        card.addOnAttachStateChangeListener(object : View.OnAttachStateChangeListener {
            override fun onViewAttachedToWindow(v: View) {}
            override fun onViewDetachedFromWindow(v: View) = close(service)
        })
        return card
    }

    private fun open(ctx: Context, p: Theme.Palette, current: String?) {
        val list = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(ctx, 12), dp(ctx, 12), dp(ctx, 12), dp(ctx, 12))
        }
        val header = LinearLayout(ctx).apply { gravity = Gravity.CENTER_VERTICAL }
        header.addView(text(ctx, "Каталог модов", 16f, p.accent).apply {
            layoutParams = LinearLayout.LayoutParams(0, -2, 1f)
        })
        header.addView(text(ctx, "×", 22f, p.text).apply {
            setPadding(dp(ctx, 10), 0, dp(ctx, 4), 0)
            setOnClickListener { close(ctx) }
        })
        list.addView(header)

        // Текущая игра всегда сверху
        games.sortedByDescending { it.first == current }.forEach { (pkg, name) ->
            val row = LinearLayout(ctx).apply {
                gravity = Gravity.CENTER_VERTICAL
                background = box(ctx, p.cardBg, Theme.dim(p.accent, 0.4f))
                setPadding(dp(ctx, 10), dp(ctx, 10), dp(ctx, 10), dp(ctx, 10))
                layoutParams = rowParams(ctx)
            }
            row.addView(ImageView(ctx).apply {
                setImageDrawable(Games.icon(ctx, pkg))
                layoutParams = LinearLayout.LayoutParams(dp(ctx, 40), dp(ctx, 40))
            })
            val title = text(ctx, name, 14f, p.text).apply {
                setPadding(dp(ctx, 10), 0, 0, 0)
                layoutParams = LinearLayout.LayoutParams(0, -2, 1f)
            }
            row.addView(title)
            val color = if (pkg == current) 0xFF22C55E.toInt() else 0xFFEF4444.toInt()
            row.addView(text(ctx, "●", 16f, color))
            row.setOnClickListener {
                title.text = if (title.text.toString() == name) "$name\nПока пусто" else name
            }
            list.addView(row)
        }

        val scroll = ScrollView(ctx).apply {
            background = box(ctx, p.bg, p.accent)
            addView(list)
        }
        val screen = ctx.resources.displayMetrics
        val width = dp(ctx, 300)
        val beside = dp(ctx, 364)
        val params = WindowManager.LayoutParams(
            width,
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.START or Gravity.CENTER_VERTICAL
            // Рядом с панелью, а в вертикальном экране поверх неё
            x = if (beside + width <= screen.widthPixels) beside
                else (screen.widthPixels - width) / 2
        }
        manager(ctx).addView(scroll, params)
        window = scroll
    }

    fun close(ctx: Context) {
        window?.let { manager(ctx).removeView(it) }
        window = null
    }

    private fun manager(ctx: Context) =
        ctx.getSystemService(Context.WINDOW_SERVICE) as WindowManager

    private fun dp(ctx: Context, v: Int): Int =
        (v * ctx.resources.displayMetrics.density).toInt()

    private fun text(ctx: Context, value: String, size: Float, color: Int) =
        TextView(ctx).apply {
            text = value
            textSize = size
            setTextColor(color)
        }

    private fun box(ctx: Context, fill: Int, stroke: Int) = GradientDrawable().apply {
        cornerRadius = dp(ctx, 14).toFloat()
        setColor(fill)
        setStroke(dp(ctx, 1), stroke)
    }

    private fun rowParams(ctx: Context) =
        LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(ctx, 6); bottomMargin = dp(ctx, 2) }
}
