package com.example.qlibrary.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarBorder
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ProgressIndicatorDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.example.qlibrary.R
import com.example.qlibrary.data.local.entity.ReadingStatus
import com.example.qlibrary.data.repository.SortOrder

fun ReadingStatus.displayLabel(): String = when (this) {
    ReadingStatus.TO_READ -> "À lire"
    ReadingStatus.READING -> "En cours"
    ReadingStatus.READ -> "Lu"
    ReadingStatus.ON_HOLD -> "En pause"
}

@Composable
fun ReadingStatus.containerColor(): Color = when (this) {
    ReadingStatus.TO_READ -> MaterialTheme.colorScheme.secondaryContainer
    ReadingStatus.READING -> MaterialTheme.colorScheme.primaryContainer
    ReadingStatus.READ -> MaterialTheme.colorScheme.tertiaryContainer
    ReadingStatus.ON_HOLD -> MaterialTheme.colorScheme.surfaceContainerHighest
}

@Composable
fun ReadingStatus.contentColor(): Color = when (this) {
    ReadingStatus.TO_READ -> MaterialTheme.colorScheme.onSecondaryContainer
    ReadingStatus.READING -> MaterialTheme.colorScheme.onPrimaryContainer
    ReadingStatus.READ -> MaterialTheme.colorScheme.onTertiaryContainer
    ReadingStatus.ON_HOLD -> MaterialTheme.colorScheme.onSurfaceVariant
}

@Composable
fun ReadingStatus.accentColor(): Color = when (this) {
    ReadingStatus.TO_READ -> MaterialTheme.colorScheme.secondary
    ReadingStatus.READING -> MaterialTheme.colorScheme.primary
    ReadingStatus.READ -> MaterialTheme.colorScheme.tertiary
    ReadingStatus.ON_HOLD -> MaterialTheme.colorScheme.outline
}

fun SortOrder.displayLabel(): String = when (this) {
    SortOrder.DATE_ADDED_DESC -> "Ajoutés récemment"
    SortOrder.DATE_ADDED_ASC -> "Ajoutés les plus anciens"
    SortOrder.TITLE_ASC -> "Titre (A → Z)"
    SortOrder.TITLE_DESC -> "Titre (Z → A)"
    SortOrder.AUTHOR_ASC -> "Auteur (A → Z)"
    SortOrder.AUTHOR_DESC -> "Auteur (Z → A)"
    SortOrder.SERIES_ASC -> "Série (A → Z)"
    SortOrder.SERIES_DESC -> "Série (Z → A)"
    SortOrder.PROGRESS_DESC -> "Progression (décroissante)"
    SortOrder.PROGRESS_ASC -> "Progression (croissante)"
}

val ShelfColorPalette = listOf(
    "#8B4A2B",
    "#3A6648",
    "#2B5F8A",
    "#6B4E8A",
    "#B86B1A",
    "#B33A3A",
    "#9E3B6B",
    "#5D4E46"
)

fun parseShelfColor(colorHex: String?, fallback: Color): Color {
    if (colorHex.isNullOrBlank()) return fallback
    return runCatching { Color(android.graphics.Color.parseColor(colorHex)) }.getOrDefault(fallback)
}

/**
 * Ensures user-picked shelf/collection accent colors remain legible on dark surfaces.
 */
@Composable
fun adaptiveAccentColor(color: Color): Color {
    val isDarkSurface = MaterialTheme.colorScheme.surface.luminance() < 0.5f
    return if (isDarkSurface && color.luminance() < 0.30f) {
        lerp(color, Color.White, 0.42f)
    } else {
        color
    }
}

@Composable
fun BookCoverImage(
    coverUrl: String?,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 8.dp
) {
    val safeUrl = coverUrl?.let { url ->
        if (url.startsWith("http://")) url.replaceFirst("http://", "https://") else url
    }
    val context = LocalContext.current
    AsyncImage(
        model = ImageRequest.Builder(context)
            .data(safeUrl)
            .crossfade(true)
            .build(),
        placeholder = painterResource(R.drawable.placeholder),
        error = painterResource(R.drawable.placeholder),
        fallback = painterResource(R.drawable.placeholder),
        contentDescription = contentDescription,
        contentScale = ContentScale.Crop,
        modifier = modifier
            .clip(RoundedCornerShape(cornerRadius))
            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
    )
}

@Composable
fun StatusBadge(
    status: ReadingStatus,
    modifier: Modifier = Modifier
) {
    Surface(
        color = status.containerColor(),
        contentColor = status.contentColor(),
        shape = MaterialTheme.shapes.extraSmall,
        modifier = modifier
    ) {
        Text(
            text = status.displayLabel(),
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
        )
    }
}

@Composable
fun StarRatingBar(
    rating: Int,
    modifier: Modifier = Modifier,
    starSize: Dp = 20.dp,
    onRatingChanged: ((Int) -> Unit)? = null
) {
    val rowModifier = if (onRatingChanged == null) {
        modifier.semantics(mergeDescendants = true) {
            contentDescription = "Note : $rating sur 5"
        }
    } else {
        modifier
    }
    Row(
        modifier = rowModifier,
        horizontalArrangement = Arrangement.spacedBy(if (onRatingChanged != null) 0.dp else 2.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        for (i in 1..5) {
            val isFilled = i <= rating
            if (onRatingChanged != null) {
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .clickable {
                            onRatingChanged(if (i == rating) 0 else i)
                        }
                        .padding(3.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (isFilled) Icons.Rounded.Star else Icons.Rounded.StarBorder,
                        contentDescription = "Noter $i sur 5",
                        tint = if (isFilled) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.outlineVariant
                        },
                        modifier = Modifier.size(starSize)
                    )
                }
            } else {
                Icon(
                    imageVector = if (isFilled) Icons.Rounded.Star else Icons.Rounded.StarBorder,
                    contentDescription = null,
                    tint = if (isFilled) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.outlineVariant
                    },
                    modifier = Modifier.size(starSize)
                )
            }
        }
    }
}

@Composable
fun BookProgressBar(
    currentPage: Int,
    pageCount: Int,
    modifier: Modifier = Modifier,
    showLabel: Boolean = true
) {
    if (pageCount <= 0) return
    val targetProgress = (currentPage.toFloat() / pageCount).coerceIn(0f, 1f)
    val animatedProgress by animateFloatAsState(
        targetValue = targetProgress,
        animationSpec = ProgressIndicatorDefaults.ProgressAnimationSpec,
        label = "book_progress"
    )
    val percentage = (targetProgress * 100).toInt()
    Column(modifier = modifier) {
        if (showLabel) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "$currentPage / $pageCount pages",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = "$percentage %",
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.primary
                )
            }
            Spacer(modifier = Modifier.height(4.dp))
        }
        LinearProgressIndicator(
            progress = { animatedProgress },
            color = MaterialTheme.colorScheme.primary,
            trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
            modifier = Modifier
                .fillMaxWidth()
                .height(6.dp)
                .clip(RoundedCornerShape(999.dp)),
            strokeCap = StrokeCap.Round
        )
    }
}

@Composable
fun EmptyStateView(
    icon: ImageVector,
    title: String,
    subtitle: String,
    modifier: Modifier = Modifier,
    action: (@Composable () -> Unit)? = null
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Surface(
            color = MaterialTheme.colorScheme.primaryContainer,
            contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
            shape = MaterialTheme.shapes.extraLarge,
            modifier = Modifier.size(72.dp)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    modifier = Modifier.size(36.dp)
                )
            }
        }
        Spacer(modifier = Modifier.height(16.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = subtitle,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
        if (action != null) {
            Spacer(modifier = Modifier.height(20.dp))
            action()
        }
    }
}
