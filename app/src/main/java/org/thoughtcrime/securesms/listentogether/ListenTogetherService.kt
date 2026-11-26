package org.thoughtcrime.securesms.listentogether

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import network.loki.messenger.R
import org.thoughtcrime.securesms.notifications.NotificationId

class ListenTogetherService : Service() {

    private var wakeLock: PowerManager.WakeLock? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (!ListenTogetherManager.jamActive.value) {
            stopSelf()
            return START_NOT_STICKY
        }

        ensureChannel()
        acquireWakeLock()

        val launchIntent = ListenTogetherActivity.createIntent(
            this,
            ListenTogetherManager.activeRecipientAddress,
        )
        val pendingIntent = PendingIntent.getActivity(
            this,
            0,
            launchIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val notification = NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle("Listen Together")
            .setContentText("Listening together")
            .setOngoing(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .setContentIntent(pendingIntent)
            .build()

        val fgsType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK
        } else {
            0
        }
        ServiceCompat.startForeground(this, NotificationId.LISTEN_TOGETHER, notification, fgsType)
        isRunning = true
        _runningFlow.value = true
        return START_NOT_STICKY
    }

    override fun onDestroy() {
        isRunning = false
        _runningFlow.value = false
        releaseWakeLock()
        ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
        super.onDestroy()
    }

    private fun ensureChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            val existing = nm.getNotificationChannel(CHANNEL_ID)
            if (existing == null) {
                val channel = NotificationChannel(
                    CHANNEL_ID,
                    "Listen Together",
                    NotificationManager.IMPORTANCE_LOW,
                ).apply {
                    setShowBadge(false)
                }
                nm.createNotificationChannel(channel)
            }
        }
    }

    private fun acquireWakeLock() {
        val pm = getSystemService(Context.POWER_SERVICE) as? PowerManager ?: return
        val lock = wakeLock ?: pm.newWakeLock(
            PowerManager.PARTIAL_WAKE_LOCK,
            "Session:ListenTogetherWakeLock",
        ).apply {
            setReferenceCounted(false)
        }.also { wakeLock = it }

        if (!lock.isHeld) {
            lock.acquire(WAKELOCK_TIMEOUT_MS)
        }
    }

    private fun releaseWakeLock() {
        val lock = wakeLock ?: return
        if (lock.isHeld) {
            runCatching { lock.release() }
        }
        wakeLock = null
    }

    companion object {
        private const val CHANNEL_ID = "listen_together_jam"
        private const val WAKELOCK_TIMEOUT_MS = 30 * 60 * 1000L

        @Volatile
        var isRunning: Boolean = false
            private set

        private val _runningFlow = MutableStateFlow(false)
        val runningFlow: StateFlow<Boolean> = _runningFlow.asStateFlow()

        fun start(context: Context) {
            if (!ListenTogetherManager.jamActive.value) return
            val appCtx = context.applicationContext
            val intent = Intent(appCtx, ListenTogetherService::class.java)
            runCatching { ContextCompat.startForegroundService(appCtx, intent) }
        }

        fun stop(context: Context?) {
            val appCtx = context?.applicationContext ?: return
            val intent = Intent(appCtx, ListenTogetherService::class.java)
            runCatching { appCtx.stopService(intent) }
        }
    }
}
