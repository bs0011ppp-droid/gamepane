package com.anon.gamepanel

import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.Context
import android.content.pm.ApplicationInfo
import android.graphics.drawable.Drawable
import android.os.PowerManager

data class Session(val pkg: String, val durationMs: Long)

object Games {
    // Игры, которые Android может не пометить как игры. Добавляй свои сюда.
    private val manual = setOf(
        "com.supercell.brawlstars",
        "com.mojang.minecraftpe",
        "com.axlebolt.standoff2",
        "com.plarium.raidlegends"
    )

    var current: String? = null
        private set
    private var startedAt = 0L
    private var lastQuery = 0L

    fun isGame(ctx: Context, pkg: String): Boolean {
        if (pkg in manual) return true
        return try {
            val info = ctx.packageManager.getApplicationInfo(pkg, 0)
            @Suppress("DEPRECATION")
            val flag = info.flags and ApplicationInfo.FLAG_IS_GAME != 0
            info.category == ApplicationInfo.CATEGORY_GAME || flag
        } catch (e: Exception) {
            false
        }
    }

    // Вызывается сервисом каждые 2 секунды
    fun update(ctx: Context) {
        val now = System.currentTimeMillis()
        val power = ctx.getSystemService(Context.POWER_SERVICE) as PowerManager
        if (!power.isInteractive) {
            finish(ctx, now)
            lastQuery = now
            return
        }
        val from = if (lastQuery == 0L) now - 3_600_000L else lastQuery - 1000L
        lastQuery = now

        val usage = ctx.getSystemService(Context.USAGE_STATS_SERVICE) as UsageStatsManager
        val events = usage.queryEvents(from, now)
        val event = UsageEvents.Event()
        var pkg: String? = null
        var time = now
        while (events.hasNextEvent()) {
            events.getNextEvent(event)
            @Suppress("DEPRECATION")
            val resumed = event.eventType == UsageEvents.Event.MOVE_TO_FOREGROUND
            if (resumed && event.packageName != ctx.packageName &&
                event.packageName != "com.android.systemui") {
                pkg = event.packageName
                time = event.timeStamp
            }
        }

        val front = pkg ?: return
        if (front == current) return
        finish(ctx, time)
        if (isGame(ctx, front)) {
            current = front
            startedAt = time
        }
    }

    fun finish(ctx: Context, end: Long = System.currentTimeMillis()) {
        val pkg = current ?: return
        val list = listOf(Session(pkg, end - startedAt)) + history(ctx).filter { it.pkg != pkg }
        ctx.getSharedPreferences("games", 0).edit()
            .putString("history", list.take(5).joinToString("\n") { "${it.pkg}|${it.durationMs}" })
            .apply()
        current = null
    }

    fun history(ctx: Context): List<Session> =
        (ctx.getSharedPreferences("games", 0).getString("history", "") ?: "")
            .lines()
            .mapNotNull { line ->
                val parts = line.split("|")
                val ms = parts.getOrNull(1)?.toLongOrNull()
                if (ms == null) null else Session(parts[0], ms)
            }

    fun sessionMs(): Long =
        if (current == null) 0L else System.currentTimeMillis() - startedAt

    fun format(ms: Long): String {
        val s = ms / 1000
        return if (s >= 3600) "${s / 3600}ч ${s % 3600 / 60}м" else "${s / 60}м ${s % 60}с"
    }

    fun label(ctx: Context, pkg: String): String = try {
        val pm = ctx.packageManager
        pm.getApplicationLabel(pm.getApplicationInfo(pkg, 0)).toString()
    } catch (e: Exception) {
        pkg.substringAfterLast('.')
    }

    fun icon(ctx: Context, pkg: String): Drawable = try {
        ctx.packageManager.getApplicationIcon(pkg)
    } catch (e: Exception) {
        ctx.getDrawable(android.R.drawable.sym_def_app_icon)!!
    }

    fun tips(pkg: String?): String {
        val common = "• Закрой лишние приложения\n• Не играй на зарядке\n• Включи «Не беспокоить»"
        return when (pkg) {
            "com.supercell.brawlstars", "com.axlebolt.standoff2" ->
                "$common\n• Играй со стабильным Wi-Fi\n• Включи высокую частоту экрана"
            "com.mojang.minecraftpe" ->
                "$common\n• Уменьши дальность прорисовки\n• Отключи красивую графику при лагах"
            else -> common
        }
    }
}
