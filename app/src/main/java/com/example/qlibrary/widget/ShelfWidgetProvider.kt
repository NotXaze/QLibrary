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
import com.example.qlibrary.data.local.entity.Shelf
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.first
import kotlin.math.roundToInt

class ShelfWidgetProvider : AppWidgetProvider() {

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
                    Log.w(TAG, "Failed to update shelf widget $widgetId", e)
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
        appWidgetIds.forEach { ShelfWidgetPreferences.remove(context, it) }
    }

    companion object {
        private const val TAG = "ShelfWidgetProvider"

        private data class RowViewIds(
            val rowContainerId: Int,
            val spinesContainerId: Int,
            val plankImageId: Int
        )

        private val ROW_IDS = listOf(
            RowViewIds(R.id.widget_row_1, R.id.widget_spines_row_1, R.id.widget_plank_row_1),
            RowViewIds(R.id.widget_row_2, R.id.widget_spines_row_2, R.id.widget_plank_row_2),
            RowViewIds(R.id.widget_row_3, R.id.widget_spines_row_3, R.id.widget_plank_row_3)
        )

        suspend fun updateSingleWidget(
            context: Context,
            appWidgetManager: AppWidgetManager,
            appWidgetId: Int
        ) {
            val config = ShelfWidgetPreferences.getConfig(context, appWidgetId)
            val shelfId = config.shelfId
            val db = AppDatabase.getInstance(context)
            val isToReadShelf = shelfId == ShelfWidgetPreferences.TO_READ_SHELF_ID
            val targetShelf: Shelf?
            val orderedBooks = if (isToReadShelf) {
                targetShelf = Shelf(
                    shelfId = ShelfWidgetPreferences.TO_READ_SHELF_ID,
                    name = ShelfWidgetPreferences.TO_READ_SHELF_NAME,
                    colorHex = ShelfWidgetPreferences.TO_READ_SHELF_COLOR_HEX
                )
                db.bookDao().getAllBooks().first()
                    .filter { it.readingStatus == ReadingStatus.TO_READ }
                    .sortedByDescending { it.addedAt }
            } else {
                val shelfWithBooks = if (shelfId != ShelfWidgetPreferences.NO_SHELF) {
                    db.shelfDao().getShelfWithBooks(shelfId).first()
                } else {
                    db.shelfDao().getAllShelvesWithBooks().first().firstOrNull()
                }
                targetShelf = shelfWithBooks?.shelf
                shelfWithBooks?.shelf?.let { shelf ->
                    db.shelfDao().getBooksForShelfOrdered(shelf.shelfId)
                }.orEmpty()
            }

            val options = appWidgetManager.getAppWidgetOptions(appWidgetId)
            val metrics = context.resources.displayMetrics
            val density = metrics.density
            val minWidthDp = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 280).coerceAtLeast(180)
            val minHeightDp = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, 130).coerceAtLeast(100)

            val rowCount = ShelfWidgetLayout.calculateRowCount(minHeightDp, config.showHeader)
            val rowWeightUnits = ShelfWidgetLayout.calculateRowWeightUnits(minWidthDp)
            val initialDistribution = ShelfWidgetLayout.distributeBooksIntoRows(
                books = orderedBooks,
                rowCount = rowCount,
                rowWeightUnits = rowWeightUnits
            )

            // Hydrate missing cover spine colors only for the visible books (bounded time & count)
            val visibleCount = initialDistribution.displayedCount
            val hydratedVisible = WidgetUpdateSupport.hydrateBookSpineColors(
                context = context,
                books = orderedBooks.take(visibleCount),
                maxToExtract = visibleCount.coerceAtMost(14),
                persistBook = { updated -> db.bookDao().updateBook(updated) }
            )
            val hydratedBooks = if (visibleCount < orderedBooks.size) {
                hydratedVisible + orderedBooks.drop(visibleCount)
            } else {
                hydratedVisible
            }
            val distributed = ShelfWidgetLayout.distributeBooksIntoRows(
                books = hydratedBooks,
                rowCount = rowCount,
                rowWeightUnits = rowWeightUnits
            )

            val nightMask = context.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK
            val isDarkMode = nightMask == Configuration.UI_MODE_NIGHT_YES
            val isTransparent = config.backdrop == ShelfWidgetBackdrop.TRANSPARENT
            val dynamicShelfColors = if (config.woodFinish == ShelfWoodFinish.MATERIAL_YOU) {
                WidgetUpdateSupport.resolveDynamicShelfColors(context)
            } else {
                null
            }

            // Plan desired bitmap sizes & compute a safe unified scale factor to prevent TransactionTooLargeException
            val rawWidthPx = (minWidthDp * density).roundToInt().coerceIn(360, 1280)
            val rawHeightPx = (minHeightDp * density).roundToInt().coerceIn(200, 1100)
            val backdropBase = WidgetBitmapBudget.capAspectPreserving(
                widthPx = rawWidthPx,
                heightPx = rawHeightPx,
                maxWidthPx = WidgetBitmapBudget.BACKDROP_MAX_WIDTH_PX,
                maxHeightPx = WidgetBitmapBudget.BACKDROP_MAX_HEIGHT_PX,
                minWidthPx = 240,
                minHeightPx = 120
            )
            val rawPlankWidthPx = (rawWidthPx - (20 * density).roundToInt()).coerceAtLeast(240)
            val rawPlankHeightPx = (14 * density).roundToInt().coerceIn(20, 44)
            val rawHeaderHeightPx = if (config.showHeader) (32 * density).roundToInt() else 0
            val rawVerticalPaddingPx = (16 * density).roundToInt()
            val rawTotalRowsAreaPx = (rawHeightPx - rawHeaderHeightPx - rawVerticalPaddingPx).coerceAtLeast(130)
            val rawRowHeightPx = (rawTotalRowsAreaPx / rowCount).coerceAtLeast(96)
            val rawSpineSlotHeightPx = (rawRowHeightPx - rawPlankHeightPx).coerceAtLeast(76)
            val rawUsableSpinesWidthPx = (rawPlankWidthPx - (8 * density).roundToInt()).coerceAtLeast(200).toFloat()
            val rawDotSizePx = (14 * density).roundToInt().coerceIn(20, 40)

            val plannedBitmaps = buildList {
                if (!isTransparent) add(backdropBase)
                if (config.showHeader) add(BitmapSizePx(rawDotSizePx, rawDotSizePx))
                for (rowIdx in 0 until rowCount) {
                    add(BitmapSizePx(rawPlankWidthPx, rawPlankHeightPx))
                    val rowBooks = distributed.rows.getOrElse(rowIdx) { emptyList() }
                    for (placed in rowBooks) {
                        val slotW = ((rawUsableSpinesWidthPx * placed.weightUnits) / rowWeightUnits)
                            .roundToInt()
                            .coerceAtLeast(18)
                        add(BitmapSizePx(slotW, rawSpineSlotHeightPx))
                    }
                }
            }
            val effectiveBudget = WidgetBitmapBudget.effectiveBudgetBytes(
                defaultMaxBytes = WidgetBitmapBudget.SHELF_MAX_BITMAP_BYTES,
                screenWidthPx = metrics.widthPixels,
                screenHeightPx = metrics.heightPixels
            )
            val bitmapScale = WidgetBitmapBudget.computeScaleFactor(plannedBitmaps, effectiveBudget)

            val backdropWidthPx = WidgetBitmapBudget.scaleDimension(backdropBase.widthPx, bitmapScale, 180)
            val backdropHeightPx = WidgetBitmapBudget.scaleDimension(backdropBase.heightPx, bitmapScale, 100)
            val plankWidthPx = WidgetBitmapBudget.scaleDimension(rawPlankWidthPx, bitmapScale, 160)
            val plankHeightPx = WidgetBitmapBudget.scaleDimension(rawPlankHeightPx, bitmapScale, 14)
            val spineSlotHeightPx = WidgetBitmapBudget.scaleDimension(rawSpineSlotHeightPx, bitmapScale, 64)
            val usableSpinesWidthPx = (rawUsableSpinesWidthPx * bitmapScale).coerceAtLeast(150f)
            val dotSizePx = WidgetBitmapBudget.scaleDimension(rawDotSizePx, bitmapScale, 16)

            // Resolve Material You semantic colors from XML resources (values-v31 dynamic on Android 12+)
            val onSurfaceColor = ContextCompat.getColor(context, R.color.widget_on_surface)
            val onSurfaceVariantColor = ContextCompat.getColor(context, R.color.widget_on_surface_variant)
            val onSecondaryContainerColor = ContextCompat.getColor(context, R.color.widget_on_secondary_container)
            val primaryFallbackColor = ContextCompat.getColor(context, R.color.widget_primary)

            val views = RemoteViews(context.packageName, R.layout.widget_shelf)

            // Backdrop (bookcase cabinet frame or fully transparent floating planks)
            if (isTransparent) {
                views.setViewVisibility(R.id.widget_shelf_background, View.GONE)
            } else {
                views.setViewVisibility(R.id.widget_shelf_background, View.VISIBLE)
                views.setImageViewBitmap(
                    R.id.widget_shelf_background,
                    ShelfWidgetRenderer.renderBookcaseBackdrop(
                        widthPx = backdropWidthPx,
                        heightPx = backdropHeightPx,
                        woodFinish = config.woodFinish,
                        isDarkMode = isDarkMode,
                        dynamicColors = dynamicShelfColors
                    )
                )
            }

            // Native crisp Material You header (with adaptive floating pill when transparent)
            if (config.showHeader) {
                views.setViewVisibility(R.id.widget_shelf_header, View.VISIBLE)
                views.setInt(
                    R.id.widget_shelf_header,
                    "setBackgroundResource",
                    if (isTransparent) R.drawable.bg_widget_floating_header else 0
                )

                views.setImageViewBitmap(
                    R.id.widget_shelf_dot,
                    ShelfWidgetRenderer.renderShelfDot(
                        colorHex = targetShelf?.colorHex,
                        sizePx = dotSizePx,
                        fallbackColor = primaryFallbackColor
                    )
                )
                views.setTextViewText(
                    R.id.widget_shelf_title,
                    targetShelf?.name ?: context.getString(R.string.widget_shelf_no_shelf)
                )
                views.setTextColor(R.id.widget_shelf_title, onSurfaceColor)

                if (targetShelf != null) {
                    views.setViewVisibility(R.id.widget_shelf_count, View.VISIBLE)
                    views.setTextViewText(
                        R.id.widget_shelf_count,
                        ShelfWidgetLayout.formatCountBadge(
                            totalBooks = hydratedBooks.size,
                            overflowCount = distributed.overflowCount
                        )
                    )
                    views.setTextColor(R.id.widget_shelf_count, onSecondaryContainerColor)
                    views.setInt(
                        R.id.widget_shelf_count,
                        "setBackgroundResource",
                        R.drawable.bg_widget_pill_dynamic
                    )
                } else {
                    views.setViewVisibility(R.id.widget_shelf_count, View.GONE)
                }
                views.setInt(R.id.widget_shelf_config_btn, "setColorFilter", onSurfaceVariantColor)
            } else {
                views.setViewVisibility(R.id.widget_shelf_header, View.GONE)
            }

            // Click actions: root/header opens the shelf in QLibrary; tune icon reconfigures the widget
            val rootIntent = if (isToReadShelf) {
                Intent(context, MainActivity::class.java).apply {
                    action = "com.example.qlibrary.OPEN_TO_READ_$appWidgetId"
                    putExtra(MainActivity.EXTRA_STATUS_FILTER, ReadingStatus.TO_READ.name)
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
                }
            } else if (targetShelf != null) {
                Intent(context, MainActivity::class.java).apply {
                    action = "com.example.qlibrary.OPEN_SHELF_$appWidgetId"
                    putExtra(MainActivity.EXTRA_SHELF_ID, targetShelf.shelfId)
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
                }
            } else {
                createConfigIntent(context, appWidgetId)
            }
            val rootPendingIntent = PendingIntent.getActivity(
                context,
                appWidgetId,
                rootIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            views.setOnClickPendingIntent(R.id.widget_shelf_header, rootPendingIntent)
            views.setOnClickPendingIntent(R.id.widget_shelf_root, rootPendingIntent)

            val configPendingIntent = PendingIntent.getActivity(
                context,
                appWidgetId * 1000 + 999,
                createConfigIntent(context, appWidgetId),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            views.setOnClickPendingIntent(R.id.widget_shelf_config_btn, configPendingIntent)

            // Empty state label (with floating Material You pill when transparent for wallpaper contrast)
            val showEmpty = hydratedBooks.isEmpty()
            if (showEmpty) {
                views.setViewVisibility(R.id.widget_shelf_empty, View.VISIBLE)
                views.setTextViewText(
                    R.id.widget_shelf_empty,
                    if (targetShelf == null) {
                        context.getString(R.string.widget_shelf_empty_choose)
                    } else {
                        context.getString(R.string.widget_shelf_empty_add)
                    }
                )
                views.setTextColor(R.id.widget_shelf_empty, onSurfaceVariantColor)
                views.setInt(
                    R.id.widget_shelf_empty,
                    "setBackgroundResource",
                    if (isTransparent) R.drawable.bg_widget_floating_header else 0
                )
                views.setOnClickPendingIntent(R.id.widget_shelf_empty, rootPendingIntent)
            } else {
                views.setViewVisibility(R.id.widget_shelf_empty, View.GONE)
            }

            // Populate each visible shelf row (1..3)
            for (rowIdx in 0 until ShelfWidgetLayout.MAX_ROWS) {
                val rowIds = ROW_IDS[rowIdx]
                views.removeAllViews(rowIds.spinesContainerId)

                if (rowIdx >= rowCount) {
                    views.setViewVisibility(rowIds.rowContainerId, View.GONE)
                    continue
                }

                views.setViewVisibility(rowIds.rowContainerId, View.VISIBLE)
                views.setImageViewBitmap(
                    rowIds.plankImageId,
                    ShelfWidgetRenderer.renderShelfPlank(
                        widthPx = plankWidthPx,
                        heightPx = plankHeightPx,
                        woodFinish = config.woodFinish,
                        isDarkMode = isDarkMode,
                        rowIndex = rowIdx,
                        dynamicColors = dynamicShelfColors
                    )
                )
                views.setFloat(rowIds.spinesContainerId, "setWeightSum", rowWeightUnits.toFloat())

                val rowBooks = distributed.rows.getOrElse(rowIdx) { emptyList() }
                for (placed in rowBooks) {
                    val slotWidth = ((usableSpinesWidthPx * placed.weightUnits) / rowWeightUnits)
                        .roundToInt()
                        .coerceAtLeast(16)
                    val spineBitmap = ShelfWidgetRenderer.renderBookSpine(
                        book = placed.book,
                        index = placed.globalIndex,
                        slotWidthPx = slotWidth,
                        slotHeightPx = spineSlotHeightPx,
                        isDarkMode = isDarkMode
                    )
                    val spineView = RemoteViews(context.packageName, spineLayoutForWeight(placed.weightUnits))
                    spineView.setImageViewBitmap(R.id.widget_spine_item_image, spineBitmap)

                    val bookIntent = Intent(context, MainActivity::class.java).apply {
                        action = "com.example.qlibrary.OPEN_BOOK_${appWidgetId}_${placed.globalIndex}"
                        putExtra(MainActivity.EXTRA_BOOK_ID, placed.book.id)
                        flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
                    }
                    val bookPendingIntent = PendingIntent.getActivity(
                        context,
                        appWidgetId * 1000 + placed.globalIndex + 1,
                        bookIntent,
                        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                    )
                    spineView.setOnClickPendingIntent(R.id.widget_spine_item_image, bookPendingIntent)
                    views.addView(rowIds.spinesContainerId, spineView)
                }
            }

            appWidgetManager.updateAppWidget(appWidgetId, views)
        }

        private fun createConfigIntent(context: Context, appWidgetId: Int): Intent =
            Intent(context, ShelfWidgetConfigActivity::class.java).apply {
                action = "com.example.qlibrary.CONFIG_SHELF_$appWidgetId"
                putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
                flags = Intent.FLAG_ACTIVITY_NEW_TASK
            }

        internal fun spineWeightUnits(pageCount: Int): Int =
            ShelfWidgetLayout.spineWeightUnits(pageCount)

        private fun spineLayoutForWeight(weight: Int): Int = when (weight.coerceIn(1, 8)) {
            1 -> R.layout.widget_spine_w1
            2 -> R.layout.widget_spine_w2
            3 -> R.layout.widget_spine_w3
            4 -> R.layout.widget_spine_w4
            5 -> R.layout.widget_spine_w5
            6 -> R.layout.widget_spine_w6
            7 -> R.layout.widget_spine_w7
            else -> R.layout.widget_spine_w8
        }
    }
}
