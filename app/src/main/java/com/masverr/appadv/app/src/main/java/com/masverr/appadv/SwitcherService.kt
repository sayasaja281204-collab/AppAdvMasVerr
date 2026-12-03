package com.masverr.appadv

import android.app.*
import android.content.*
import android.os.*
import androidx.core.app.NotificationCompat
import androidx.lifecycle.LifecycleService

class SwitcherService : LifecycleService() {

    companion object {
        const val CHANNEL_ID = "appadv_switcher"
        const val NOTIF_ID = 1001

        const val ACTION_START   = "com.masverr.appadv.START"
        const val ACTION_STOP    = "com.masverr.appadv.STOP"
        const val ACTION_PAUSE   = "com.masverr.appadv.PAUSE"
        const val ACTION_RESUME  = "com.masverr.appadv.RESUME"
        const val ACTION_PLUS    = "com.masverr.appadv.PLUS"
        const val ACTION_MINUS   = "com.masverr.appadv.MINUS"

        const val EXTRA_PACKAGES = "packages"
        const val EXTRA_INTERVAL = "interval"

        var isRunning = false
        var isPaused  = false

        const val STEP_SECONDS = 10
        const val MIN_INTERVAL = 5
        const val MAX_INTERVAL = 3600
    }

    private val handler = Handler(Looper.getMainLooper())
    private var packages: List<String> = emptyList()
    private var currentIndex = 0
    private var intervalMs: Long = 30_000L
    private var remainingMs: Long = 0L
    private var lastTickTime: Long = 0L

    private val screenReceiver = object : BroadcastReceiver() {
        override fun onReceive(ctx: Context, intent: Intent) {
            when (intent.action) {
                Intent.ACTION_SCREEN_OFF -> if (!isPaused) pauseInternal()
                Intent.ACTION_SCREEN_ON  -> if (!isPaused) resumeInternal()
            }
        }
    }

    private val tickRunnable = object : Runnable {
        override fun run() {
            val now = System.currentTimeMillis()
            val elapsed = now - lastTickTime
            lastTickTime = now
            remainingMs -= elapsed
            if (remainingMs <= 0) {
                switchNext()
                remainingMs = intervalMs
            }
            updateNotification()
            handler.postDelayed(this, 1000)
        }
    }

    override fun onCreate() {
        super.onCreate()
        createChannel()
        IntentFilter().apply {
            addAction(Intent.ACTION_SCREEN_OFF)
            addAction(Intent.ACTION_SCREEN_ON)
            registerReceiver(screenReceiver, this)
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        super.onStartCommand(intent, flags, startId)
        when (intent?.action) {
            ACTION_START -> {
                packages = intent.getStringArrayListExtra(EXTRA_PACKAGES) ?: return START_NOT_STICKY
                intervalMs = (intent.getIntExtra(EXTRA_INTERVAL, 30) * 1000L)
                currentIndex = 0
                isRunning = true
                isPaused = false
                launchAll()
                startForeground(NOTIF_ID, buildNotification())
                startTick()
            }
            ACTION_STOP  -> stopSelf()
            ACTION_PAUSE -> {
                isPaused = true
                pauseInternal()
            }
            ACTION_RESUME -> {
                isPaused = false
                resumeInternal()
            }
            ACTION_PLUS  -> adjustInterval(STEP_SECONDS)
            ACTION_MINUS -> adjustInterval(-STEP_SECONDS)
        }
        return START_STICKY
    }

    private fun launchAll() {
        packages.forEach { pkg ->
            packageManager.getLaunchIntentForPackage(pkg)?.apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED)
                startActivity(this)
            }
        }
        Thread.sleep(400)
        bringToFront(packages[0])
        remainingMs = intervalMs
        lastTickTime = System.currentTimeMillis()
    }

    private fun startTick() {
        handler.removeCallbacks(tickRunnable)
        lastTickTime = System.currentTimeMillis()
        handler.postDelayed(tickRunnable, 1000)
    }

    private fun pauseInternal() {
        handler.removeCallbacks(tickRunnable)
        updateNotification()
    }

    private fun resumeInternal() {
        lastTickTime = System.currentTimeMillis()
        handler.postDelayed(tickRunnable, 1000)
        updateNotification()
    }

    private fun switchNext() {
        currentIndex = (currentIndex + 1) % packages.size
        bringToFront(packages[currentIndex])
    }

    private fun bringToFront(pkg: String) {
        packageManager.getLaunchIntentForPackage(pkg)?.apply {
            addFlags(
                Intent.FLAG_ACTIVITY_NEW_TASK or
                Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED or
                Intent.FLAG_ACTIVITY_BROUGHT_TO_FRONT
            )
            startActivity(this)
        }
    }

    private fun adjustInterval(deltaSec: Int) {
        val newSec = ((intervalMs / 1000) + deltaSec).coerceIn(MIN_INTERVAL.toLong(), MAX_INTERVAL.toLong())
        intervalMs = newSec * 1000L
        if (remainingMs > intervalMs) remainingMs = intervalMs
        updateNotification()
    }

    private fun updateNotification() {
        val nm = getSystemService(NOTIFICATION_SERVICE) as NotificationManager
        nm.notify(NOTIF_ID, buildNotification())
    }

    private fun buildNotification(): Notification {
        val current = if (packages.isEmpty()) "—" else appName(packages[currentIndex])
        val next = if (packages.size < 2) "—"
        else appName(packages[(currentIndex + 1) % packages.size])
        val remSec = remainingMs / 1000
        val statusIcon = if (isPaused) "⏸" else "▶"
        val title = "$statusIcon $current"
        val text = if (isPaused) "Dijeda  •  Berikut: $next"
        else "${remSec}d  →  $next  |  Interval: ${intervalMs / 1000}d"

        fun pendingBc(action: String): PendingIntent {
            val i = Intent(this, ActionReceiver::class.java).apply { this.action = action }
            return PendingIntent.getBroadcast(this, action.hashCode(), i,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        }

        val builder = NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notif)
            .setContentTitle(title)
            .setContentText(text)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .addAction(0, "−10d", pendingBc(ACTION_MINUS))
            .addAction(0, "+10d", pendingBc(ACTION_PLUS))

        if (isPaused) {
            builder.addAction(0, "▶ Lanjut", pendingBc(ACTION_RESUME))
        } else {
            builder.addAction(0, "⏸ Jeda", pendingBc(ACTION_PAUSE))
        }
        builder.addAction(0, "■ Stop", PendingIntent.getService(this, 99,
            Intent(this, SwitcherService::class.java).apply { action = ACTION_STOP },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE))

        return builder.build()
    }

    private fun appName(pkg: String): String {
        return try {
            packageManager.getApplicationLabel(
                packageManager.getApplicationInfo(pkg, 0)
            ).toString()
        } catch (e: Exception) { pkg }
    }

    private fun createChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val ch = NotificationChannel(CHANNEL_ID, "App Adv Mas Verr",
                NotificationManager.IMPORTANCE_LOW).apply {
                description = "Kontrol rotasi aplikasi"
                setShowBadge(false)
            }
            (getSystemService(NOTIFICATION_SERVICE) as NotificationManager).createNotificationChannel(ch)
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        handler.removeCallbacks(tickRunnable)
        isRunning = false
        isPaused = false
        try { unregisterReceiver(screenReceiver) } catch (_: Exception) {}
        stopForeground(STOP_FOREGROUND_REMOVE)
    }

    class ActionReceiver : BroadcastReceiver() {
        override fun onReceive(ctx: Context, intent: Intent) {
            ctx.startService(Intent(ctx, SwitcherService::class.java).apply {
                action = intent.action
            })
        }
    }
}
