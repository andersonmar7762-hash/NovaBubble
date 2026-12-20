package com.novabubble

import android.app.Activity
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.Bitmap
import android.graphics.PixelFormat
import android.hardware.display.DisplayManager
import android.hardware.display.VirtualDisplay
import android.media.Image
import android.media.ImageReader
import android.media.projection.MediaProjection
import android.media.projection.MediaProjectionManager
import android.os.Build
import android.os.Handler
import android.os.HandlerThread
import android.os.SystemClock
import android.os.IBinder
import android.util.DisplayMetrics
import android.view.WindowManager

/**
 * Captura a tela somente após o consentimento do Android.
 * Os frames permanecem em memória e não são gravados nem enviados pela rede.
 */
class ScreenCaptureService : Service() {
    private var projection: MediaProjection? = null
    private var virtualDisplay: VirtualDisplay? = null
    private var imageReader: ImageReader? = null
    private var workerThread: HandlerThread? = null
    private var worker: Handler? = null
    private val visualAnalyzer = FischVisualAnalyzer()
    private var lastAnalysisAt = 0L

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            stopCapture()
            stopForeground(STOP_FOREGROUND_REMOVE)
            stopSelf()
            return START_NOT_STICKY
        }
        if (intent?.action != ACTION_START) return START_NOT_STICKY

        val resultCode = intent.getIntExtra(EXTRA_RESULT_CODE, 0)
        @Suppress("DEPRECATION")
        val resultData = intent.getParcelableExtra<Intent>(EXTRA_RESULT_DATA)
        if (resultCode != Activity.RESULT_OK || resultData == null) {
            stopSelf()
            return START_NOT_STICKY
        }

        try {
            startAsForeground()
            val manager = getSystemService(MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
            projection = manager.getMediaProjection(resultCode, resultData)
            beginCapture()
        } catch (_: Exception) {
            stopCapture()
            stopForeground(STOP_FOREGROUND_REMOVE)
            stopSelf()
        }
        return START_NOT_STICKY
    }

    private fun startAsForeground() {
        if (Build.VERSION.SDK_INT >= 26) {
            val channel = NotificationChannel(CHANNEL_ID, "Captura visual", NotificationManager.IMPORTANCE_LOW)
            getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
        }
        val notification = if (Build.VERSION.SDK_INT >= 26) {
            Notification.Builder(this, CHANNEL_ID)
                .setContentTitle("Nova Bubble - captura ativa")
                .setContentText("A tela está sendo processada localmente.")
                .setSmallIcon(android.R.drawable.ic_menu_view)
                .setOngoing(true).build()
        } else {
            @Suppress("DEPRECATION")
            Notification.Builder(this)
                .setContentTitle("Nova Bubble - captura ativa")
                .setContentText("A tela está sendo processada localmente.")
                .setSmallIcon(android.R.drawable.ic_menu_view)
                .setOngoing(true).build()
        }
        if (Build.VERSION.SDK_INT >= 29) {
            startForeground(NOTIFICATION_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION)
        } else startForeground(NOTIFICATION_ID, notification)
    }

    private fun beginCapture() {
        val metrics = DisplayMetrics()
        @Suppress("DEPRECATION")
        (getSystemService(WINDOW_SERVICE) as WindowManager).defaultDisplay.getRealMetrics(metrics)
        val width = metrics.widthPixels.coerceAtLeast(1)
        val height = metrics.heightPixels.coerceAtLeast(1)
        val density = metrics.densityDpi

        workerThread = HandlerThread("NovaBubbleScreenFrames").also { it.start() }
        worker = Handler(workerThread!!.looper)
        imageReader = ImageReader.newInstance(width, height, PixelFormat.RGBA_8888, 2)
        imageReader!!.setOnImageAvailableListener({ reader ->
            var image: Image? = null
            try {
                image = reader.acquireLatestImage() ?: return@setOnImageAvailableListener
                val plane = image.planes[0]
                val pixelStride = plane.pixelStride
                val rowStride = plane.rowStride
                val rowPadding = rowStride - pixelStride * width
                val padded = Bitmap.createBitmap(
                    width + rowPadding / pixelStride, height, Bitmap.Config.ARGB_8888
                )
                padded.copyPixelsFromBuffer(plane.buffer)
                val frame = Bitmap.createBitmap(padded, 0, 0, width, height)
                padded.recycle()
                synchronized(frameLock) {
                    latestFrame?.recycle()
                    latestFrame = frame
                }
                val now = SystemClock.elapsedRealtime()
                if (now - lastAnalysisAt >= 300L) {
                    lastAnalysisAt = now
                    val analysis = visualAnalyzer.analyze(frame)
                    sendBroadcast(Intent(ACTION_ANALYSIS_UPDATE).apply {
                        setPackage(packageName)
                        putExtra(EXTRA_ANALYSIS_MESSAGE, analysis.message)
                        putExtra(EXTRA_MOTION_PERCENT, analysis.motionPercent)
                        putExtra(EXTRA_CENTER_MOTION_PERCENT, analysis.centerMotionPercent)
                        putExtra(EXTRA_POSSIBLE_BAR, analysis.possibleBar)
                        putExtra(EXTRA_BAR_WIDTH_PERCENT, analysis.barWidthPercent)
                        putExtra(EXTRA_PROGRESS_COLOR_PERCENT, analysis.progressColorPercent)
                    })
                }
            } catch (_: Exception) {
                // Um frame inválido é descartado; a captura continua.
            } finally {
                image?.close()
            }
        }, worker)

        projection?.registerCallback(object : MediaProjection.Callback() {
            override fun onStop() {
                stopCapture()
                stopForeground(STOP_FOREGROUND_REMOVE)
                stopSelf()
            }
        }, worker)
        virtualDisplay = projection?.createVirtualDisplay(
            "NovaBubbleScreenCapture",
            width, height, density,
            DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR,
            imageReader!!.surface, null, worker
        )
    }

    private fun stopCapture() {
        visualAnalyzer.reset()
        lastAnalysisAt = 0L
        try { virtualDisplay?.release() } catch (_: Exception) {}
        virtualDisplay = null
        try { imageReader?.setOnImageAvailableListener(null, null) } catch (_: Exception) {}
        try { imageReader?.close() } catch (_: Exception) {}
        imageReader = null
        try { projection?.stop() } catch (_: Exception) {}
        projection = null
        workerThread?.quitSafely()
        workerThread = null
        worker = null
        synchronized(frameLock) {
            latestFrame?.recycle()
            latestFrame = null
        }
    }

    override fun onDestroy() {
        stopCapture()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    companion object {
        const val ACTION_START = "com.novabubble.capture.START"
        const val ACTION_STOP = "com.novabubble.capture.STOP"
        const val ACTION_ANALYSIS_UPDATE = "com.novabubble.capture.ANALYSIS_UPDATE"
        const val EXTRA_ANALYSIS_MESSAGE = "analysis_message"
        const val EXTRA_MOTION_PERCENT = "motion_percent"
        const val EXTRA_CENTER_MOTION_PERCENT = "center_motion_percent"
        const val EXTRA_POSSIBLE_BAR = "possible_bar"
        const val EXTRA_BAR_WIDTH_PERCENT = "bar_width_percent"
        const val EXTRA_PROGRESS_COLOR_PERCENT = "progress_color_percent"
        const val EXTRA_RESULT_CODE = "capture_result_code"
        const val EXTRA_RESULT_DATA = "capture_result_data"
        private const val CHANNEL_ID = "nova_bubble_capture"
        private const val NOTIFICATION_ID = 102
        private val frameLock = Any()

        @Volatile
        var latestFrame: Bitmap? = null
            private set
    }
}
