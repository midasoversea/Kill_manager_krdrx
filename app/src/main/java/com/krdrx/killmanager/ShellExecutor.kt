package com.krdrx.killmanager

import android.content.pm.PackageManager
import rikka.shizuku.Shizuku
import rikka.shizuku.ShizukuRemoteProcess
import java.io.BufferedReader
import java.io.InputStreamReader

object ShellExecutor {
    fun isShizukuReady(): Boolean {
        return try {
            Shizuku.pingBinder() && Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED
        } catch (e: Exception) {
            false
        }
    }

    fun requestShizukuPermission(requestCode: Int = 1001) {
        try {
            if (Shizuku.pingBinder() && Shizuku.checkSelfPermission() != PackageManager.PERMISSION_GRANTED) {
                Shizuku.requestPermission(requestCode)
            }
        } catch (_: Exception) {
        }
    }

    fun runCommand(cmd: String): Pair<Boolean, String> {
        if (!isShizukuReady()) return Pair(false, "Shizuku belum aktif atau izin ditolak")
        return try {
            val method = Shizuku::class.java.getDeclaredMethod(
                "newProcess",
                Array<String>::class.java,
                Array<String>::class.java,
                String::class.java
            )
            method.isAccessible = true
            val process = method.invoke(null, arrayOf("sh", "-c", cmd), null, null) as ShizukuRemoteProcess
            val outReader = BufferedReader(InputStreamReader(process.inputStream))
            val errReader = BufferedReader(InputStreamReader(process.errorStream))
            val stdout = outReader.readText().trim()
            val stderr = errReader.readText().trim()
            val exitCode = process.waitFor()
            val combinedMsg = listOf(stdout, stderr).filter { it.isNotEmpty() }.joinToString(" | ")
            Pair(exitCode == 0, combinedMsg)
        } catch (e: Exception) {
            Pair(false, e.message ?: "Error eksekusi shell")
        }
    }

    fun getRunningPackageMemoryMap(): Map<String, Int> {
        val (ok, output) = runCommand("ps -A -o RSS,NAME")
        if (!ok || output.isBlank()) return emptyMap()
        val result = mutableMapOf<String, Int>()
        output.lineSequence().drop(1).forEach { line ->
            val parts = line.trim().split(Regex("\\s+"), limit = 2)
            if (parts.size == 2) {
                val rssKb = parts[0].toIntOrNull() ?: 0
                val procName = parts[1].substringBefore(":")
                if (procName.contains(".")) {
                    val mb = rssKb / 1024
                    result[procName] = (result[procName] ?: 0) + mb
                }
            }
        }
        return result
    }

    fun forceStop(pkg: String): Pair<Boolean, String> = runCommand("am force-stop $pkg")

    fun suspendApp(pkg: String, suspend: Boolean): Pair<Boolean, String> {
        return if (suspend) {
            val res = runCommand("pm suspend --user 0 $pkg")
            if (res.first) res else runCommand("pm suspend $pkg")
        } else {
            // Mencoba perintah unsuspend standar Android 11+ serta cadangan tanpa --user 0
            val res1 = runCommand("pm unsuspend --user 0 $pkg")
            if (res1.first) return res1
            val res2 = runCommand("pm unsuspend $pkg")
            if (res2.first) return res2
            runCommand("pm suspend --unsuspend $pkg")
        }
    }

    fun lockBackground(pkg: String, lock: Boolean): Pair<Boolean, String> {
        val mode = if (lock) "ignore" else "allow"
        return runCommand("cmd appops set $pkg RUN_IN_BACKGROUND $mode")
    }
}
