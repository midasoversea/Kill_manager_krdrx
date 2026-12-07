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
            val reader = BufferedReader(InputStreamReader(process.inputStream))
            val output = reader.readText()
            val exitCode = process.waitFor()
            Pair(exitCode == 0, output.trim())
        } catch (e: Exception) {
            Pair(false, e.message ?: "Error eksekusi shell")
        }
    }

    fun forceStop(pkg: String): Pair<Boolean, String> = runCommand("am force-stop $pkg")

    fun suspendApp(pkg: String, suspend: Boolean): Pair<Boolean, String> {
        val flag = if (suspend) "" else "--unsuspend "
        return runCommand("pm suspend $flag$pkg")
    }

    fun disableApp(pkg: String, disable: Boolean): Pair<Boolean, String> {
        val action = if (disable) "disable-user --user 0" else "enable"
        return runCommand("pm $action $pkg")
    }

    fun lockBackground(pkg: String, lock: Boolean): Pair<Boolean, String> {
        val mode = if (lock) "ignore" else "allow"
        return runCommand("cmd appops set $pkg RUN_IN_BACKGROUND $mode")
    }
}
