package com.nex.overlay

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Intent
import android.content.pm.ServiceInfo
import android.content.res.Configuration
import android.graphics.PixelFormat
import android.graphics.drawable.Icon
import android.os.IBinder
import android.view.Gravity
import android.view.WindowManager

class OverlayService : Service() {

    private lateinit var wm: WindowManager
    private var frame: OverlayFrame? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            stopSelf()
            return START_NOT_STICKY
        }

        startForeground(
            NOTIF_ID,
            buildNotification(),
            ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
        )

        val url = intent?.getStringExtra(EXTRA_URL) ?: Prefs.url(this)

        val bar = intent?.getBooleanExtra(EXTRA_BAR, Prefs.bar(this)) ?: Prefs.bar(this)

        val round = intent?.getBooleanExtra(EXTRA_ROUND, Prefs.round(this)) ?: Prefs.round(this)

        val existing = frame
        if (existing == null) {
            createOverlay(bar, round)
        } else {
            existing.setShowBar(bar)
            existing.setRounded(round)
        }
        frame?.load(url)
        return START_NOT_STICKY
    }

    private fun createOverlay(bar: Boolean, round: Boolean) {
        wm = getSystemService(WINDOW_SERVICE) as WindowManager
        val bounds = wm.maximumWindowMetrics.bounds

        val lp = WindowManager.LayoutParams(
            0,
            0,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_HARDWARE_ACCELERATED,
            PixelFormat.TRANSLUCENT
        )
        lp.gravity = Gravity.TOP or Gravity.START

        val f = OverlayFrame(this, wm, lp, bounds.width(), bounds.height())
        f.initCompact()
        f.setShowBar(bar)
        f.setRounded(round)
        wm.addView(f, lp)
        frame = f
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        val f = frame ?: return
        val b = wm.maximumWindowMetrics.bounds
        f.onScreenChanged(b.width(), b.height())
    }

    override fun onDestroy() {
        frame?.let {
            wm.removeView(it)
            it.destroyWeb()
        }
        frame = null
        super.onDestroy()
    }

    private fun buildNotification(): Notification {
        val nm = getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(
            NotificationChannel(
                CHANNEL_ID,
                getString(R.string.notif_channel),
                NotificationManager.IMPORTANCE_LOW
            )
        )
        val stop = PendingIntent.getService(
            this, 0,
            Intent(this, OverlayService::class.java).setAction(ACTION_STOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val open = PendingIntent.getActivity(
            this, 1,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE
        )
        val action = Notification.Action.Builder(
            Icon.createWithResource(this, R.drawable.ic_stat),
            getString(R.string.stop_action),
            stop
        ).build()

        return Notification.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat)
            .setContentTitle(getString(R.string.app_name))
            .setContentText(getString(R.string.notif_text))
            .setContentIntent(open)
            .addAction(action)
            .setOngoing(true)
            .build()
    }

    companion object {
        const val EXTRA_URL = "url"
        const val EXTRA_BAR = "bar"
        const val EXTRA_ROUND = "round"
        const val ACTION_STOP = "com.nex.overlay.STOP"
        private const val CHANNEL_ID = "nex_overlay"
        private const val NOTIF_ID = 1001
    }
}
