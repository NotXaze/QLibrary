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
import com.example.qlibrary.data.local.entity.Book
import com.example.qlibrary.data.local.entity.ReadingStatus
import com.example.qlibrary.data.local.entity.Shelf
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.first
import kotlin.math.roundToInt

data class WidgetDimensionsDp(
    val widthDp: Int,
    val heightDp: Int
)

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
            try {
                updateSingleWidget(appContext, appWidgetManager, appWidgetId)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "Failed to update resized shelf widget $appWidgetId", e)
            }
        }
    }

    override fun onDeleted(context: Context, appWidgetIds: IntArray) {
        appWidgetIds.forEach { widgetId ->
            ShelfWidgetPreferences.remove(context, widgetId)
            WidgetUpdateSupport.releaseWidgetLock(widgetId)
        }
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
            RowViewIds(R.id.widget_row_3, R.id.widget_spines_row_3, R.id.widget_plank_row_3),
            RowViewIds(R.id.widget_row_4, R.id.widget_spines_row_4, R.id.widget_plank_row_4)
        )

        fun resolveWidgetDimensionsDp(
            context: Context,
            appWidgetManager: AppWidgetManager,
            appWidgetId: Int
        ): WidgetDimensionsDp {
            val options = appWidgetManager.getAppWidgetOptions(appWidgetId)
            val isLandscape = context.resources.configuration.orientation == Configuration.ORIENTATION_LANDSCAPE
            val optMinW = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 0)
            val optMaxW = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_WIDTH, 0)
            val optMinH = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, 0)
            val optMaxH = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT, 0)
            // In portrait, launchers report actual dimensions in (MIN_WIDTH, MAX_HEIGHT);
            // in landscape, in (MAX_WIDTH, MIN_HEIGHT).
            val minWidthDp = (if (isLandscape && optMaxW > 0) optMaxW else if (optMinW > 0) optMinW else 280)
                .coerceAtLeast(180)
            val minHeightDp = (if (isLandscape) {
                if (optMinH > 0) optMinH else 130
            } else {
                if (optMaxH > 0) optMaxH else if (optMinH > 0) optMinH else 130
            }).coerceAtLeast(100)
            return WidgetDimensionsDp(widthDp = minWidthDp, heightDp = minHeightDp)
        }

        suspend fun updateSingleWidget(
            context: Context,
            appWidgetManager: AppWidgetManager,
            appWidgetId: Int
        ) {
            if (appWidgetId == AppWidgetManager.INVALID_APPWIDGET_ID) return
            val appContext = context.applicationContext
            WidgetUpdateSupport.withWidgetUpdateLock(appWidgetId) {
                updateSingleWidgetLocked(appContext, appWidgetManager, appWidgetId)
            }
        }

        private suspend fun updateSingleWidgetLocked(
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
                val rawToRead = db.bookDao().getBooksByStatus(ReadingStatus.TO_READ).first()
                    .sortedByDescending { it.addedAt }
                WidgetBookendCodec.applyCustomBookOrder(rawToRead, config.effectiveCustomBookOrder)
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

            val dimensionsDp = resolveWidgetDimensionsDp(context, appWidgetManager, appWidgetId)
            val rowCount = ShelfWidgetLayout.calculateRowCount(dimensionsDp.heightDp, config.showHeader)
            val rowWeightUnits = ShelfWidgetLayout.calculateRowWeightUnits(dimensionsDp.widthDp)
            val initialEntries = WidgetBookendCodec.mergeBooksAndBookends(orderedBooks, config.effectiveBookends)
            val initialDistribution = ShelfWidgetLayout.distributeEntriesIntoRows(
                entries = initialEntries,
                rowCount = rowCount,
                rowWeightUnits = rowWeightUnits,
                frontFacingBookIds = config.effectiveFrontFacingBookIds
            )

            // Hydrate missing cover spine colors only for the visible books (bounded time & count)
            val visibleCount = initialDistribution.displayedBookCount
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

            val views = buildShelfRemoteViews(
                context = context,
                appWidgetId = appWidgetId,
                dimensionsDp = dimensionsDp,
                targetShelf = targetShelf,
                shelfId = shelfId,
                isToReadShelf = isToReadShelf,
                orderedBooks = hydratedBooks,
                config = config,
                interactive = true
            )

            appWidgetManager.updateAppWidget(appWidgetId, views)
        }

        fun buildShelfRemoteViews(
            context: Context,
            appWidgetId: Int,
            dimensionsDp: WidgetDimensionsDp,
            targetShelf: Shelf?,
            shelfId: Long,
            isToReadShelf: Boolean,
            orderedBooks: List<Book>,
            config: ShelfWidgetConfig,
            interactive: Boolean = true
        ): RemoteViews {
            val appContext = context.applicationContext
            val metrics = appContext.resources.displayMetrics
            val density = metrics.density
            val minWidthDp = dimensionsDp.widthDp.coerceAtLeast(180)
            val minHeightDp = dimensionsDp.heightDp.coerceAtLeast(100)

            val rowCount = ShelfWidgetLayout.calculateRowCount(minHeightDp, config.showHeader)
            val rowWeightUnits = ShelfWidgetLayout.calculateRowWeightUnits(minWidthDp)
            val entries = WidgetBookendCodec.mergeBooksAndBookends(orderedBooks, config.effectiveBookends)
            val distributed = ShelfWidgetLayout.distributeEntriesIntoRows(
                entries = entries,
                rowCount = rowCount,
                rowWeightUnits = rowWeightUnits,
                frontFacingBookIds = config.effectiveFrontFacingBookIds
            )

            val nightMask = appContext.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK
            val isDarkMode = nightMask == Configuration.UI_MODE_NIGHT_YES
            val isTransparent = config.backdrop == ShelfWidgetBackdrop.TRANSPARENT
            val dynamicShelfColors = if (config.woodFinish == ShelfWoodFinish.MATERIAL_YOU) {
                WidgetUpdateSupport.resolveDynamicShelfColors(appContext)
            } else {
                null
            }

            // Plan desired bitmap sizes & compute a safe unified scale factor to prevent TransactionTooLargeException
            val rawWidthPx = (minWidthDp * density).roundToInt().coerceIn(360, 1280)
            val rawHeightPx = (minHeightDp * density).roundToInt().coerceIn(200, 1400)
            val backdropBase = WidgetBitmapBudget.capAspectPreserving(
                widthPx = rawWidthPx,
                heightPx = rawHeightPx,
                maxWidthPx = WidgetBitmapBudget.BACKDROP_MAX_WIDTH_PX,
                maxHeightPx = WidgetBitmapBudget.BACKDROP_MAX_HEIGHT_PX,
                minWidthPx = 240,
                minHeightPx = 120
            )
            val rawPlankWidthPx = (rawWidthPx - (28 * density).roundToInt()).coerceAtLeast(240)
            // Row geometry is fixed (independent of widget height) and mirrors widget_shelf.xml dimens.
            val rawPlankHeightPx = (ShelfWidgetLayout.PLANK_HEIGHT_DP * density).roundToInt()
            val rawRowHeightPx = (ShelfWidgetLayout.ROW_HEIGHT_DP * density).roundToInt()
            val rawSpineSlotHeightPx = rawRowHeightPx - rawPlankHeightPx
            val rawUsableSpinesWidthPx = (rawPlankWidthPx - (8 * density).roundToInt()).coerceAtLeast(200).toFloat()
            val rawDotSizePx = (14 * density).roundToInt().coerceIn(20, 40)

            val spineSlotHeightDp = ShelfWidgetLayout.SPINE_SLOT_HEIGHT_DP
            val unitWidthDp = (rawUsableSpinesWidthPx / density) / rowWeightUnits.toFloat()

            val shelfSeed = targetShelf?.shelfId ?: shelfId
            val arrangedRows = List(rowCount) { rowIdx ->
                ShelfWidgetLayout.arrangeRowEntries(
                    rowEntries = distributed.rows.getOrElse(rowIdx) { emptyList() },
                    rowIndex = rowIdx,
                    rowWeightUnits = rowWeightUnits,
                    shelfSeed = shelfSeed,
                    spineSlotHeightDp = spineSlotHeightDp,
                    unitWidthDp = unitWidthDp
                )
            }

            val plannedBitmaps = buildPlannedBitmaps(
                isTransparent = isTransparent,
                showHeader = config.showHeader,
                backdropBase = backdropBase,
                rawDotSizePx = rawDotSizePx,
                rowCount = rowCount,
                rawPlankWidthPx = rawPlankWidthPx,
                rawPlankHeightPx = rawPlankHeightPx,
                rawUsableSpinesWidthPx = rawUsableSpinesWidthPx,
                rawSpineSlotHeightPx = rawSpineSlotHeightPx,
                rowWeightUnits = rowWeightUnits,
                arrangedRows = arrangedRows,
                density = density
            )
            val effectiveBudget = WidgetBitmapBudget.effectiveBudgetBytes(
                defaultMaxBytes = WidgetBitmapBudget.SHELF_MAX_BITMAP_BYTES,
                screenWidthPx = metrics.widthPixels,
                screenHeightPx = metrics.heightPixels
            )
            var bitmapScale = WidgetBitmapBudget.computeScaleFactor(plannedBitmaps, effectiveBudget)
            val estimatedAfterClamp = WidgetBitmapBudget.estimateScaledBytes(
                plannedBitmaps = plannedBitmaps,
                scale = bitmapScale,
                minWidthPx = 16,
                minHeightPx = 14
            )
            if (estimatedAfterClamp > effectiveBudget && bitmapScale > 0.35f) {
                val trimFactor = (effectiveBudget.toDouble() / estimatedAfterClamp.toDouble())
                bitmapScale = (bitmapScale * kotlin.math.sqrt(trimFactor).toFloat() * 0.96f)
                    .coerceIn(0.35f, bitmapScale)
            }

            val backdropWidthPx = WidgetBitmapBudget.scaleDimension(backdropBase.widthPx, bitmapScale, 180)
            val backdropHeightPx = WidgetBitmapBudget.scaleDimension(backdropBase.heightPx, bitmapScale, 100)
            val plankWidthPx = WidgetBitmapBudget.scaleDimension(rawPlankWidthPx, bitmapScale, 160)
            val plankHeightPx = WidgetBitmapBudget.scaleDimension(rawPlankHeightPx, bitmapScale, 14)
            val spineSlotHeightPx = WidgetBitmapBudget.scaleDimension(rawSpineSlotHeightPx, bitmapScale, 64)
            val usableSpinesWidthPx = (rawUsableSpinesWidthPx * bitmapScale).coerceAtLeast(150f)
            val dotSizePx = WidgetBitmapBudget.scaleDimension(rawDotSizePx, bitmapScale, 16)

            // Resolve Material You semantic colors from XML resources (values-v31 dynamic on Android 12+)
            val onSurfaceColor = ContextCompat.getColor(appContext, R.color.widget_on_surface)
            val onSurfaceVariantColor = ContextCompat.getColor(appContext, R.color.widget_on_surface_variant)
            val onSecondaryContainerColor = ContextCompat.getColor(appContext, R.color.widget_on_secondary_container)
            val primaryFallbackColor = ContextCompat.getColor(appContext, R.color.widget_primary)

            val views = RemoteViews(appContext.packageName, R.layout.widget_shelf)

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
                    targetShelf?.name ?: appContext.getString(R.string.widget_shelf_no_shelf)
                )
                views.setTextColor(R.id.widget_shelf_title, onSurfaceColor)

                if (targetShelf != null) {
                    views.setViewVisibility(R.id.widget_shelf_count, View.VISIBLE)
                    views.setTextViewText(
                        R.id.widget_shelf_count,
                        ShelfWidgetLayout.formatCountBadge(
                            totalBooks = orderedBooks.size,
                            overflowCount = distributed.overflowBookCount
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
            val rootPendingIntent: PendingIntent? = if (interactive) {
                val configIntent = createConfigIntent(appContext, appWidgetId)
                val configAction = configIntent.action.orEmpty()
                val configPendingIntent = PendingIntent.getActivity(
                    appContext,
                    pendingIntentRequestCode(configAction),
                    configIntent,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
                views.setOnClickPendingIntent(R.id.widget_shelf_config_btn, configPendingIntent)

                val pi = if (isToReadShelf) {
                    val rootIntent = Intent(appContext, MainActivity::class.java).apply {
                        action = "com.example.qlibrary.OPEN_TO_READ_$appWidgetId"
                        putExtra(MainActivity.EXTRA_STATUS_FILTER, ReadingStatus.TO_READ.name)
                        flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
                    }
                    PendingIntent.getActivity(
                        appContext,
                        pendingIntentRequestCode(rootIntent.action.orEmpty()),
                        rootIntent,
                        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                    )
                } else if (targetShelf != null) {
                    val rootIntent = Intent(appContext, MainActivity::class.java).apply {
                        action = "com.example.qlibrary.OPEN_SHELF_$appWidgetId"
                        putExtra(MainActivity.EXTRA_SHELF_ID, targetShelf.shelfId)
                        flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
                    }
                    PendingIntent.getActivity(
                        appContext,
                        pendingIntentRequestCode(rootIntent.action.orEmpty()),
                        rootIntent,
                        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                    )
                } else {
                    configPendingIntent
                }
                views.setOnClickPendingIntent(R.id.widget_shelf_header, pi)
                views.setOnClickPendingIntent(R.id.widget_shelf_root, pi)
                pi
            } else {
                null
            }

            // Empty state label (with floating Material You pill when transparent for wallpaper contrast)
            val showEmpty = orderedBooks.isEmpty()
            if (showEmpty) {
                views.setViewVisibility(R.id.widget_shelf_empty, View.VISIBLE)
                views.setTextViewText(
                    R.id.widget_shelf_empty,
                    if (targetShelf == null) {
                        appContext.getString(R.string.widget_shelf_empty_choose)
                    } else {
                        appContext.getString(R.string.widget_shelf_empty_add)
                    }
                )
                views.setTextColor(R.id.widget_shelf_empty, onSurfaceVariantColor)
                views.setInt(
                    R.id.widget_shelf_empty,
                    "setBackgroundResource",
                    if (isTransparent) R.drawable.bg_widget_floating_header else 0
                )
                if (rootPendingIntent != null) {
                    views.setOnClickPendingIntent(R.id.widget_shelf_empty, rootPendingIntent)
                }
            } else {
                views.setViewVisibility(R.id.widget_shelf_empty, View.GONE)
            }

            // Populate each visible shelf row (1..4)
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

                for (item in arrangedRows[rowIdx]) {
                    when (item) {
                        is ShelfRowItem.UprightBook -> {
                            val placed = item.placed
                            val slotWidth = ((usableSpinesWidthPx * item.weightUnits) / rowWeightUnits)
                                .roundToInt()
                                .coerceAtLeast(16)
                            val spineBitmap = if (placed.isFrontFacing) {
                                val coverBitmap = ShelfWidgetRenderer.loadLocalCoverBitmap(
                                    coverUrl = placed.book.coverUrl,
                                    maxDimensionPx = maxOf(slotWidth, spineSlotHeightPx)
                                )
                                try {
                                    ShelfWidgetRenderer.renderFrontFacingBook(
                                        book = placed.book,
                                        index = placed.globalIndex,
                                        slotWidthPx = slotWidth,
                                        slotHeightPx = spineSlotHeightPx,
                                        isDarkMode = isDarkMode,
                                        coverBitmap = coverBitmap
                                    )
                                } finally {
                                    if (coverBitmap != null && !coverBitmap.isRecycled) {
                                        coverBitmap.recycle()
                                    }
                                }
                            } else {
                                ShelfWidgetRenderer.renderBookSpine(
                                    book = placed.book,
                                    index = placed.globalIndex,
                                    slotWidthPx = slotWidth,
                                    slotHeightPx = spineSlotHeightPx,
                                    isDarkMode = isDarkMode
                                )
                            }
                            val spineView = RemoteViews(appContext.packageName, spineLayoutForWeight(item.weightUnits))
                            spineView.setImageViewBitmap(R.id.widget_spine_item_image, spineBitmap)
                            if (interactive) {
                                spineView.setOnClickPendingIntent(
                                    R.id.widget_spine_item_image,
                                    createBookPendingIntent(appContext, appWidgetId, placed)
                                )
                            }
                            views.addView(rowIds.spinesContainerId, spineView)
                        }

                        is ShelfRowItem.LeaningBook -> {
                            val placed = item.placed
                            val slotWidth = ((usableSpinesWidthPx * item.weightUnits) / rowWeightUnits)
                                .roundToInt()
                                .coerceAtLeast(24)
                            val bookWidth = ((usableSpinesWidthPx * placed.weightUnits) / rowWeightUnits)
                                .roundToInt()
                                .coerceAtLeast(16)
                            val leaningBitmap = ShelfWidgetRenderer.renderLeaningBookSpine(
                                book = placed.book,
                                index = placed.globalIndex,
                                slotWidthPx = slotWidth,
                                slotHeightPx = spineSlotHeightPx,
                                bookWidthPx = bookWidth,
                                tiltDegrees = item.tiltDegrees,
                                isDarkMode = isDarkMode
                            )
                            val spineView = RemoteViews(appContext.packageName, spineLayoutForWeight(item.weightUnits))
                            spineView.setImageViewBitmap(R.id.widget_spine_item_image, leaningBitmap)
                            if (interactive) {
                                spineView.setOnClickPendingIntent(
                                    R.id.widget_spine_item_image,
                                    createBookPendingIntent(appContext, appWidgetId, placed)
                                )
                            }
                            views.addView(rowIds.spinesContainerId, spineView)
                        }

                        is ShelfRowItem.HorizontalStack -> {
                            val stackWidth = horizontalStackWidthPx(
                                usableSpinesWidthPx = usableSpinesWidthPx,
                                weightUnits = item.weightUnits,
                                rowWeightUnits = rowWeightUnits,
                                density = density,
                                scale = bitmapScale
                            )
                            val stackView = RemoteViews(appContext.packageName, stackLayoutForWeight(item.weightUnits))

                            // Add top-to-bottom so bottom-most book (index 0) rests flush on the plank
                            for (stackPos in item.books.lastIndex downTo 0) {
                                val placed = item.books[stackPos]
                                val heightDp = ShelfWidgetLayout.horizontalBookHeightDp(placed.weightUnits)
                                val bookHeight = WidgetBitmapBudget.scaleDimension(
                                    px = (heightDp * density).roundToInt(),
                                    scale = bitmapScale,
                                    minPx = 14
                                )
                                val horizBitmap = ShelfWidgetRenderer.renderHorizontalBookSpine(
                                    book = placed.book,
                                    index = placed.globalIndex,
                                    slotWidthPx = stackWidth,
                                    slotHeightPx = bookHeight,
                                    verticalSlotHeightPx = spineSlotHeightPx,
                                    stackPositionFromBottom = stackPos,
                                    isDarkMode = isDarkMode
                                )
                                val barView = RemoteViews(appContext.packageName, hbarLayoutForThickness(placed.weightUnits))
                                barView.setImageViewBitmap(R.id.widget_hbar_item_image, horizBitmap)
                                if (interactive) {
                                    barView.setOnClickPendingIntent(
                                        R.id.widget_hbar_item_image,
                                        createBookPendingIntent(appContext, appWidgetId, placed)
                                    )
                                }
                                stackView.addView(R.id.widget_stack_container, barView)
                            }
                            views.addView(rowIds.spinesContainerId, stackView)
                        }

                        is ShelfRowItem.Bookend -> {
                            val slotWidth = ((usableSpinesWidthPx * item.weightUnits) / rowWeightUnits)
                                .roundToInt()
                                .coerceAtLeast(24)
                            val bookendBitmap = ShelfWidgetRenderer.renderBookend(
                                style = item.style,
                                slotWidthPx = slotWidth,
                                slotHeightPx = spineSlotHeightPx,
                                isDarkMode = isDarkMode
                            )
                            val bookendView = RemoteViews(appContext.packageName, spineLayoutForWeight(item.weightUnits))
                            bookendView.setImageViewBitmap(R.id.widget_spine_item_image, bookendBitmap)
                            if (rootPendingIntent != null) {
                                bookendView.setOnClickPendingIntent(R.id.widget_spine_item_image, rootPendingIntent)
                            }
                            views.addView(rowIds.spinesContainerId, bookendView)
                        }
                    }
                }
            }

            return views
        }

        private fun buildPlannedBitmaps(
            isTransparent: Boolean,
            showHeader: Boolean,
            backdropBase: BitmapSizePx,
            rawDotSizePx: Int,
            rowCount: Int,
            rawPlankWidthPx: Int,
            rawPlankHeightPx: Int,
            rawUsableSpinesWidthPx: Float,
            rawSpineSlotHeightPx: Int,
            rowWeightUnits: Int,
            arrangedRows: List<List<ShelfRowItem>>,
            density: Float
        ): List<BitmapSizePx> = buildList {
            if (!isTransparent) add(backdropBase)
            if (showHeader) add(BitmapSizePx(rawDotSizePx, rawDotSizePx))
            for (rowIdx in 0 until rowCount) {
                add(BitmapSizePx(rawPlankWidthPx, rawPlankHeightPx))
                for (item in arrangedRows[rowIdx]) {
                    when (item) {
                        is ShelfRowItem.UprightBook -> {
                            val slotW = ((rawUsableSpinesWidthPx * item.weightUnits) / rowWeightUnits)
                                .roundToInt()
                                .coerceAtLeast(16)
                            add(BitmapSizePx(slotW, rawSpineSlotHeightPx))
                        }
                        is ShelfRowItem.LeaningBook, is ShelfRowItem.Bookend -> {
                            val slotW = ((rawUsableSpinesWidthPx * item.weightUnits) / rowWeightUnits)
                                .roundToInt()
                                .coerceAtLeast(24)
                            add(BitmapSizePx(slotW, rawSpineSlotHeightPx))
                        }
                        is ShelfRowItem.HorizontalStack -> {
                            val stackW = horizontalStackWidthPx(
                                usableSpinesWidthPx = rawUsableSpinesWidthPx,
                                weightUnits = item.weightUnits,
                                rowWeightUnits = rowWeightUnits,
                                density = density,
                                scale = 1f
                            )
                            for (placed in item.books) {
                                val rawBookH = (ShelfWidgetLayout.horizontalBookHeightDp(placed.weightUnits) * density)
                                    .roundToInt()
                                    .coerceAtLeast(14)
                                add(BitmapSizePx(stackW, rawBookH))
                            }
                        }
                    }
                }
            }
        }

        private fun horizontalStackWidthPx(
            usableSpinesWidthPx: Float,
            weightUnits: Int,
            rowWeightUnits: Int,
            density: Float,
            scale: Float
        ): Int = (((usableSpinesWidthPx * weightUnits) / rowWeightUnits) - (4 * density * scale))
            .roundToInt()
            .coerceAtLeast(48)

        private fun pendingIntentRequestCode(action: String): Int =
            action.hashCode() and 0x7FFFFFFF

        private fun createBookPendingIntent(
            context: Context,
            appWidgetId: Int,
            placed: PlacedShelfBook
        ): PendingIntent {
            val actionName = "com.example.qlibrary.OPEN_BOOK_${appWidgetId}_${placed.globalIndex}"
            val bookIntent = Intent(context, MainActivity::class.java).apply {
                action = actionName
                putExtra(MainActivity.EXTRA_BOOK_ID, placed.book.id)
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
            }
            return PendingIntent.getActivity(
                context,
                pendingIntentRequestCode(actionName),
                bookIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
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

        private fun stackLayoutForWeight(weight: Int): Int = when (weight.coerceIn(6, 16)) {
            6 -> R.layout.widget_stack_w6
            7 -> R.layout.widget_stack_w7
            8 -> R.layout.widget_stack_w8
            9 -> R.layout.widget_stack_w9
            10 -> R.layout.widget_stack_w10
            11 -> R.layout.widget_stack_w11
            12 -> R.layout.widget_stack_w12
            13 -> R.layout.widget_stack_w13
            14 -> R.layout.widget_stack_w14
            15 -> R.layout.widget_stack_w15
            else -> R.layout.widget_stack_w16
        }

        private fun hbarLayoutForThickness(thicknessUnits: Int): Int = when (thicknessUnits.coerceIn(1, 5)) {
            1 -> R.layout.widget_hbar_h1
            2 -> R.layout.widget_hbar_h2
            3 -> R.layout.widget_hbar_h3
            4 -> R.layout.widget_hbar_h4
            else -> R.layout.widget_hbar_h5
        }
    }
}
