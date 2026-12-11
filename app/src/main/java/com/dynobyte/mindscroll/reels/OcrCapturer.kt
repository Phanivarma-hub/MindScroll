package com.dynobyte.mindscroll.reels

/**
 * One in-memory OCR capture. Implemented by the accessibility screenshot collector so the
 * checkpoint scheduler does not depend on a specific capture mechanism.
 */
interface OcrCapturer {
    /** Returns recognized lines, or null when the capture was skipped or failed. */
    suspend fun captureOneShot(packageName: String): CaptureResult?
}

data class CaptureResult(
    val lines: List<String>,
    val processingMs: Long,
    val bitmapWidth: Int,
    val bitmapHeight: Int
)
