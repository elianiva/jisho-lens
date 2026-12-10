package com.elianiva.jisholens.screen

import android.app.Activity
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ServiceInfo
import android.graphics.Bitmap
import android.graphics.PixelFormat
import android.hardware.display.DisplayManager
import android.hardware.display.VirtualDisplay
import android.media.Image
import android.media.ImageReader
import android.media.projection.MediaProjection
import android.media.projection.MediaProjectionConfig
import android.media.projection.MediaProjectionManager
import android.os.Build
import android.os.Handler
import android.os.HandlerThread
import android.os.IBinder
import android.service.quicksettings.TileService
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import androidx.core.content.IntentCompat
import com.elianiva.jisholens.JishoLensApp
import com.elianiva.jisholens.R
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withTimeoutOrNull

/**
 * Holds one screen-sharing session for the lens.
 *
 * Android asks for consent once per session, so the service keeps the session open
 * until the screen locks or the reader stops it, and the lens opens without a dialog
 * in between. The virtual display mirrors the screen into an [ImageReader] only while
 * a lens is opening: [startMirroring] attaches the surface, [takeFrame] returns the
 * newest frame, and the surface is detached again, so nothing is composed between
 * lenses. No frame is written to disk.
 */
class ScreenCaptureService : Service() {
    private var projection: MediaProjection? = null
    private var display: VirtualDisplay? = null
    private var reader: ImageReader? = null
    private val thread = HandlerThread("jisho-lens-capture").apply { start() }
    private val handler = Handler(thread.looper)
    private val lock = Any()
    private var latest: Image? = null
    private var frames = 0
    private var receiverRegistered = false

    private val screenOff = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            // "Until the screen locks" holds on every Android version, not only on 15 QPR1
            // and later, where the system ends the session itself.
            if (intent?.action == Intent.ACTION_SCREEN_OFF) stopSession()
        }
    }

    private val projectionCallback = object : MediaProjection.Callback() {
        override fun onStop() {
            stopSession()
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> stopSession()
            ACTION_START -> {
                val code = intent.getIntExtra(EXTRA_RESULT_CODE, Activity.RESULT_CANCELED)
                val data = IntentCompat.getParcelableExtra(intent, EXTRA_RESULT_DATA, Intent::class.java)
                if (code != Activity.RESULT_OK || data == null) {
                    stopSession()
                } else {
                    start(code, data)
                }
            }
            else -> if (projection == null) stopSelf()
        }
        return START_NOT_STICKY
    }

    private fun start(code: Int, data: Intent) {
        createChannel()
        // Android 14 requires the foreground service before getMediaProjection.
        ServiceCompat.startForeground(
            this,
            NOTIFICATION_ID,
            notification(),
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION else 0,
        )
        val manager = getSystemService(MediaProjectionManager::class.java)
        val granted = runCatching { manager.getMediaProjection(code, data) }.getOrNull()
        if (granted == null) {
            stopSession()
            return
        }
        projection = granted
        granted.registerCallback(projectionCallback, handler)
        val bounds = displayBounds()
        val imageReader = newReader(bounds.width(), bounds.height())
        reader = imageReader
        display = runCatching {
            granted.createVirtualDisplay(
                "jisho-lens",
                bounds.width(),
                bounds.height(),
                resources.displayMetrics.densityDpi,
                DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR,
                null,
                null,
                handler,
            )
        }.getOrNull()
        if (display == null) {
            stopSession()
            return
        }
        if (!receiverRegistered) {
            ContextCompat.registerReceiver(this, screenOff, IntentFilter(Intent.ACTION_SCREEN_OFF), ContextCompat.RECEIVER_NOT_EXPORTED)
            receiverRegistered = true
        }
        instance = this
        _active.value = true
        requestTileUpdate(this)
        (application as JishoLensApp).container.warmUpLens()
    }

    private fun newReader(width: Int, height: Int): ImageReader =
        ImageReader.newInstance(width, height, PixelFormat.RGBA_8888, 3).apply {
            setOnImageAvailableListener({ source ->
                val image = runCatching { source.acquireLatestImage() }.getOrNull() ?: return@setOnImageAvailableListener
                synchronized(lock) {
                    latest?.close()
                    latest = image
                    frames++
                }
            }, handler)
        }

    /**
     * Starts composing the screen into the reader. Call it as the lens opens, before the
     * shade has left, so a frame of the settled page is waiting by the time it is needed.
     */
    fun startMirroring() {
        val virtual = display ?: return
        val bounds = displayBounds()
        val current = reader
        if (current == null || current.width != bounds.width() || current.height != bounds.height()) {
            // The display rotated or changed size since the session began.
            virtual.surface = null
            synchronized(lock) {
                latest?.close()
                latest = null
            }
            current?.close()
            reader = newReader(bounds.width(), bounds.height())
            virtual.resize(bounds.width(), bounds.height(), resources.displayMetrics.densityDpi)
        }
        synchronized(lock) {
            latest?.close()
            latest = null
            frames = 0
        }
        virtual.surface = reader?.surface
    }

    /**
     * The newest frame of the screen, or null when none arrives. The display composes a
     * frame only when something on it changes, so the newest frame is always what is on
     * screen now. [settleMillis] lets the shade and any closing animation finish first.
     */
    suspend fun takeFrame(settleMillis: Long): Bitmap? {
        delay(settleMillis)
        val image = withTimeoutOrNull(FRAME_TIMEOUT_MILLIS) {
            var taken: Image? = null
            while (taken == null) {
                taken = synchronized(lock) { latest.also { latest = null } }
                if (taken == null) delay(FRAME_POLL_MILLIS)
            }
            taken
        }
        display?.surface = null
        return image?.use { it.toBitmap() }
    }

    private fun Image.toBitmap(): Bitmap {
        val plane = planes[0]
        val pixelStride = plane.pixelStride
        val rowPadding = plane.rowStride - pixelStride * width
        val padded = Bitmap.createBitmap(width + rowPadding / pixelStride, height, Bitmap.Config.ARGB_8888)
        padded.copyPixelsFromBuffer(plane.buffer)
        if (padded.width == width) return padded
        val cropped = Bitmap.createBitmap(padded, 0, 0, width, height)
        padded.recycle()
        return cropped
    }

    fun stopSession() {
        display?.release()
        display = null
        synchronized(lock) {
            latest?.close()
            latest = null
        }
        reader?.close()
        reader = null
        projection?.let { granted ->
            runCatching { granted.unregisterCallback(projectionCallback) }
            runCatching { granted.stop() }
        }
        projection = null
        if (receiverRegistered) {
            runCatching { unregisterReceiver(screenOff) }
            receiverRegistered = false
        }
        if (instance === this) instance = null
        _active.value = false
        requestTileUpdate(this)
        ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    override fun onDestroy() {
        if (projection != null) stopSession()
        thread.quitSafely()
        super.onDestroy()
    }

    private fun createChannel() {
        val manager = getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(
            NotificationChannel(CHANNEL_ID, getString(R.string.capture_channel_name), NotificationManager.IMPORTANCE_LOW).apply {
                description = getString(R.string.capture_channel_description)
                setShowBadge(false)
            },
        )
    }

    private fun notification(): Notification {
        val scan = PendingIntent.getActivity(
            this,
            1,
            LensActivity.intent(this, fromShade = true),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val stop = PendingIntent.getService(
            this,
            2,
            Intent(this, ScreenCaptureService::class.java).setAction(ACTION_STOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_screen_lens)
            .setContentTitle(getString(R.string.capture_notification_title))
            .setContentText(getString(R.string.capture_notification_text))
            .setContentIntent(scan)
            .setOngoing(true)
            .setSilent(true)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .addAction(0, getString(R.string.capture_notification_scan), scan)
            .addAction(0, getString(R.string.capture_notification_stop), stop)
            .build()
    }

    companion object {
        private const val CHANNEL_ID = "screen_lens"
        private const val NOTIFICATION_ID = 7
        private const val ACTION_START = "com.elianiva.jisholens.capture.START"
        private const val ACTION_STOP = "com.elianiva.jisholens.capture.STOP"
        private const val EXTRA_RESULT_CODE = "resultCode"
        private const val EXTRA_RESULT_DATA = "resultData"
        private const val FRAME_TIMEOUT_MILLIS = 1_200L
        private const val FRAME_POLL_MILLIS = 16L

        @Volatile
        var instance: ScreenCaptureService? = null
            private set

        private val _active = MutableStateFlow(false)

        /** True while a screen-sharing session is open. */
        val active: StateFlow<Boolean> = _active.asStateFlow()

        /** The consent request. On Android 14 and later it skips the single-app choice. */
        fun consentIntent(context: Context): Intent {
            val manager = context.getSystemService(MediaProjectionManager::class.java)
            return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                manager.createScreenCaptureIntent(MediaProjectionConfig.createConfigForDefaultDisplay())
            } else {
                manager.createScreenCaptureIntent()
            }
        }

        fun start(context: Context, resultCode: Int, data: Intent) {
            ContextCompat.startForegroundService(
                context,
                Intent(context, ScreenCaptureService::class.java)
                    .setAction(ACTION_START)
                    .putExtra(EXTRA_RESULT_CODE, resultCode)
                    .putExtra(EXTRA_RESULT_DATA, data),
            )
        }

        fun stop(context: Context) {
            instance?.stopSession()
        }

        fun requestTileUpdate(context: Context) {
            runCatching {
                TileService.requestListeningState(context, ComponentName(context, LensTileService::class.java))
            }
        }
    }
}
