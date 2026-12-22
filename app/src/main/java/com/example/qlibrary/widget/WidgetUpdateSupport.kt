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
import kotlinx.coroutines.withTimeoutOrNull

/**
 * Shared coroutine lifecycle, timeout, Material You color resolution, and bounded
 * spine-color hydration utilities for QLibrary AppWidgets.
 */
internal object WidgetUpdateSupport {
    private const val TAG = "QLibraryWidget"
    const val DEFAULT_BROADCAST_TIMEOUT_MS = 8_500L
    const val DEFAULT_HYDRATION_TOTAL_TIMEOUT_MS = 3_800L
    private const val PER_BOOK_EXTRACT_TIMEOUT_MS = 1_200L

    private val exceptionHandler = CoroutineExceptionHandler { _, throwable ->
        Log.w(TAG, "Unhandled widget coroutine exception", throwable)
    }

    private val broadcastScope = CoroutineScope(SupervisorJob() + Dispatchers.IO + exceptionHandler)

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
                withTimeoutOrNull(timeoutMs) {
                    block()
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
        if (books.isEmpty()) return books
        val mutable = books.toMutableList()
        var extractedAttempts = 0

        withTimeoutOrNull(totalTimeoutMs) {
            for (index in mutable.indices) {
                if (extractedAttempts >= maxToExtract) break
                val book = mutable[index]
                val needsColors = (book.spinePrimaryColor.isNullOrBlank() || book.spineSecondaryColor.isNullOrBlank())
                if (!needsColors || book.coverUrl.isNullOrBlank()) continue

                extractedAttempts++
                val extracted = withTimeoutOrNull(PER_BOOK_EXTRACT_TIMEOUT_MS) {
                    SpineColorExtractor.extractFromCoverUrl(context, book.coverUrl)
                }
                if (extracted != null) {
                    val updated = book.copy(
                        spinePrimaryColor = book.spinePrimaryColor ?: extracted.primaryHex,
                        spineSecondaryColor = book.spineSecondaryColor ?: extracted.secondaryHex
                    )
                    try {
                        persistBook(updated)
                        mutable[index] = updated
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        Log.w(TAG, "Failed to persist extracted spine colors for book ${book.id}", e)
                    }
                }
            }
        }

        return mutable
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
