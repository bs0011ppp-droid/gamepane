package com.anon.gamepanel

import android.app.usage.UsageStatsManager
import android.content.Context

class GameDetector(private val context: Context) {

    fun getForegroundPackage(): String? {
        val usm = context.getSystemService(Context.USAGE_STATS_SERVICE) as UsageStatsManager
        val now = System.currentTimeMillis()
        val stats = usm.queryUsageStats(UsageStatsManager.INTERVAL_DAILY, now - 10_000, now)
            ?: return null
        return stats.maxByOrNull { it.lastTimeUsed }?.packageName
    }
}
