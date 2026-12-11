package com.krdrx.killmanager

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import rikka.shizuku.Shizuku
import rikka.shizuku.ShizukuRemoteProcess
import java.io.BufferedReader
import java.io.InputStreamReader
import java.util.concurrent.TimeUnit

object ShellExecutor {
    private var cachedRoot: Boolean? = null

    fun hasRootAccess(): Boolean {
        cachedRoot?.let { return it }
        val ok = try {
            val proc = ProcessBuilder("su", "-c", "id").start()
            val finished = proc.waitFor(1500, TimeUnit.MILLISECONDS)
            if (!finished) {
                proc.destroyForcibly()
                false
            } else {
                val out = proc.inputStream.bufferedReader().readText()
                proc.exitValue() == 0 && out.contains("uid=0")
            }
        } catch (_: Throwable) {
            false
        }
        cachedRoot = ok
        return ok
    }

    fun isShizukuBinderAlive(): Boolean {
        return try {
            Shizuku.pingBinder()
        } catch (_: Throwable) {
            false
        }
    }

    fun isShizukuReady(): Boolean {
        return try {
            Shizuku.pingBinder() &&
                !Shizuku.isPreV11() &&
                Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED
        } catch (_: Throwable) {
            false
        }
    }

    fun isExecutorReady(): Boolean = hasRootAccess() || isShizukuReady()

    fun requestShizukuPermission(requestCode: Int = 1001) {
        try {
            if (Shizuku.pingBinder() && !Shizuku.isPreV11()) {
                if (Shizuku.checkSelfPermission() != PackageManager.PERMISSION_GRANTED) {
                    Shizuku.requestPermission(requestCode)
                }
            }
        } catch (_: Throwable) {
        }
    }

    fun openShizukuApp(context: Context): Boolean {
        val launchIntent = context.packageManager.getLaunchIntentForPackage("moe.shizuku.privileged.api")
            ?: return false
        launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(launchIntent)
        return true
    }

    fun runCommand(cmd: String): Pair<Boolean, String> {
        if (hasRootAccess()) {
            return runRootCommand(cmd)
        }
        if (!isShizukuReady()) {
            return Pair(false, "Shizuku belum aktif atau izin ditolak")
        }
        return try {
            val method = Shizuku::class.java.getDeclaredMethod(
                "newProcess",
                Array<String>::class.java,
                Array<String>::class.java,
                String::class.java
            )
            method.isAccessible = true
            val process = method.invoke(null, arrayOf("sh", "-c", cmd), null, null) as ShizukuRemoteProcess
            val out = BufferedReader(InputStreamReader(process.inputStream)).readText()
            val err = BufferedReader(InputStreamReader(process.errorStream)).readText()
            val exitCode = process.waitFor()
            val combined = if (out.isNotBlank()) out.trim() else err.trim()
            Pair(exitCode == 0, combined)
        } catch (e: Throwable) {
            Pair(false, e.cause?.message ?: e.message ?: "Error eksekusi shell")
        }
    }

    private fun runRootCommand(cmd: String): Pair<Boolean, String> {
        return try {
            val process = ProcessBuilder("su", "-c", cmd).start()
            val out = BufferedReader(InputStreamReader(process.inputStream)).readText()
            val err = BufferedReader(InputStreamReader(process.errorStream)).readText()
            val exitCode = process.waitFor()
            val combined = if (out.isNotBlank()) out.trim() else err.trim()
            Pair(exitCode == 0, combined)
        } catch (e: Throwable) {
            Pair(false, e.message ?: "Root shell error")
        }
    }

    fun forceStop(pkg: String): Pair<Boolean, String> = runCommand("am force-stop \"$pkg\"")

    fun forceStopBatch(packages: Collection<String>): Pair<Boolean, String> {
        val sanitized = packages
            .map { it.trim() }
            .filter { it.matches(Regex("^[a-zA-Z0-9._]+$")) }
            .distinct()
        if (sanitized.isEmpty()) return Pair(true, "Tidak ada target")
        val pkgArgs = sanitized.joinToString(" ") { "\"$it\"" }
        val batchCmd = "for pkg in $pkgArgs; do am force-stop \"\$pkg\"; done"
        return runCommand(batchCmd)
    }

    fun suspendApp(pkg: String, suspend: Boolean): Pair<Boolean, String> {
        return if (suspend) {
            runCommand("pm suspend --user 0 \"$pkg\" || pm suspend \"$pkg\"")
        } else {
            runCommand("pm unsuspend --user 0 \"$pkg\" || pm unsuspend \"$pkg\"")
        }
    }

    fun lockBackground(pkg: String, lock: Boolean): Pair<Boolean, String> {
        val mode = if (lock) "ignore" else "allow"
        return runCommand("cmd appops set --user 0 \"$pkg\" RUN_IN_BACKGROUND $mode && cmd appops set --user 0 \"$pkg\" RUN_ANY_IN_BACKGROUND $mode")
    }

    fun getRunningPackageMemoryMap(): Map<String, Int> {
        val (ok, out) = runCommand("ps -A -o RSS,ARGS")
        if (!ok || out.isBlank()) return emptyMap()
        val result = mutableMapOf<String, Int>()
        out.lineSequence().drop(1).forEach { line ->
            val trimmed = line.trim()
            if (trimmed.isEmpty()) return@forEach
            val spaceIdx = trimmed.indexOfFirst { it.isWhitespace() }
            if (spaceIdx <= 0) return@forEach
            val rssKb = trimmed.substring(0, spaceIdx).trim().toIntOrNull() ?: return@forEach
            val cmdPart = trimmed.substring(spaceIdx).trim()
            val pkg = cmdPart.substringBefore(':').substringBefore(' ')
            if (pkg.contains('.') && !pkg.startsWith("/")) {
                val mb = (rssKb / 1024).coerceAtLeast(1)
                result[pkg] = (result[pkg] ?: 0) + mb
            }
        }
        return result
    }

}
