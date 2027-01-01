package com.anon.gamepanel

import android.app.usage.UsageStatsManager
import android.content.Context
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager

class GameDetector(private val context: Context) {

    private var lastPkg: String? = null
    private var sessionStart: Long = 0L

    private val ignorePrefixes = listOf(
        "android",
        "com.android.",
        "com.google.android.",
        "com.miui.",
        "com.samsung.",
        "com.sec.",
        "com.oneplus.",
        "com.oplus.",
        "com.coloros.",
        "com.bbk.",
        "com.vivo.",
        "com.huawei.",
        "com.hihonor.",
        "com.xiaomi.",
        "com.qualcomm.",
        "com.mediatek."
    )

    fun getForegroundPackage(): String? {
        val usm = context.getSystemService(Context.USAGE_STATS_SERVICE) as UsageStatsManager
        val now = System.currentTimeMillis()
        val stats = usm.queryUsageStats(UsageStatsManager.INTERVAL_DAILY, now - 10_000, now)
            ?: return null

        val candidates = stats
            .sortedByDescending { it.lastTimeUsed }
            .map { it.packageName }
            .filter { isGameCandidate(it) }

        val pkg = candidates.firstOrNull()
        if (pkg != null && pkg != lastPkg) {
            lastPkg = pkg
            sessionStart = now
        }
        return pkg
    }

    private fun isGameCandidate(pkg: String): Boolean {
        if (pkg == context.packageName) return false
        if (ignorePrefixes.any { pkg == it || pkg.startsWith(it) }) return false
        return try {
            val info = context.packageManager.getApplicationInfo(pkg, 0)
            val category = if (android.os.Build.VERSION.SDK_INT >= 26) info.category else -1
            if (category == ApplicationInfo.CATEGORY_GAME) return true
            val label = context.packageManager.getApplicationLabel(info).toString().lowercase()
            label.contains("game") || label.contains("игр")
        } catch (e: Exception) {
            false
        }
    }

    fun getSessionDuration(): Long {
        if (sessionStart == 0L) return 0L
        return System.currentTimeMillis() - sessionStart
    }

    fun getSessionText(): String {
        val ms = getSessionDuration()
        if (ms <= 0) return "0с"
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
