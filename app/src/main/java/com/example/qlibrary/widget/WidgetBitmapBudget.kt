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
    const val BACKDROP_MAX_WIDTH_PX = 560
    const val BACKDROP_MAX_HEIGHT_PX = 520
    private const val SAFETY_MARGIN = 0.96f

    fun effectiveBudgetBytes(
        defaultMaxBytes: Long,
        screenWidthPx: Int,
        screenHeightPx: Int
    ): Long {
        if (defaultMaxBytes <= 0L || screenWidthPx <= 0 || screenHeightPx <= 0) return defaultMaxBytes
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
        val safeMinW = minWidthPx.coerceAtLeast(1)
        val safeMinH = minHeightPx.coerceAtLeast(1)
        val safeMaxW = maxWidthPx.coerceAtLeast(safeMinW)
        val safeMaxH = maxHeightPx.coerceAtLeast(safeMinH)
        val safeW = widthPx.coerceAtLeast(safeMinW)
        val safeH = heightPx.coerceAtLeast(safeMinH)
        val scaleW = if (safeW > safeMaxW) safeMaxW.toFloat() / safeW else 1f
        val scaleH = if (safeH > safeMaxH) safeMaxH.toFloat() / safeH else 1f
        val scale = min(scaleW, scaleH)
        return BitmapSizePx(
            widthPx = (safeW * scale).roundToInt().coerceAtLeast(safeMinW),
            heightPx = (safeH * scale).roundToInt().coerceAtLeast(safeMinH)
        )
    }

    fun computeScaleFactor(
        plannedBitmaps: List<BitmapSizePx>,
        maxTotalBytes: Long,
        minScale: Float = 0.35f
    ): Float {
        if (plannedBitmaps.isEmpty() || maxTotalBytes <= 0L) return 1f
        val safeMinScale = minScale.coerceIn(0.05f, 1f)
        val totalBytes = plannedBitmaps.sumOf { it.byteCount }
        if (totalBytes <= 0L || totalBytes <= maxTotalBytes) return 1f
        val rawScale = sqrt(maxTotalBytes.toDouble() / totalBytes.toDouble()).toFloat() * SAFETY_MARGIN
        return rawScale.coerceIn(safeMinScale, 1f)
    }

    /**
     * Estimates cumulative ARGB_8888 bytes after scaling each bitmap and applying per-bitmap
     * minimum pixel floors, so callers can detect when floor clamping pushes a layout over budget.
     */
    fun estimateScaledBytes(
        plannedBitmaps: List<BitmapSizePx>,
        scale: Float,
        minWidthPx: Int = 1,
        minHeightPx: Int = 1
    ): Long = plannedBitmaps.sumOf { size ->
        val w = scaleDimension(size.widthPx, scale, minWidthPx)
        val h = scaleDimension(size.heightPx, scale, minHeightPx)
        w.toLong() * h.toLong() * BYTES_PER_PIXEL_ARGB_8888
    }

    fun scaleDimension(px: Int, scale: Float, minPx: Int): Int =
        (px * scale).roundToInt().coerceAtLeast(minPx.coerceAtLeast(1))
}
