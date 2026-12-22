package com.example.qlibrary.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.os.Bundle
import android.util.Log
import android.view.View
import android.widget.RemoteViews
import androidx.core.content.ContextCompat
import com.example.qlibrary.MainActivity
import com.example.qlibrary.R
import com.example.qlibrary.data.local.AppDatabase
import com.example.qlibrary.data.local.entity.ReadingStatus
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.first
import java.util.Calendar
import java.util.Locale
import kotlin.math.roundToInt

class ReadStackWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        val pendingResult = goAsync()
        val appContext = context.applicationContext
        WidgetUpdateSupport.runWidgetAsync(pendingResult) {
            appWidgetIds.forEach { widgetId ->
                try {
                    updateSingleWidget(appContext, appWidgetManager, widgetId)
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    Log.w(TAG, "Failed to update read stack widget $widgetId", e)
                }
            }
        }
    }

    override fun onAppWidgetOptionsChanged(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetId: Int,
        newOptions: Bundle
    ) {
        val pendingResult = goAsync()
        val appContext = context.applicationContext
        WidgetUpdateSupport.runWidgetAsync(pendingResult) {
            updateSingleWidget(appContext, appWidgetManager, appWidgetId)
        }
    }

    override fun onDeleted(context: Context, appWidgetIds: IntArray) {
        appWidgetIds.forEach { ReadStackWidgetPreferences.remove(context, it) }
    }

    companion object {
        private const val TAG = "ReadStackWidgetProvider"

        suspend fun updateSingleWidget(
            context: Context,
            appWidgetManager: AppWidgetManager,
            appWidgetId: Int
        ) {
            val config = ReadStackWidgetPreferences.getConfig(context, appWidgetId)
            val period = config.period
            val isTransparent = config.backdrop == ReadStackBackdrop.TRANSPARENT

            val now = Calendar.getInstance()
            val currentYear = now.get(Calendar.YEAR)
            val currentMonth = now.get(Calendar.MONTH)

            val db = AppDatabase.getInstance(context)
            val allBooks = db.bookDao().getAllBooks().first()
            val stackBooks = ReadStackWidgetLayout.filterBooksForPeriod(
                books = allBooks,
                period = period,
                currentYear = currentYear,
                currentMonth = currentMonth
            )

            val metrics = context.resources.displayMetrics
            val density = metrics.density
            val options = appWidgetManager.getAppWidgetOptions(appWidgetId)
            val minWidthDp = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 68).coerceAtLeast(48)
            val minHeightDp = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, 360).coerceAtLeast(180)
            val maxVisibleBooks = ReadStackWidgetLayout.calculateMaxVisibleBooks(minHeightDp)

            // Hydrate missing spine colors from covers for visible books (bounded time & count)
            val rawVisible = stackBooks.take(maxVisibleBooks)
            val hydratedVisible = WidgetUpdateSupport.hydrateBookSpineColors(
                context = context,
                books = rawVisible,
                maxToExtract = maxVisibleBooks.coerceAtMost(14),
                persistBook = { updated -> db.bookDao().updateBook(updated) }
            )
            val visibleBooks = hydratedVisible.reversed()

            val nightMask = context.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK
            val isDarkMode = nightMask == Configuration.UI_MODE_NIGHT_YES

            // Resolve Material You semantic colors from XML resources
            val onPrimaryContainerColor = ContextCompat.getColor(context, R.color.widget_on_primary_container)
            val onSurfaceVariantColor = ContextCompat.getColor(context, R.color.widget_on_surface_variant)

            val views = RemoteViews(context.packageName, R.layout.widget_read_stack)

            // Adaptive Material You surface card vs transparent floating mode (always legible header pill)
            views.setInt(
                R.id.widget_read_stack_root,
                "setBackgroundResource",
                if (isTransparent) 0 else R.drawable.bg_widget_read_stack_card
            )
            views.setInt(
                R.id.widget_read_stack_header,
                "setBackgroundResource",
                R.drawable.bg_widget_read_stack_header
            )

            views.setTextViewText(R.id.widget_read_stack_count, stackBooks.size.toString())
            views.setTextColor(R.id.widget_read_stack_count, onPrimaryContainerColor)

            val periodLabel = when (period) {
                ReadStackPeriod.YEAR -> currentYear.toString()
                ReadStackPeriod.MONTH -> {
                    now.getDisplayName(Calendar.MONTH, Calendar.SHORT, Locale.FRANCE)
                        ?.replaceFirstChar { it.uppercase() }
                        ?: context.getString(R.string.widget_read_stack_period_month_fallback)
                }
                ReadStackPeriod.TO_READ -> context.getString(R.string.widget_read_stack_period_to_read)
            }
            views.setTextViewText(R.id.widget_read_stack_period, periodLabel)
            views.setTextColor(R.id.widget_read_stack_period, onPrimaryContainerColor)

            val openAppIntent = Intent(context, MainActivity::class.java).apply {
                action = "com.example.qlibrary.OPEN_READ_STACK_$appWidgetId"
                when (period) {
                    ReadStackPeriod.TO_READ -> putExtra(MainActivity.EXTRA_STATUS_FILTER, ReadingStatus.TO_READ.name)
                    ReadStackPeriod.YEAR, ReadStackPeriod.MONTH -> putExtra(MainActivity.EXTRA_STATUS_FILTER, ReadingStatus.READ.name)
                }
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
            }
            val openAppPendingIntent = PendingIntent.getActivity(
                context,
                appWidgetId,
                openAppIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            views.setOnClickPendingIntent(R.id.widget_read_stack_header, openAppPendingIntent)
            views.setOnClickPendingIntent(R.id.widget_read_stack_root, openAppPendingIntent)

            views.removeAllViews(R.id.widget_read_stack_container)

            if (visibleBooks.isEmpty()) {
                val emptyText = if (period == ReadStackPeriod.TO_READ) {
                    context.getString(R.string.widget_read_stack_empty_to_read)
                } else {
                    context.getString(R.string.widget_read_stack_empty_read)
                }
                views.setTextViewText(R.id.widget_read_stack_empty, emptyText)
                views.setTextColor(R.id.widget_read_stack_empty, onSurfaceVariantColor)
                views.setInt(
                    R.id.widget_read_stack_empty,
                    "setBackgroundResource",
                    if (isTransparent) R.drawable.bg_widget_floating_header else 0
                )
                views.setOnClickPendingIntent(R.id.widget_read_stack_empty, openAppPendingIntent)
                views.setViewVisibility(R.id.widget_read_stack_empty, View.VISIBLE)
            } else {
                views.setViewVisibility(R.id.widget_read_stack_empty, View.GONE)

                val usableWidthDp = (minWidthDp - 12).coerceAtLeast(44)
                val rawWidthPx = (usableWidthDp * density).roundToInt().coerceIn(72, 480)
                val plannedSpines = visibleBooks.map { book ->
                    val heightDp = ReadStackWidgetLayout.spineHeightDpForPages(book.pageCount)
                    val heightPx = (heightDp * density).roundToInt().coerceIn(28, 112)
                    BitmapSizePx(rawWidthPx, heightPx)
                }
                val effectiveBudget = WidgetBitmapBudget.effectiveBudgetBytes(
                    defaultMaxBytes = WidgetBitmapBudget.READ_STACK_MAX_BITMAP_BYTES,
                    screenWidthPx = metrics.widthPixels,
                    screenHeightPx = metrics.heightPixels
                )
                val bitmapScale = WidgetBitmapBudget.computeScaleFactor(plannedSpines, effectiveBudget)

                visibleBooks.forEachIndexed { index, book ->
                    val planned = plannedSpines[index]
                    val scaledWidthPx = WidgetBitmapBudget.scaleDimension(planned.widthPx, bitmapScale, 56)
                    val scaledHeightPx = WidgetBitmapBudget.scaleDimension(planned.heightPx, bitmapScale, 20)
                    val bitmap = ReadStackWidgetRenderer.renderHorizontalSpineBitmap(
                        book = book,
                        widthPx = scaledWidthPx,
                        heightPx = scaledHeightPx,
                        widthRatio = ReadStackWidgetLayout.spineWidthRatioForBook(book),
                        isDarkMode = isDarkMode
                    )
                    val itemViews = RemoteViews(context.packageName, R.layout.widget_read_stack_item)
                    itemViews.setImageViewBitmap(R.id.widget_read_stack_spine_image, bitmap)

                    val bookIntent = Intent(context, MainActivity::class.java).apply {
                        action = "com.example.qlibrary.OPEN_STACK_BOOK_${appWidgetId}_${book.id}"
                        putExtra(MainActivity.EXTRA_BOOK_ID, book.id)
                        flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
                    }
                    val bookPendingIntent = PendingIntent.getActivity(
                        context,
                        (appWidgetId * 1000) + index + 1,
                        bookIntent,
                        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                    )
                    itemViews.setOnClickPendingIntent(R.id.widget_read_stack_spine_image, bookPendingIntent)
                    views.addView(R.id.widget_read_stack_container, itemViews)
                }
            }

            appWidgetManager.updateAppWidget(appWidgetId, views)
        }
    }
}
