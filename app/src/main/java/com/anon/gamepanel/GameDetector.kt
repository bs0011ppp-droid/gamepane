package com.anon.gamepanel

import android.app.usage.UsageStatsManager
import android.content.Context
import android.content.pm.ApplicationInfo

class GameDetector(private val context: Context) {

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
        val stats = usm.queryUsageStats(UsageStatsManager.INTERVAL_DAILY, now - 60_000, now)
            ?: return null

        val sorted = stats
            .sortedByDescending { it.lastTimeUsed }
            .map { it.packageName }
            .filter { isCandidate(it) }

        val gamePkg = sorted.firstOrNull { hasGameCategory(it) }
        val pkg = gamePkg ?: return null

        if (pkg != Prefs.getSessionPkg(context)) {
            Prefs.setSessionPkg(context, pkg)
            Prefs.setSessionStart(context, now)
        }
        return pkg
    }

    private fun isCandidate(pkg: String): Boolean {
        if (pkg == context.packageName) return false
        if (ignorePrefixes.any { pkg == it || pkg.startsWith(it) }) return false
        return true
    }

    private fun hasGameCategory(pkg: String): Boolean {
        return try {
            val info = context.packageManager.getApplicationInfo(pkg, 0)
            if (android.os.Build.VERSION.SDK_INT >= 26) {
                info.category == ApplicationInfo.CATEGORY_GAME
            } else false
        } catch (e: Exception) {
            false
        }
    }

    fun getSessionDuration(): Long {
        val start = Prefs.getSessionStart(context)
        if (start == 0L) return 0L
        return System.currentTimeMillis() - start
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
