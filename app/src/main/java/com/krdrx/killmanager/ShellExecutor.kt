package com.krdrx.killmanager

import android.content.pm.PackageManager
import rikka.shizuku.Shizuku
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
        if (Shizuku.pingBinder() && Shizuku.checkSelfPermission() != PackageManager.PERMISSION_GRANTED) {
            Shizuku.requestPermission(requestCode)
        }
    }

    fun runCommand(cmd: String): Pair<Boolean, String> {
        if (!isShizukuReady()) return Pair(false, "Shizuku belum aktif atau izin ditolak")
        return try {
            val process = Shizuku.newProcess(arrayOf("sh", "-c", cmd), null, null)
            val reader = BufferedReader(InputStreamReader(process.inputStream))
            val output = reader.readText()
            val exitCode = process.waitFor()
            Pair(exitCode == 0, output.trim())
        } catch (e: Exception) {
            Pair(false, e.message ?: "Error eksekusi shell")
        }
    }

    fun forceStop(pkg: String) = runCommand("am force-stop $pkg")
    fun suspendApp(pkg: String, suspend: Boolean) = runCommand("pm suspend ${if (suspend) "" else "--unsuspend "}$pkg")
    fun disableApp(pkg: String, disable: Boolean) = runCommand("pm ${if (disable) "disable-user --user 0" else "enable"} $pkg")
    fun lockBackground(pkg: String, lock: Boolean) = runCommand("cmd appops set $pkg RUN_IN_BACKGROUND ${if (lock) "ignore" else "allow"}")
}
