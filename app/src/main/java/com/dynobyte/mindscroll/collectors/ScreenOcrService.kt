package com.dynobyte.mindscroll.collectors

import android.app.Activity
import android.app.Notification
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.Bitmap
import android.graphics.PixelFormat
import android.hardware.display.DisplayManager
import android.hardware.display.VirtualDisplay
import android.media.ImageReader
import android.media.projection.MediaProjection
import android.media.projection.MediaProjectionManager
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.SystemClock
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import com.dynobyte.mindscroll.R
import com.dynobyte.mindscroll.data.JsonCodec
import com.dynobyte.mindscroll.data.OcrSnapshot
import com.dynobyte.mindscroll.data.Repository
import com.dynobyte.mindscroll.data.WatchedApps
import com.dynobyte.mindscroll.debug.Counters
import com.dynobyte.mindscroll.debug.DebugLog
import com.dynobyte.mindscroll.debug.HealthState
import com.dynobyte.mindscroll.util.AppPrefs
import com.dynobyte.mindscroll.util.NotificationChannels
import com.dynobyte.mindscroll.util.Permissions
import com.google.android.gms.tasks.Task
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.TextRecognizer
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine

class ScreenOcrService : Service() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private lateinit var repository: Repository

    private var mediaProjection: MediaProjection? = null
    private var projectionCallback: MediaProjection.Callback? = null
    private var virtualDisplay: VirtualDisplay? = null
    private var imageReader: ImageReader? = null
    private var recognizer: TextRecognizer? = null
    private var captureJob: Job? = null

    @Volatile
    private var running = false

    @Volatile
    private var processing = false

    @Volatile
    private var cleanedUp = false

    override fun onCreate() {
        super.onCreate()
        repository = Repository.get(this)
        recognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
        HealthState.setScreenCaptureRunning(false)
        DebugLog.i("MS_B", "OCR service created")
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            DebugLog.i("MS_B", "OCR stop requested from notification")
            stopSelf()
            return START_NOT_STICKY
        }

        startForegroundCompat()

        val resultCode = intent?.getIntExtra(EXTRA_RESULT_CODE, Activity.RESULT_CANCELED)
            ?: Activity.RESULT_CANCELED
        val resultData: Intent? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            intent?.getParcelableExtra(EXTRA_RESULT_DATA, Intent::class.java)
        } else {
            @Suppress("DEPRECATION")
            intent?.getParcelableExtra(EXTRA_RESULT_DATA)
        }

        if (resultCode != Activity.RESULT_OK || resultData == null) {
            DebugLog.e(
                "MS_B",
                "Missing MediaProjection consent resultCode=$resultCode data=${resultData != null}"
            )
            stopSelf()
            return START_NOT_STICKY
        }

        if (running) {
            DebugLog.w("MS_B", "OCR service already running; ignoring duplicate start")
            return START_NOT_STICKY
        }

        startProjection(resultCode, resultData)
        return START_NOT_STICKY
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onDestroy() {
        cleanup()
        serviceScope.cancel()
        super.onDestroy()
    }

    private fun startForegroundCompat() {
        val type = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION
        } else {
            0
        }
        ServiceCompat.startForeground(
            this,
            NOTIFICATION_ID,
            buildNotification(),
            type
        )
    }

    private fun buildNotification(): Notification {
        val stopIntent = Intent(this, ScreenOcrService::class.java).setAction(ACTION_STOP)
        val stopPending = PendingIntent.getService(
            this,
            1,
            stopIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        return NotificationCompat.Builder(this, NotificationChannels.SCREEN_CAPTURE_CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_mindscroll)
            .setContentTitle(getString(R.string.notification_ocr_title))
            .setContentText(getString(R.string.notification_ocr_text))
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .addAction(R.drawable.ic_stat_mindscroll, getString(R.string.notification_stop), stopPending)
            .build()
    }

    private fun startProjection(resultCode: Int, resultData: Intent) {
        try {
            val manager =
                getSystemService(Context.MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
            val projection = manager.getMediaProjection(resultCode, resultData)
                ?: error("MediaProjectionManager returned null")

            mediaProjection = projection
            val callback = object : MediaProjection.Callback() {
                override fun onStop() {
                    DebugLog.w("MS_B", "MediaProjection stopped by system or user")
                    cleanup()
                    stopSelf()
                }
            }
            projectionCallback = callback
            projection.registerCallback(callback, Handler(Looper.getMainLooper()))

            val metrics = resources.displayMetrics
            val width = (metrics.widthPixels / 2).coerceAtLeast(1)
            val height = (metrics.heightPixels / 2).coerceAtLeast(1)
            val densityDpi = metrics.densityDpi

            val reader = ImageReader.newInstance(
                width,
                height,
                PixelFormat.RGBA_8888,
                2
            )
            imageReader = reader

            val display = projection.createVirtualDisplay(
                "MindScrollOcr",
                width,
                height,
                densityDpi,
                DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR,
                reader.surface,
                null,
                null
            )
            virtualDisplay = display

            running = true
            HealthState.setScreenCaptureRunning(true)
            DebugLog.i(
                "MS_B",
                "Projection started ${width}x$height dpi=$densityDpi " +
                    "interval=${AppPrefs.ocrIntervalSeconds.value}s"
            )
            startCaptureLoop()
        } catch (t: Throwable) {
            Counters.recordError()
            DebugLog.e("MS_B", "Failed to start screen projection", t)
            cleanup()
            stopSelf()
        }
    }

    private fun startCaptureLoop() {
        captureJob = serviceScope.launch {
            while (isActive && running) {
                val interval = AppPrefs.ocrIntervalSeconds.value.coerceIn(2, 5)
                delay(interval * 1_000L)
                if (!running) break

                if (!AppPrefs.collectionEnabled.value) {
                    DebugLog.w("MS_B", "Collection OFF; stopping OCR service")
                    stopSelf()
                    break
                }

                if (!Permissions.isScreenOn(this@ScreenOcrService)) {
                    Counters.recordOcrSkipped()
                    DebugLog.v("MS_B", "OCR skip reason=screen-off")
                    continue
                }

                val foreground = ForegroundTracker.current.value
                if (foreground == null || !WatchedApps.isWatched(foreground.packageName)) {
                    Counters.recordOcrSkipped()
                    DebugLog.v(
                        "MS_B",
                        "OCR skip reason=foreground-not-watched " +
                            "pkg=${foreground?.packageName ?: "unknown"}"
                    )
                    continue
                }

                if (processing) {
                    Counters.recordOcrSkipped()
                    DebugLog.v("MS_B", "OCR skip reason=previous-frame-in-flight")
                    continue
                }

                processing = true
                try {
                    processLatestFrame(foreground.packageName)
                } catch (t: Throwable) {
                    if (t is CancellationException) throw t
                    Counters.recordError()
                    DebugLog.e("MS_B", "OCR frame processing failed", t)
                } finally {
                    processing = false
                }
            }
        }
    }

    private suspend fun processLatestFrame(packageName: String) {
        val reader = imageReader ?: return
        val image = try {
            reader.acquireLatestImage()
        } catch (t: Throwable) {
            Counters.recordError()
            DebugLog.e("MS_B", "acquireLatestImage failed", t)
            null
        } ?: run {
            Counters.recordOcrSkipped()
            DebugLog.v("MS_B", "OCR skip reason=no-image")
            return
        }

        var padded: Bitmap? = null
        var cropped: Bitmap? = null
        var content: Bitmap? = null

        try {
            val width = image.width
            val height = image.height
            val plane = image.planes[0]
            val buffer = plane.buffer
            buffer.rewind()
            val pixelStride = plane.pixelStride
            val rowStride = plane.rowStride
            val rowPadding = rowStride - pixelStride * width
            val paddedWidth = width + rowPadding / pixelStride

            val paddedBitmap = Bitmap.createBitmap(
                paddedWidth,
                height,
                Bitmap.Config.ARGB_8888
            )
            padded = paddedBitmap
            paddedBitmap.copyPixelsFromBuffer(buffer)

            val croppedBitmap = Bitmap.createBitmap(paddedBitmap, 0, 0, width, height)
            if (croppedBitmap !== paddedBitmap) {
                paddedBitmap.recycle()
            }
            padded = null
            cropped = croppedBitmap

            val metricsHeight = resources.displayMetrics.heightPixels.coerceAtLeast(1)
            val scaleY = height.toFloat() / metricsHeight.toFloat()
            val statusHeight = (systemBarHeight("status_bar_height") * scaleY).toInt()
            val navHeight = (systemBarHeight("navigation_bar_height") * scaleY).toInt()
            val maxBars = (height - 1).coerceAtLeast(0)
            val top = statusHeight.coerceIn(0, maxBars)
            val bottom = navHeight.coerceIn(0, maxBars - top)
            val usableHeight = height - top - bottom
            if (usableHeight <= 0) {
                DebugLog.w("MS_B", "OCR skip reason=empty-crop top=$top bottom=$bottom h=$height")
                return
            }

            val contentBitmap = Bitmap.createBitmap(
                croppedBitmap,
                0,
                top,
                width,
                usableHeight
            )
            if (contentBitmap !== croppedBitmap) {
                croppedBitmap.recycle()
            }
            cropped = null
            content = contentBitmap

            val textRecognizer = recognizer
            if (textRecognizer == null) {
                DebugLog.e("MS_B", "OCR skip reason=recognizer-null")
                return
            }

            val started = SystemClock.elapsedRealtime()
            val text = textRecognizer
                .process(InputImage.fromBitmap(contentBitmap, 0))
                .awaitResult()
            val processingMs = SystemClock.elapsedRealtime() - started
            val lines = text.textBlocks
                .flatMap { it.lines }
                .map { it.text.trim() }
                .filter { it.isNotEmpty() }

            val now = System.currentTimeMillis()
            repository.insertOcr(
                OcrSnapshot(
                    timestamp = now,
                    packageName = packageName,
                    linesJson = JsonCodec.encodeLines(lines),
                    lineCount = lines.size,
                    processingMs = processingMs,
                    bitmapWidth = width,
                    bitmapHeight = height
                )
            )
            Counters.recordOcr(packageName, now)
            HealthState.setLastOcrAt(now)
            DebugLog.d(
                "MS_B",
                "OCR pkg=$packageName lines=${lines.size} ms=$processingMs " +
                    "bitmap=${width}x$height"
            )
            if (lines.isEmpty()) {
                DebugLog.w("MS_B", "OCR returned no text pkg=$packageName")
            }
        } finally {
            content?.recycle()
            cropped?.recycle()
            padded?.recycle()
            try {
                image.close()
            } catch (_: Throwable) {
                // Image already closed.
            }
        }
    }

    private fun systemBarHeight(resourceName: String): Int {
        return try {
            val resourceId = resources.getIdentifier(resourceName, "dimen", "android")
            if (resourceId > 0) resources.getDimensionPixelSize(resourceId) else 0
        } catch (_: Throwable) {
            0
        }
    }

    private fun cleanup() {
        if (cleanedUp) return
        cleanedUp = true
        running = false
        captureJob?.cancel()
        captureJob = null

        try {
            virtualDisplay?.release()
        } catch (_: Throwable) {
            // Already released.
        }
        virtualDisplay = null

        try {
            imageReader?.close()
        } catch (_: Throwable) {
            // Already closed.
        }
        imageReader = null

        val callback = projectionCallback
        val projection = mediaProjection
        projectionCallback = null
        mediaProjection = null
        if (callback != null && projection != null) {
            try {
                projection.unregisterCallback(callback)
            } catch (_: Throwable) {
                // Already unregistered.
            }
        }
        try {
            projection?.stop()
        } catch (_: Throwable) {
            // Already stopped.
        }

        try {
            recognizer?.close()
        } catch (_: Throwable) {
            // Already closed.
        }
        recognizer = null

        HealthState.setScreenCaptureRunning(false)
        DebugLog.i("MS_B", "OCR service cleaned up")
    }

    private suspend fun <T> Task<T>.awaitResult(): T = suspendCancellableCoroutine { continuation ->
        addOnSuccessListener { result ->
            if (continuation.isActive) continuation.resume(result)
        }
        addOnFailureListener { error ->
            if (continuation.isActive) continuation.resumeWithException(error)
        }
        addOnCanceledListener { continuation.cancel() }
    }

    companion object {
        private const val NOTIFICATION_ID = 1002
        const val EXTRA_RESULT_CODE = "extra_result_code"
        const val EXTRA_RESULT_DATA = "extra_result_data"
        const val ACTION_STOP = "com.dynobyte.mindscroll.action.STOP_OCR"

        fun start(context: Context, resultCode: Int, resultData: Intent): Boolean {
            return try {
                ContextCompat.startForegroundService(
                    context,
                    Intent(context, ScreenOcrService::class.java)
                        .putExtra(EXTRA_RESULT_CODE, resultCode)
                        .putExtra(EXTRA_RESULT_DATA, resultData)
                )
                true
            } catch (t: Throwable) {
                Counters.recordError()
                DebugLog.e("MS_B", "Failed to start OCR service", t)
                false
            }
        }

        fun stop(context: Context) {
            context.stopService(Intent(context, ScreenOcrService::class.java))
        }
    }
}
