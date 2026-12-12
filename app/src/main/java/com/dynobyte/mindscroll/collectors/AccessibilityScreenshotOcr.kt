package com.dynobyte.mindscroll.collectors

import android.accessibilityservice.AccessibilityService
import android.graphics.Bitmap
import android.os.Build
import android.os.SystemClock
import android.view.Display
import androidx.annotation.RequiresApi
import com.dynobyte.mindscroll.debug.Counters
import com.dynobyte.mindscroll.debug.DebugLog
import com.dynobyte.mindscroll.reels.CaptureResult
import com.dynobyte.mindscroll.reels.OcrCapturer
import com.dynobyte.mindscroll.util.AppPrefs
import com.dynobyte.mindscroll.util.Permissions
import com.google.android.gms.tasks.Task
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.TextRecognizer
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlinx.coroutines.suspendCancellableCoroutine

private const val TAG = "MS_B"

/**
 * Silent in-memory screen capture through `AccessibilityService.takeScreenshot()`.
 *
 * The accessibility permission is already granted, so Android returns the frame without a
 * MediaProjection consent dialog and without a screen-recording indicator. Frames stay in
 * memory: the hardware buffer is closed and every bitmap is recycled after recognition.
 */
class AccessibilityScreenshotOcr(
    private val service: AccessibilityService,
    private val isOverlayBlocking: () -> Boolean = { false }
) : OcrCapturer {

    // Offload screenshot hardware-buffer copies from the main thread to avoid UI jank.
    private val screenshotExecutor: ExecutorService = Executors.newSingleThreadExecutor()

    private val recognizer: TextRecognizer by lazy {
        TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
    }

    override suspend fun captureOneShot(packageName: String): CaptureResult? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) {
            DebugLog.w(TAG, "Auto-OCR needs Android 11 (API 30); capture skipped")
            return null
        }
        if (!AppPrefs.collectionEnabled.value || !AppPrefs.autoOcrEnabled.value) {
            DebugLog.v(TAG, "Auto-OCR off; capture skipped pkg=$packageName")
            return null
        }
        if (!Permissions.isScreenOn(service)) {
            Counters.recordOcrSkipped()
            DebugLog.v(TAG, "OCR one-shot skip reason=screen-off")
            return null
        }
        if (isOverlayBlocking()) {
            DebugLog.v(TAG, "OCR one-shot skip reason=nudge-overlay")
            return null
        }
        val activePackage = activeWindowPackage()
        if (activePackage != null && activePackage != packageName) {
            DebugLog.v(TAG, "OCR one-shot skip reason=off-app active=$activePackage expected=$packageName")
            return null
        }

        val screenshot = captureBitmap() ?: run {
            Counters.recordOcrSkipped()
            return null
        }

        var content: Bitmap? = null
        var scaled: Bitmap? = null
        try {
            val width = screenshot.width
            val height = screenshot.height
            if (width <= 0 || height <= 0) {
                DebugLog.w(TAG, "OCR one-shot skip reason=empty-screenshot")
                return null
            }

            val metricsHeight = service.resources.displayMetrics.heightPixels.coerceAtLeast(1)
            val scaleY = height.toFloat() / metricsHeight.toFloat()
            val statusHeight = (systemBarHeight("status_bar_height") * scaleY).toInt()
            val navHeight = (systemBarHeight("navigation_bar_height") * scaleY).toInt()
            val maxBars = (height - 1).coerceAtLeast(0)
            val top = statusHeight.coerceIn(0, maxBars)
            val bottom = navHeight.coerceIn(0, maxBars - top)
            val usableHeight = height - top - bottom
            if (usableHeight <= 0) {
                DebugLog.w(TAG, "OCR one-shot skip reason=empty-crop top=$top bottom=$bottom h=$height")
                return null
            }

            val cropped = Bitmap.createBitmap(screenshot, 0, top, width, usableHeight)
            if (cropped !== screenshot) {
                screenshot.recycle()
            }
            content = cropped

            val targetWidth = width.coerceAtMost(MAX_OCR_WIDTH)
            val targetHeight = (usableHeight * (targetWidth.toFloat() / width.toFloat()))
                .toInt()
                .coerceAtLeast(1)
            scaled = if (targetWidth < width) {
                Bitmap.createScaledBitmap(cropped, targetWidth, targetHeight, true)
            } else {
                cropped
            }

            val started = SystemClock.elapsedRealtime()
            val text = recognizer
                .process(InputImage.fromBitmap(scaled, 0))
                .awaitResult()
            val processingMs = SystemClock.elapsedRealtime() - started
            val lines = text.textBlocks
                .flatMap { it.lines }
                .map { it.text.trim() }
                .filter { it.isNotEmpty() }

            return CaptureResult(lines, processingMs, targetWidth, targetHeight)
        } catch (t: Throwable) {
            Counters.recordError()
            DebugLog.e(TAG, "Auto-OCR capture failed pkg=$packageName", t)
            return null
        } finally {
            if (scaled != null && scaled !== content) {
                scaled.recycle()
            }
            content?.recycle()
        }
    }

    /**
     * Requests one frame from the accessibility service. Android allows about one frame per
     * second, so a rate-limited frame is a normal skip, not an error.
     */
    @RequiresApi(Build.VERSION_CODES.R)
    private suspend fun captureBitmap(): Bitmap? = suspendCancellableCoroutine { continuation ->
        val callback = object : AccessibilityService.TakeScreenshotCallback {
            override fun onSuccess(result: AccessibilityService.ScreenshotResult) {
                val bitmap = try {
                    val buffer = result.hardwareBuffer
                    val wrapped = Bitmap.wrapHardwareBuffer(buffer, result.colorSpace)
                    val software = wrapped?.copy(Bitmap.Config.ARGB_8888, false)
                    wrapped?.recycle()
                    buffer.close()
                    software
                } catch (t: Throwable) {
                    Counters.recordError()
                    DebugLog.e(TAG, "Screenshot conversion failed", t)
                    null
                }
                if (continuation.isActive) continuation.resume(bitmap)
            }

            override fun onFailure(errorCode: Int) {
                if (errorCode == AccessibilityService.ERROR_TAKE_SCREENSHOT_INTERVAL_TIME_SHORT) {
                    DebugLog.v(TAG, "Screenshot rate-limited; checkpoint skipped")
                } else {
                    DebugLog.w(TAG, "Screenshot failed errorCode=$errorCode")
                }
                if (continuation.isActive) continuation.resume(null)
            }
        }

        try {
            service.takeScreenshot(Display.DEFAULT_DISPLAY, screenshotExecutor, callback)
        } catch (t: Throwable) {
            Counters.recordError()
            DebugLog.e(TAG, "takeScreenshot call failed", t)
            if (continuation.isActive) continuation.resume(null)
        }
    }

    private fun systemBarHeight(resourceName: String): Int {
        return try {
            val resourceId = service.resources.getIdentifier(resourceName, "dimen", "android")
            if (resourceId > 0) service.resources.getDimensionPixelSize(resourceId) else 0
        } catch (_: Throwable) {
            0
        }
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

    private fun activeWindowPackage(): String? {
        return try {
            val root = service.rootInActiveWindow ?: return null
            try {
                root.packageName?.toString()
            } finally {
                try {
                    root.recycle()
                } catch (_: Throwable) {
                    // Already recycled.
                }
            }
        } catch (_: Throwable) {
            null
        }
    }

    fun release() {
        try {
            screenshotExecutor.shutdownNow()
        } catch (_: Throwable) {
            // Ignore shutdown failure.
        }
        try {
            recognizer.close()
        } catch (_: Throwable) {
            // Already closed.
        }
    }

    private companion object {
        /** Recognition speed and thermal efficiency matter more than fine-print resolution. */
        const val MAX_OCR_WIDTH = 540
    }
}
