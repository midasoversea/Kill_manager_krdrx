package com.krdrx.killmanager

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
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

class AutoKillService : Service() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val screenOffReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            if (intent?.action == Intent.ACTION_SCREEN_OFF) {
                executeAutoKill()
            }
        }
    }

    override fun onCreate() {
        super.onCreate()
        createNotificationChannel()
        startForeground(NOTIFICATION_ID, buildNotification("Siaga menghentikan app non-whitelist saat layar dikunci"))
        registerReceiver(screenOffReceiver, IntentFilter(Intent.ACTION_SCREEN_OFF))
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        return START_STICKY
    }

    override fun onDestroy() {
        try {
            unregisterReceiver(screenOffReceiver)
        } catch (_: Exception) {
        }
        serviceScope.cancel()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun executeAutoKill() {
        val prefs = getSharedPreferences("killmanager_prefs", Context.MODE_PRIVATE)
        val enabled = prefs.getBoolean("auto_kill_screen_lock", false)
        if (!enabled || !ShellExecutor.isShizukuReady()) return

        val defaultWhitelist = setOf(
            "com.krdrx.killmanager",
            "moe.shizuku.privileged.api",
            "com.google.android.gms"
        )
        val whitelist = prefs.getStringSet("whitelist_pkgs", defaultWhitelist) ?: defaultWhitelist

        serviceScope.launch {
            val runningMap = ShellExecutor.getRunningPackageMemoryMap()
            if (runningMap.isEmpty()) return@launch

            val pm = packageManager
            val installed = pm.getInstalledApplications(PackageManager.GET_META_DATA)
            var killedCount = 0

            for (info in installed) {
                val isSys = (info.flags and ApplicationInfo.FLAG_SYSTEM) != 0
                if (isSys) continue
                if (whitelist.contains(info.packageName)) continue
                if (!runningMap.containsKey(info.packageName)) continue

                val (ok, _) = ShellExecutor.forceStop(info.packageName)
                if (ok) killedCount++
            }

            if (killedCount > 0) {
                val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
                nm.notify(
                    NOTIFICATION_ID,
                    buildNotification("Terakhir dikunci: $killedCount aplikasi dihentikan")
                )
            }
        }
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "Auto Kill Service",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Menjalankan pematian proses otomatis saat layar terkunci"
                setShowBadge(false)
            }
            val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            nm.createNotificationChannel(channel)
        }
    }

    private fun buildNotification(statusText: String): Notification {
        val openIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
        }
        val pendingIntent = PendingIntent.getActivity(
            this,
            0,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val builder = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            Notification.Builder(this, CHANNEL_ID)
        } else {
            @Suppress("DEPRECATION")
            Notification.Builder(this)
        }

        return builder
            .setContentTitle("Auto Kill on Screen Lock Aktif")
            .setContentText(statusText)
            .setSmallIcon(android.R.drawable.ic_lock_power_off)
            .setContentIntent(pendingIntent)
            .setOngoing(true)
            .build()
    }

    companion object {
        private const val CHANNEL_ID = "krdrx_autokill_channel"
        private const val NOTIFICATION_ID = 2026
    }
}
