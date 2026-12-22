package com.example.qlibrary.widget

import android.content.BroadcastReceiver
import android.content.Context
import android.util.Log
import androidx.core.content.ContextCompat
import com.example.qlibrary.R
import com.example.qlibrary.data.local.entity.Book
import com.example.qlibrary.util.SpineColorExtractor
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withTimeoutOrNull
import java.util.concurrent.ConcurrentHashMap

/**
 * Shared coroutine lifecycle, timeout, per-widget serialization, Material You color resolution,
 * and bounded spine-color hydration utilities for QLibrary AppWidgets.
 */
internal object WidgetUpdateSupport {
    private const val TAG = "QLibraryWidget"
    const val DEFAULT_BROADCAST_TIMEOUT_MS = 8_500L
    const val DEFAULT_HYDRATION_TOTAL_TIMEOUT_MS = 3_800L
    private const val PER_BOOK_EXTRACT_TIMEOUT_MS = 1_200L
    private const val FAILED_URL_COOLDOWN_MS = 15L * 60L * 1000L
    private const val MAX_FAILED_URL_CACHE_SIZE = 128

    private val exceptionHandler = CoroutineExceptionHandler { _, throwable ->
        Log.w(TAG, "Unhandled widget coroutine exception", throwable)
    }

    private val broadcastScope = CoroutineScope(SupervisorJob() + Dispatchers.IO + exceptionHandler)
    private val widgetMutexes = ConcurrentHashMap<Int, Mutex>()
    private val failedCoverCooldowns = ConcurrentHashMap<String, Long>()

    /**
     * Serializes updates targeting the same [appWidgetId] across broadcast receivers,
     * background data-change observers, and the config activity so older renders never
     * overwrite newer ones and duplicate cover extractions are avoided.
     */
    suspend fun <T> withWidgetUpdateLock(appWidgetId: Int, block: suspend () -> T): T {
        val mutex = widgetMutexes.computeIfAbsent(appWidgetId) { Mutex() }
        return mutex.withLock { block() }
    }

    /**
     * Clears per-widget synchronization state when a widget instance is removed.
     */
    fun releaseWidgetLock(appWidgetId: Int) {
        widgetMutexes.remove(appWidgetId)
    }

    /**
     * Runs an AppWidgetProvider broadcast update safely within a SupervisorJob scope
     * with a strict timeout so goAsync() never triggers a BroadcastReceiver ANR.
     */
    fun runWidgetAsync(
        pendingResult: BroadcastReceiver.PendingResult,
        timeoutMs: Long = DEFAULT_BROADCAST_TIMEOUT_MS,
        block: suspend () -> Unit
    ) {
        broadcastScope.launch {
            try {
                val completed = withTimeoutOrNull(timeoutMs) {
                    block()
                    true
                }
                if (completed == null) {
                    Log.w(TAG, "Widget async update timed out after ${timeoutMs}ms")
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "Widget async update failed", e)
            } finally {
                runCatching { pendingResult.finish() }
            }
        }
    }

    /**
     * Extracts and persists missing spine colors for visible widget books within a strict
     * time & count budget so slow or offline cover fetches never stall widget rendering.
     */
    suspend fun hydrateBookSpineColors(
        context: Context,
        books: List<Book>,
        maxToExtract: Int = 12,
        totalTimeoutMs: Long = DEFAULT_HYDRATION_TOTAL_TIMEOUT_MS,
        persistBook: suspend (Book) -> Unit
    ): List<Book> {
        if (books.isEmpty() || maxToExtract <= 0 || totalTimeoutMs <= 0L) return books
        val mutable = books.toMutableList()
        var extractedAttempts = 0
        val nowMs = System.currentTimeMillis()
        pruneExpiredCooldowns(nowMs)

        val completed = withTimeoutOrNull(totalTimeoutMs) {
            for (index in mutable.indices) {
                if (extractedAttempts >= maxToExtract) break
                val book = mutable[index]
                val needsPrimary = book.spinePrimaryColor.isNullOrBlank()
                val needsSecondary = book.spineSecondaryColor.isNullOrBlank()
                val coverUrl = book.coverUrl?.trim()
                if ((!needsPrimary && !needsSecondary) || coverUrl.isNullOrEmpty()) continue

                val lastFailureMs = failedCoverCooldowns[coverUrl]
                if (lastFailureMs != null && nowMs - lastFailureMs < FAILED_URL_COOLDOWN_MS) {
                    continue
                }

                extractedAttempts++
                var extractionCompleted = false
                val extracted = withTimeoutOrNull(PER_BOOK_EXTRACT_TIMEOUT_MS) {
                    SpineColorExtractor.extractFromCoverUrl(context, coverUrl).also {
                        extractionCompleted = true
                    }
                }
                if (extracted == null) {
                    // Only cache definite extraction failures (not outer/per-book timeouts)
                    if (extractionCompleted) {
                        recordFailedCover(coverUrl, System.currentTimeMillis())
                    }
                    continue
                }

                failedCoverCooldowns.remove(coverUrl)
                val updated = mergeExtractedSpineColors(
                    book = book,
                    extractedPrimaryHex = extracted.primaryHex,
                    extractedSecondaryHex = extracted.secondaryHex
                )
                if (updated == book) continue
                try {
                    persistBook(updated)
                    mutable[index] = updated
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    Log.w(TAG, "Failed to persist extracted spine colors for book ${book.id}", e)
                }
            }
            true
        }
        if (completed == null) {
            Log.w(TAG, "Spine color hydration hit ${totalTimeoutMs}ms budget after $extractedAttempts attempts")
        }

        return mutable
    }

    private fun pruneExpiredCooldowns(nowMs: Long) {
        if (failedCoverCooldowns.isEmpty()) return
        failedCoverCooldowns.entries.removeIf { nowMs - it.value >= FAILED_URL_COOLDOWN_MS }
    }

    private fun recordFailedCover(coverUrl: String, nowMs: Long) {
        if (failedCoverCooldowns.size >= MAX_FAILED_URL_CACHE_SIZE) {
            val oldestKey = failedCoverCooldowns.entries.minByOrNull { it.value }?.key
            if (oldestKey != null) {
                failedCoverCooldowns.remove(oldestKey)
            }
        }
        failedCoverCooldowns[coverUrl] = nowMs
    }

    /**
     * Resolves the Material You dynamic shelf palette from XML resources
     * (values-v31 / values-night-v31 system colors on Android 12+, fallback light/dark pre-31).
     */
    fun resolveDynamicShelfColors(context: Context): DynamicShelfColors = DynamicShelfColors(
        topBevel = ContextCompat.getColor(context, R.color.widget_shelf_dynamic_top_bevel),
        frontTop = ContextCompat.getColor(context, R.color.widget_shelf_dynamic_front_top),
        frontBottom = ContextCompat.getColor(context, R.color.widget_shelf_dynamic_front_bottom),
        frameOuter = ContextCompat.getColor(context, R.color.widget_shelf_dynamic_frame_outer),
        frameInner = ContextCompat.getColor(context, R.color.widget_shelf_dynamic_frame_inner),
        alcoveTop = ContextCompat.getColor(context, R.color.widget_shelf_dynamic_alcove_top),
        alcoveBottom = ContextCompat.getColor(context, R.color.widget_shelf_dynamic_alcove_bottom)
    )
}

/**
 * Pure JVM helper merging extracted spine colors into [book] while replacing both null
 * and blank strings so blank database values never cause repeated extraction loops.
 */
internal fun mergeExtractedSpineColors(
    book: Book,
    extractedPrimaryHex: String,
    extractedSecondaryHex: String
): Book = book.copy(
    spinePrimaryColor = book.spinePrimaryColor.takeUnless { it.isNullOrBlank() }
        ?: extractedPrimaryHex,
    spineSecondaryColor = book.spineSecondaryColor.takeUnless { it.isNullOrBlank() }
        ?: extractedSecondaryHex
)
