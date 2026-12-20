package com.momostack.app.feature.screenshotvault.service

import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.database.ContentObserver
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.provider.MediaStore
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import com.momostack.app.MomoStackApp
import com.momostack.app.R
import com.momostack.app.ui.MainActivity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Foreground watcher for opt-in auto screenshot capture, restored from the
 * original release/1.1.1 implementation and adapted to the shared scan engine
 * ([AutoScreenshotCapture.scan]: watermark, dedupe, OCR, copy-text notification).
 *
 * Android 15 caps dataSync foreground services at 6 hours per 24 hours and calls
 * [onTimeout]; we stop cleanly there instead of being killed, and the 15-minute
 * WorkManager backstop plus the next app open keep capture going.
 */
class ScreenshotWatcherService : Service() {

    private val serviceScope = CoroutineScope(Dispatchers.IO + SupervisorJob())
    private var observer: ContentObserver? = null
    private var pendingScan: Job? = null

    override fun onCreate() {
        super.onCreate()
        startAsForeground()
        registerObserver()
        // Catch anything taken while the service was down.
        serviceScope.launch { AutoScreenshotCapture.scan(applicationContext) }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP_SERVICE) {
            stopSelf()
            return START_NOT_STICKY
        }
        return START_STICKY
    }

    /** Android 15 dataSync FGS time budget exhausted: stop before the system kills us. */
    override fun onTimeout(startId: Int) {
        Log.w(TAG, "Foreground service timeout; stopping watcher, worker backstop continues")
        stopSelf(startId)
    }

    override fun onTimeout(startId: Int, fgsType: Int) {
        Log.w(TAG, "Foreground service timeout (type=$fgsType); stopping watcher")
        stopSelf(startId)
    }

    override fun onDestroy() {
        observer?.let { contentResolver.unregisterContentObserver(it) }
        observer = null
        pendingScan?.cancel()
        serviceScope.cancel()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun startAsForeground() {
        val openAppIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(MainActivity.EXTRA_ROUTE, "settings")
        }
        val pendingIntent = PendingIntent.getActivity(
            this, 0, openAppIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(this, MomoStackApp.SCREENSHOT_SERVICE_CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_momo)
            .setContentTitle("Screenshot Vault Active")
            .setContentText("Monitoring for new screenshots to extract text")
            .setOngoing(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setContentIntent(pendingIntent)
            .build()

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            ServiceCompat.startForeground(
                this, NOTIFICATION_SERVICE_ID, notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC
            )
        } else {
            startForeground(NOTIFICATION_SERVICE_ID, notification)
        }
    }

    private fun registerObserver() {
        val contentObserver = object : ContentObserver(Handler(Looper.getMainLooper())) {
            override fun onChange(selfChange: Boolean, uri: Uri?) {
                // MediaStore fires repeatedly while a screenshot is written;
                // debounce so we scan once, after the file settles.
                pendingScan?.cancel()
                pendingScan = serviceScope.launch {
                    delay(1_200)
                    AutoScreenshotCapture.scan(applicationContext)
                }
            }
        }
        try {
            contentResolver.registerContentObserver(
                MediaStore.Images.Media.EXTERNAL_CONTENT_URI, true, contentObserver
            )
            observer = contentObserver
        } catch (e: Exception) {
            Log.e(TAG, "Could not register MediaStore observer", e)
        }
    }

    companion object {
        private const val TAG = "ScreenshotWatcher"
        const val NOTIFICATION_SERVICE_ID = 4001
        const val ACTION_STOP_SERVICE = "com.momostack.app.ACTION_STOP_SCREENSHOT_SERVICE"

        fun start(context: Context) {
            val intent = Intent(context, ScreenshotWatcherService::class.java)
            try {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    context.startForegroundService(intent)
                } else {
                    context.startService(intent)
                }
            } catch (e: Exception) {
                // Background FGS start restrictions (Android 12+): the periodic
                // worker and next app open still capture; log and move on.
                Log.w(TAG, "Watcher start deferred: ${e.message}")
            }
        }

        fun stop(context: Context) {
            context.stopService(Intent(context, ScreenshotWatcherService::class.java))
        }
    }
}
