package com.example.qlibrary.widget

import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sqrt

data class BitmapSizePx(
    val widthPx: Int,
    val heightPx: Int
) {
    val byteCount: Long
        get() = widthPx.coerceAtLeast(0).toLong() *
            heightPx.coerceAtLeast(0).toLong() *
            WidgetBitmapBudget.BYTES_PER_PIXEL_ARGB_8888
}

/**
 * Pure JVM bitmap memory budget calculator for Android AppWidget RemoteViews.
 * Keeps the cumulative ARGB_8888 footprint strictly below safe Binder / RemoteViews
 * thresholds so large resized widgets never trigger TransactionTooLargeException.
 */
object WidgetBitmapBudget {
    const val BYTES_PER_PIXEL_ARGB_8888 = 4L
    const val SHELF_MAX_BITMAP_BYTES = 2_200_000L
    const val READ_STACK_MAX_BITMAP_BYTES = 1_500_000L
    const val BACKDROP_MAX_WIDTH_PX = 560
    const val BACKDROP_MAX_HEIGHT_PX = 520
    private const val SAFETY_MARGIN = 0.96f

    fun effectiveBudgetBytes(
        defaultMaxBytes: Long,
        screenWidthPx: Int,
        screenHeightPx: Int
    ): Long {
        if (screenWidthPx <= 0 || screenHeightPx <= 0) return defaultMaxBytes
        // Android enforces a per-RemoteViews cap of ~1.5x screen bytes; stay comfortably under 1.0x.
        val screenBytes = screenWidthPx.toLong() * screenHeightPx.toLong() * BYTES_PER_PIXEL_ARGB_8888
        return min(defaultMaxBytes, screenBytes.coerceAtLeast(750_000L))
    }

    fun capAspectPreserving(
        widthPx: Int,
        heightPx: Int,
        maxWidthPx: Int,
        maxHeightPx: Int,
        minWidthPx: Int = 1,
        minHeightPx: Int = 1
    ): BitmapSizePx {
        val safeW = widthPx.coerceAtLeast(minWidthPx)
        val safeH = heightPx.coerceAtLeast(minHeightPx)
        val scaleW = if (safeW > maxWidthPx) maxWidthPx.toFloat() / safeW else 1f
        val scaleH = if (safeH > maxHeightPx) maxHeightPx.toFloat() / safeH else 1f
        val scale = min(scaleW, scaleH)
        return BitmapSizePx(
            widthPx = (safeW * scale).roundToInt().coerceAtLeast(minWidthPx),
            heightPx = (safeH * scale).roundToInt().coerceAtLeast(minHeightPx)
        )
    }

    fun computeScaleFactor(
        plannedBitmaps: List<BitmapSizePx>,
        maxTotalBytes: Long,
        minScale: Float = 0.35f
    ): Float {
        if (plannedBitmaps.isEmpty() || maxTotalBytes <= 0L) return 1f
        val totalBytes = plannedBitmaps.sumOf { it.byteCount }
        if (totalBytes <= 0L || totalBytes <= maxTotalBytes) return 1f
        val rawScale = sqrt(maxTotalBytes.toDouble() / totalBytes.toDouble()).toFloat() * SAFETY_MARGIN
        return rawScale.coerceIn(minScale, 1f)
    }

    fun scaleDimension(px: Int, scale: Float, minPx: Int): Int =
        (px * scale).roundToInt().coerceAtLeast(minPx)
}
