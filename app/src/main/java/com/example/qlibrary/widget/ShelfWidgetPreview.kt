package com.example.qlibrary.widget

import android.content.Context
import android.content.res.Configuration
import android.view.ViewGroup
import android.widget.RemoteViews
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.qlibrary.data.local.entity.Book
import com.example.qlibrary.data.local.entity.Shelf
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

/**
 * Hosts the real inflated [RemoteViews] produced by [ShelfWidgetProvider.buildShelfRemoteViews]
 * at its exact widget pixel dimensions and scales it uniformly to fit the preview viewport
 * without distorting rows, spines, leaning books, horizontal stacks, or bookends.
 */
internal class ScaledWidgetPreviewView(context: Context) : ViewGroup(context) {
    var widgetWidthPx: Int = 1
    var widgetHeightPx: Int = 1
    var previewScale: Float = 1f
    private var lastAppliedRemoteViews: RemoteViews? = null

    init {
        clipChildren = true
        clipToPadding = true
    }

    fun applyRemoteViews(remoteViews: RemoteViews) {
        if (lastAppliedRemoteViews === remoteViews) return
        lastAppliedRemoteViews = remoteViews
        removeAllViews()
        val content = remoteViews.apply(context.applicationContext, this)
        addView(content)
        requestLayout()
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val targetW = widgetWidthPx.coerceAtLeast(1)
        val targetH = widgetHeightPx.coerceAtLeast(1)
        val childWidthSpec = MeasureSpec.makeMeasureSpec(targetW, MeasureSpec.EXACTLY)
        val childHeightSpec = MeasureSpec.makeMeasureSpec(targetH, MeasureSpec.EXACTLY)
        for (i in 0 until childCount) {
            getChildAt(i).measure(childWidthSpec, childHeightSpec)
        }
        val scaledW = (targetW * previewScale).roundToInt().coerceAtLeast(1)
        val scaledH = (targetH * previewScale).roundToInt().coerceAtLeast(1)
        setMeasuredDimension(
            resolveSize(scaledW, widthMeasureSpec),
            resolveSize(scaledH, heightMeasureSpec)
        )
    }

    override fun onLayout(changed: Boolean, l: Int, t: Int, r: Int, b: Int) {
        val targetW = widgetWidthPx.coerceAtLeast(1)
        val targetH = widgetHeightPx.coerceAtLeast(1)
        val containerW = r - l
        val containerH = b - t
        val scaledW = targetW * previewScale
        val scaledH = targetH * previewScale
        val offsetX = (containerW - scaledW) / 2f
        val offsetY = (containerH - scaledH) / 2f
        for (i in 0 until childCount) {
            val child = getChildAt(i)
            child.layout(0, 0, targetW, targetH)
            child.pivotX = 0f
            child.pivotY = 0f
            child.scaleX = previewScale
            child.scaleY = previewScale
            child.translationX = offsetX
            child.translationY = offsetY
        }
    }
}

@Composable
internal fun LiveShelfWidgetPreview(
    appWidgetId: Int,
    dimensionsDp: WidgetDimensionsDp,
    shelfId: Long,
    shelfName: String,
    shelfColorHex: String?,
    orderedBooks: List<Book>,
    bookends: List<WidgetBookendPlacement>,
    customBookOrder: List<Long> = emptyList(),
    frontFacingBookIds: Set<Long> = emptySet(),
    woodFinish: ShelfWoodFinish,
    backdrop: ShelfWidgetBackdrop,
    showHeader: Boolean,
    advancedMode: Boolean,
    compact: Boolean = false
) {
    val context = LocalContext.current
    val appContext = remember(context) { context.applicationContext }
    val configuration = LocalConfiguration.current
    val density = LocalDensity.current
    val colorScheme = MaterialTheme.colorScheme

    val isTransparent = backdrop == ShelfWidgetBackdrop.TRANSPARENT
    val systemIsDarkMode = (configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) ==
        Configuration.UI_MODE_NIGHT_YES
    var simulateLightWallpaper by remember(systemIsDarkMode) { mutableStateOf(!systemIsDarkMode) }

    val rowCount = remember(dimensionsDp, showHeader) {
        ShelfWidgetLayout.calculateRowCount(dimensionsDp.heightDp, showHeader)
    }
    val previewConfig = remember(
        shelfId,
        woodFinish,
        backdrop,
        showHeader,
        advancedMode,
        bookends,
        customBookOrder,
        frontFacingBookIds
    ) {
        ShelfWidgetConfig(
            shelfId = shelfId,
            woodFinish = woodFinish,
            backdrop = backdrop,
            showHeader = showHeader,
            advancedMode = advancedMode,
            bookends = if (advancedMode) bookends else emptyList(),
            customBookOrder = if (advancedMode) customBookOrder else emptyList(),
            frontFacingBookIds = if (advancedMode) frontFacingBookIds else emptySet()
        )
    }
    val targetShelf = remember(shelfId, shelfName, shelfColorHex) {
        if (shelfId == ShelfWidgetPreferences.NO_SHELF) {
            null
        } else {
            Shelf(
                shelfId = shelfId,
                name = shelfName,
                colorHex = shelfColorHex
            )
        }
    }

    var renderedRemoteViews by remember { mutableStateOf<RemoteViews?>(null) }
    LaunchedEffect(
        appWidgetId,
        dimensionsDp,
        targetShelf,
        shelfId,
        orderedBooks,
        previewConfig,
        configuration.uiMode,
        configuration.orientation
    ) {
        val built = withContext(Dispatchers.Default) {
            ShelfWidgetProvider.buildShelfRemoteViews(
                context = appContext,
                appWidgetId = appWidgetId,
                dimensionsDp = dimensionsDp,
                targetShelf = targetShelf,
                shelfId = shelfId,
                isToReadShelf = shelfId == ShelfWidgetPreferences.TO_READ_SHELF_ID,
                orderedBooks = orderedBooks,
                config = previewConfig,
                interactive = false
            )
        }
        renderedRemoteViews = built
    }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (!compact) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "Aperçu ($rowCount étage${if (rowCount > 1) "s" else ""})",
                    style = MaterialTheme.typography.labelMedium,
                    color = colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (isTransparent) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = colorScheme.surfaceContainerHigh,
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { simulateLightWallpaper = !simulateLightWallpaper }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Icon(
                                imageVector = if (simulateLightWallpaper) Icons.Rounded.LightMode else Icons.Rounded.DarkMode,
                                contentDescription = null,
                                tint = colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = if (simulateLightWallpaper) "Fond clair" else "Fond sombre",
                                style = MaterialTheme.typography.labelSmall,
                                color = colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }

        val wallpaperBrush = if (isTransparent) {
            if (simulateLightWallpaper) {
                Brush.linearGradient(listOf(Color(0xFFECE7DF), Color(0xFFF4EFE8), Color(0xFFE4E6E1)))
            } else {
                Brush.linearGradient(listOf(Color(0xFF1E232A), Color(0xFF2B313B), Color(0xFF202229)))
            }
        } else {
            Brush.linearGradient(
                listOf(
                    colorScheme.surfaceContainerHigh,
                    colorScheme.surfaceContainer
                )
            )
        }

        val maxPreviewHeight = when {
            compact -> 156.dp
            rowCount >= 2 -> 236.dp
            else -> 184.dp
        }
        val minCardHeight = if (compact) 132.dp else 148.dp

        BoxWithConstraints(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(20.dp))
                .background(wallpaperBrush)
                .padding(8.dp)
        ) {
            val widgetWidthPx = with(density) { dimensionsDp.widthDp.dp.toPx().roundToInt().coerceAtLeast(1) }
            val widgetHeightPx = with(density) { dimensionsDp.heightDp.dp.toPx().roundToInt().coerceAtLeast(1) }
            val availWidthPx = with(density) { maxWidth.toPx().coerceAtLeast(1f) }
            val availHeightPx = with(density) { maxPreviewHeight.toPx().coerceAtLeast(1f) }
            val previewScale = minOf(
                availWidthPx / widgetWidthPx.toFloat(),
                availHeightPx / widgetHeightPx.toFloat(),
                1f
            ).coerceAtLeast(0.2f)

            val scaledWidthDp = with(density) { (widgetWidthPx * previewScale).toDp() }
            val scaledHeightDp = with(density) { (widgetHeightPx * previewScale).toDp() }

            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(maxOf(scaledHeightDp, minCardHeight - 16.dp))
            ) {
                val remoteViews = renderedRemoteViews
                if (remoteViews != null) {
                    AndroidView(
                        factory = { ctx -> ScaledWidgetPreviewView(ctx) },
                        update = { view ->
                            val sizeChanged = view.widgetWidthPx != widgetWidthPx ||
                                view.widgetHeightPx != widgetHeightPx ||
                                view.previewScale != previewScale
                            view.widgetWidthPx = widgetWidthPx
                            view.widgetHeightPx = widgetHeightPx
                            view.previewScale = previewScale
                            view.applyRemoteViews(remoteViews)
                            if (sizeChanged) {
                                view.requestLayout()
                            }
                        },
                        modifier = Modifier.size(width = scaledWidthDp, height = scaledHeightDp)
                    )
                }
            }
        }
    }
}
