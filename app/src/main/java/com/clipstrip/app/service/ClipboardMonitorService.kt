package com.clipstrip.app.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.drawable.Icon
import android.os.Build
import android.os.IBinder
import androidx.core.app.ServiceCompat
import com.clipstrip.app.ClipboardWatcher
import com.clipstrip.app.clipRepo
import com.clipstrip.app.overlay.OverlayPopup
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel

/**
 * Optional fallback host. Reliable clipboard capture here only works on Android 9 and below (or
 * while the app is focused on 10+). On 10+ the IME is the real capture path; this service mainly
 * hosts the on-demand overlay, opened from the notification action.
 */
class ClipboardMonitorService : Service() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private lateinit var watcher: ClipboardWatcher
    private lateinit var popup: OverlayPopup

    override fun onCreate() {
        super.onCreate()
        getSystemService(NotificationManager::class.java).createNotificationChannel(
            NotificationChannel(CHANNEL, "Clipboard strip", NotificationManager.IMPORTANCE_MIN),
        )
        // Must call startForeground within ~5s of startForegroundService(), or the system kills the app.
        val type = if (Build.VERSION.SDK_INT >= 34) ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE else 0
        ServiceCompat.startForeground(this, NOTIF_ID, buildNotification(), type)

        watcher = ClipboardWatcher(this, clipRepo, scope).also { it.start() }
        popup = OverlayPopup(this, clipRepo)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_TOGGLE) popup.toggle()
        return START_STICKY
    }

    override fun onDestroy() {
        watcher.stop()
        popup.dismiss()
        scope.cancel()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun buildNotification(): Notification {
        val pi = PendingIntent.getService(
            this, 0,
            Intent(this, ClipboardMonitorService::class.java).setAction(ACTION_TOGGLE),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val action = Notification.Action.Builder(
            Icon.createWithResource(this, android.R.drawable.ic_menu_edit), "Show clips", pi,
        ).build()
        return Notification.Builder(this, CHANNEL)
            .setSmallIcon(android.R.drawable.ic_menu_edit)
            .setContentTitle("ClipStrip is ready")
            .setContentText("Tap \"Show clips\" to pick from your last 10 copies")
            .setOngoing(true)
            .addAction(action)
            .build()
    }

    companion object {
        const val ACTION_TOGGLE = "com.clipstrip.app.TOGGLE_OVERLAY"
        private const val CHANNEL = "clipstrip"
        private const val NOTIF_ID = 1
    }
}
