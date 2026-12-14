package com.krdrx.killmanager

import android.app.ActivityManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import androidx.core.app.NotificationCompat
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class AutoKillService : Service() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var pendingKillJob: Job? = null

    private val screenOffReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            if (intent?.action == Intent.ACTION_SCREEN_OFF) {
                triggerDelayedScreenLockKill()
            }
        }
    }

    override fun onCreate() {
        super.onCreate()
        createNotificationChannel()
        startForeground(NOTIFICATION_ID, buildNotification("Memantau kunci layar secara aktif"))
        registerReceiver(screenOffReceiver, IntentFilter(Intent.ACTION_SCREEN_OFF))
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        return START_STICKY
    }

    private fun triggerDelayedScreenLockKill() {
        val prefs = getSharedPreferences("killmanager_prefs", Context.MODE_PRIVATE)
        if (!prefs.getBoolean("auto_kill_screen_lock", false)) return

        pendingKillJob?.cancel()
        pendingKillJob = serviceScope.launch {
            val pm = getSystemService(Context.POWER_SERVICE) as PowerManager
            val wakeLock = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "KRDRX:AutoKillWakeLock")
            wakeLock.acquire(10_000L)
            try {
                // Jeda 2.5 detik agar transisi layar mati selesai dan MIUI tidak me-restart app foreground
                delay(2500L)

                if (pm.isInteractive) return@launch
                if (!ShellExecutor.isExecutorReady()) {
                    saveExecutionStats(prefs, killedCount = 0, freedMb = 0L, statusNote = "Gagal: Shizuku/Root belum aktif")
                    return@launch
                }

                val am = getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
                val memBefore = ActivityManager.MemoryInfo()
                am.getMemoryInfo(memBefore)

                val defaultWhitelist = setOf(
                    "com.krdrx.killmanager",
                    "moe.shizuku.privileged.api",
                    "com.termux"
                )
                val whitelist = WhitelistStorage.load(this@AutoKillService)

                val targets = findRunningUserPackages(whitelist)
                if (targets.isNotEmpty()) {
                    ShellExecutor.forceStopBatch(targets)
                    delay(400L)
                }

                val memAfter = ActivityManager.MemoryInfo()
                am.getMemoryInfo(memAfter)
                val freedBytes = (memAfter.availMem - memBefore.availMem).coerceAtLeast(0L)
                val freedMb = freedBytes / (1024L * 1024L)

                saveExecutionStats(
                    prefs = prefs,
                    killedCount = targets.size,
                    freedMb = freedMb,
                    statusNote = "Berhasil (${targets.size} app)"
                )
            } finally {
                if (wakeLock.isHeld) {
                    try {
                        wakeLock.release()
                    } catch (_: Throwable) {
                    }
                }
            }
        }
    }

    private fun findRunningUserPackages(whitelist: Set<String>): List<String> {
        val (ok, psOut) = ShellExecutor.runCommand("ps -A -o ARGS")
        if (!ok || psOut.isBlank()) return emptyList()

        val pm = packageManager
        val installedUserPkgs = pm.getInstalledApplications(PackageManager.GET_META_DATA)
            .filter { info ->
                val isSys = (info.flags and ApplicationInfo.FLAG_SYSTEM) != 0
                !isSys && !WhitelistStorage.isProtected(info.packageName, whitelist)
            }
            .map { it.packageName }
            .toSet()

        val activeTargets = mutableSetOf<String>()
        psOut.lineSequence().forEach { line ->
            val token = line.trim().substringBefore(':').substringBefore(' ')
            if (installedUserPkgs.contains(token)) {
                activeTargets.add(token)
            }
        }
        return activeTargets.toList()
    }

    private fun saveExecutionStats(
        prefs: android.content.SharedPreferences,
        killedCount: Int,
        freedMb: Long,
        statusNote: String
    ) {
        val timeStr = SimpleDateFormat("dd-MM-yyyy | HH:mm:ss", Locale("id", "ID")).format(Date())
        val prevTotalMb = prefs.getLong("total_freed_ram_mb", 0L)
        prefs.edit()
            .putString("last_autokill_time", timeStr)
            .putInt("last_autokill_count", killedCount)
            .putLong("last_autokill_freed_mb", freedMb)
            .putLong("total_freed_ram_mb", prevTotalMb + freedMb)
            .putString("last_autokill_status", statusNote)
            .apply()
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "KRDRX Auto Kill Service",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Menjaga pemantauan otomatis saat layar HP dikunci"
            }
            val nm = getSystemService(NotificationManager::class.java)
            nm.createNotificationChannel(channel)
        }
    }

    private fun buildNotification(text: String): Notification {
        val openProcessesIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
            putExtra("open_tab", "processes")
        }
        val contentPendingIntent = PendingIntent.getActivity(
            this,
            702,
            openProcessesIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle("Auto Kill on Screen Lock Aktif")
            .setContentText(text)
            .setSmallIcon(android.R.drawable.ic_lock_idle_lock)
            .setContentIntent(contentPendingIntent)
            .setOngoing(true)
            .build()
    }

    override fun onDestroy() {
        super.onDestroy()
        try {
            unregisterReceiver(screenOffReceiver)
        } catch (_: Throwable) {
        }
        serviceScope.cancel()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    companion object {
        private const val CHANNEL_ID = "krdrx_autokill_channel"
        private const val NOTIFICATION_ID = 701
    }
}
