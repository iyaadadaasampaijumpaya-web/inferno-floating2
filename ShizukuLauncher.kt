package com.inferno.floating

import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import rikka.shizuku.Shizuku

object ShizukuLauncher {

    const val SHIZUKU_PKG = "moe.shizuku.privileged.api"
    private const val REQ_CODE = 7310

    fun isInstalled(ctx: Context): Boolean = try {
        ctx.packageManager.getPackageInfo(SHIZUKU_PKG, 0)
        true
    } catch (e: Exception) {
        false
    }

    fun isRunning(): Boolean = try {
        Shizuku.pingBinder()
    } catch (e: Throwable) {
        false
    }

    fun hasPermission(): Boolean = try {
        Shizuku.pingBinder() &&
            Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED
    } catch (e: Throwable) {
        false
    }

    fun requestPermission() {
        try {
            Shizuku.requestPermission(REQ_CODE)
        } catch (e: Throwable) {
        }
    }

    // Menjalankan perintah shell lewat Shizuku (uid shell).
    // Dipanggil dari background thread saja.
    private fun exec(command: String): String? = try {
        val m = Shizuku::class.java.getDeclaredMethod(
            "newProcess",
            Array<String>::class.java,
            Array<String>::class.java,
            String::class.java
        )
        m.isAccessible = true
        val process = m.invoke(
            null, arrayOf("sh", "-c", "$command 2>&1"), null, null
        ) as Process
        val out = process.inputStream.bufferedReader().use { it.readText() }
        process.waitFor()
        out
    } catch (e: Throwable) {
        null
    }

    fun launchFreeform(component: ComponentName): Boolean {
        if (!hasPermission()) return false
        val out = exec("am start --windowingMode 5 -n ${component.flattenToShortString()}")
            ?: return false
        return !out.contains("Error", ignoreCase = true) && !out.contains("Exception")
    }

    // Best-effort: cari aktivitas teratas milik paket lalu coba pindah ke freeform.
    fun moveTopOfPackageToFreeform(pkg: String): Boolean {
        if (!hasPermission()) return false
        val dump = exec("dumpsys activity top") ?: return false
        val activity = Regex("ACTIVITY\\s+(\\S+)/(\\S+)").findAll(dump)
            .filter { it.groupValues[1] == pkg }
            .lastOrNull()
            ?.groupValues?.get(2)
            ?: return false
        val out = exec("am start --windowingMode 5 -n $pkg/$activity") ?: return false
        return !out.contains("Error", ignoreCase = true)
    }
}
