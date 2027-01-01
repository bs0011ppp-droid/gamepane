package com.anon.gamepanel

import android.app.usage.UsageStatsManager
import android.content.Context

class GameDetector(private val context: Context) {

    private var lastPkg: String? = null
    private var sessionStart: Long = 0L

    fun getForegroundPackage(): String? {
        val usm = context.getSystemService(Context.USAGE_STATS_SERVICE) as UsageStatsManager
        val now = System.currentTimeMillis()
        val stats = usm.queryUsageStats(UsageStatsManager.INTERVAL_DAILY, now - 10_000, now)
            ?: return null
        val pkg = stats.maxByOrNull { it.lastTimeUsed }?.packageName
        if (pkg != null && pkg != lastPkg) {
            lastPkg = pkg
            sessionStart = now
        }
        return pkg
    }

    fun getSessionDuration(): Long {
        if (sessionStart == 0L) return 0L
        return System.currentTimeMillis() - sessionStart
    }

    fun getSessionText(): String {
        val ms = getSessionDuration()
        if (ms <= 0) return "0м"
        val totalSec = ms / 1000
        val h = totalSec / 3600
        val m = (totalSec % 3600) / 60
        val s = totalSec % 60
        return when {
            h > 0 -> "${h}ч ${m}м"
            m > 0 -> "${m}м ${s}с"
            else -> "${s}с"
        }
    }
}
