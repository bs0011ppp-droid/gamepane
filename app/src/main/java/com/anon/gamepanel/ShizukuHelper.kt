package com.anon.gamepanel

import android.content.Context
import android.content.pm.PackageManager

object ShizukuHelper {

    fun isInstalled(ctx: Context): Boolean {
        return try {
            ctx.packageManager.getPackageInfo("moe.shizuku.privileged.api", 0)
            true
        } catch (e: Exception) {
            false
        }
    }

    fun isRunning(): Boolean {
        return try {
            rikka.shizuku.Shizuku.pingBinder()
        } catch (e: Throwable) {
            false
        }
    }

    fun hasPermission(): Boolean {
        return try {
            rikka.shizuku.Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED
        } catch (e: Throwable) {
            false
        }
    }

    fun requestPermission(requestCode: Int) {
        try {
            rikka.shizuku.Shizuku.requestPermission(requestCode)
        } catch (e: Throwable) {
        }
    }

    fun exec(cmd: String): String {
        return try {
            val process = rikka.shizuku.Shizuku.newProcess(arrayOf("sh", "-c", cmd), null, null)
            val out = process.inputStream.bufferedReader().readText()
            process.waitFor()
            out.trim()
        } catch (e: Throwable) {
            "err: ${e.message}"
        }
    }

    fun fixHz(hz: Int): String {
        return exec("settings put system min_refresh_rate $hz; settings put system peak_refresh_rate $hz")
    }

    fun readFps(pkg: String): String {
        return exec("dumpsys gfxinfo $pkg | grep -i -E 'Total frames|Janky frames|50th percentile|90th percentile|95th percentile|99th percentile' | head -n 6")
    }

    fun readFpsValue(pkg: String): Int {
        return try {
            val out = exec("dumpsys gfxinfo $pkg | grep -i -E '90th percentile|95th percentile|99th percentile' | head -n 3")
            val regex = Regex("(\\d+)\\s*ms")
            val ms = regex.find(out)?.groupValues?.get(1)?.toIntOrNull() ?: return -1
            if (ms > 0) (1000.0 / ms).toInt() else -1
        } catch (e: Throwable) {
            -1
        }
    }

    fun killBackground(): String {
        return exec("am kill-all")
    }
}
