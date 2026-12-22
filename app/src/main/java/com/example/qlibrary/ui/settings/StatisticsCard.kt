package com.example.qlibrary.ui.settings

import android.content.res.Configuration
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.rounded.AutoStories
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.Bookmarks
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.CollectionsBookmark
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.example.qlibrary.data.local.entity.ReadingStatus
import com.example.qlibrary.ui.components.accentColor
import com.example.qlibrary.ui.theme.QLibraryTheme
import java.text.NumberFormat
import java.time.LocalDate
import java.util.Locale

@Composable
fun StatisticsCard(
    stats: LibraryStats,
    modifier: Modifier = Modifier,
    currentYear: Int = remember { LocalDate.now().year }
) {
    val readColor = ReadingStatus.READ.accentColor()
    val readingColor = ReadingStatus.READING.accentColor()
    val onHoldColor = ReadingStatus.ON_HOLD.accentColor()
    val toReadColor = ReadingStatus.TO_READ.accentColor()

    Card(
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow
        )
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.BarChart,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp)
                    )
                    Text(
                        text = "Statistiques",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                    )
                }

                if (stats.totalBooks > 0) {
                    Surface(
                        color = MaterialTheme.colorScheme.primaryContainer,
                        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                        shape = RoundedCornerShape(999.dp)
                    ) {
                        Text(
                            text = "${stats.completionPercent} % lus",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                }
            }

            if (stats.totalBooks == 0) {
                EmptyStatisticsState(
                    totalShelves = stats.totalShelves,
                    totalCollections = stats.totalCollections
                )
            } else {
                // Hero KPI tiles: Total books & Pages read
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    HeroStatTile(
                        icon = Icons.AutoMirrored.Rounded.MenuBook,
                        value = formatStatNumber(stats.totalBooks),
                        label = if (stats.totalBooks > 1) "Livres" else "Livre",
                        subtitle = when (stats.distinctAuthorsCount) {
                            0 -> "Bibliothèque"
                            1 -> "1 auteur"
                            else -> "${formatStatNumber(stats.distinctAuthorsCount)} auteurs"
                        },
                        modifier = Modifier.weight(1f)
                    )
                    HeroStatTile(
                        icon = Icons.Rounded.AutoStories,
                        value = formatStatNumber(stats.totalPagesRead),
                        label = "Pages lues",
                        subtitle = if (stats.totalPages > 0) {
                            "sur ${formatStatNumber(stats.totalPages)}"
                        } else {
                            "au total"
                        },
                        modifier = Modifier.weight(1f)
                    )
                }

                // Reading status breakdown bar & legend
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "Répartition de lecture",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    ReadingStatusBreakdownBar(
                        segments = listOf(
                            StatusSegment("Lus", stats.readBooks, readColor),
                            StatusSegment("En cours", stats.readingBooks, readingColor),
                            StatusSegment("En pause", stats.onHoldBooks, onHoldColor),
                            StatusSegment("À lire", stats.toReadBooks, toReadColor)
                        )
                    )

                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(16.dp)
                        ) {
                            StatusLegendItem(
                                label = "Lus",
                                count = stats.readBooks,
                                dotColor = readColor,
                                modifier = Modifier.weight(1f)
                            )
                            StatusLegendItem(
                                label = "En cours",
                                count = stats.readingBooks,
                                dotColor = readingColor,
                                modifier = Modifier.weight(1f)
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(16.dp)
                        ) {
                            StatusLegendItem(
                                label = "En pause",
                                count = stats.onHoldBooks,
                                dotColor = onHoldColor,
                                modifier = Modifier.weight(1f)
                            )
                            StatusLegendItem(
                                label = "À lire",
                                count = stats.toReadBooks,
                                dotColor = toReadColor,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }

                HorizontalDivider(
                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)
                )

                // Secondary metrics grid (2x2)
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        SecondaryMetricItem(
                            icon = Icons.Rounded.Star,
                            label = "Note moyenne",
                            value = stats.averageRating?.let {
                                String.format(Locale.FRENCH, "%.1f / 5", it)
                            } ?: "—",
                            modifier = Modifier.weight(1f)
                        )
                        SecondaryMetricItem(
                            icon = Icons.Rounded.CalendarMonth,
                            label = "Lus en $currentYear",
                            value = formatStatNumber(stats.readThisYear),
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        SecondaryMetricItem(
                            icon = Icons.Rounded.Bookmarks,
                            label = "Étagères",
                            value = formatStatNumber(stats.totalShelves),
                            modifier = Modifier.weight(1f)
                        )
                        SecondaryMetricItem(
                            icon = Icons.Rounded.CollectionsBookmark,
                            label = "Collections",
                            value = formatStatNumber(stats.totalCollections),
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                // Top author highlight
                stats.topAuthor?.let { topAuthor ->
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        shape = MaterialTheme.shapes.medium
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Person,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Auteur le plus présent",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = topAuthor.name,
                                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Surface(
                                color = MaterialTheme.colorScheme.secondaryContainer,
                                contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                                shape = RoundedCornerShape(999.dp)
                            ) {
                                Text(
                                    text = "${topAuthor.bookCount} livre${if (topAuthor.bookCount > 1) "s" else ""}",
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun EmptyStatisticsState(
    totalShelves: Int,
    totalCollections: Int
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = MaterialTheme.colorScheme.surfaceContainer,
        shape = MaterialTheme.shapes.medium
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.AutoStories,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(28.dp)
            )
            Text(
                text = "Aucune statistique pour le moment",
                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold)
            )
            Text(
                text = "Ajoutez vos premiers livres pour suivre votre progression de lecture.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (totalShelves > 0 || totalCollections > 0) {
                Spacer(modifier = Modifier.height(2.dp))
                val summary = buildList {
                    if (totalShelves > 0) {
                        add("$totalShelves étagère${if (totalShelves > 1) "s" else ""}")
                    }
                    if (totalCollections > 0) {
                        add("$totalCollections collection${if (totalCollections > 1) "s" else ""}")
                    }
                }.joinToString(" · ")
                Text(
                    text = summary,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }
    }
}

@Composable
private fun HeroStatTile(
    icon: ImageVector,
    value: String,
    label: String,
    subtitle: String,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        color = MaterialTheme.colorScheme.surfaceContainer,
        shape = MaterialTheme.shapes.medium
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Text(
                text = value,
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

private data class StatusSegment(
    val label: String,
    val count: Int,
    val color: Color
)

@Composable
private fun ReadingStatusBreakdownBar(
    segments: List<StatusSegment>,
    modifier: Modifier = Modifier
) {
    val nonZeroSegments = segments.filter { it.count > 0 }
    val description = nonZeroSegments.joinToString(", ") { "${it.label} : ${it.count}" }
    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(10.dp)
            .clip(RoundedCornerShape(999.dp))
            .background(MaterialTheme.colorScheme.surfaceContainerHighest)
            .semantics {
                if (description.isNotEmpty()) {
                    contentDescription = "Répartition : $description"
                }
            },
        horizontalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        nonZeroSegments.forEach { segment ->
            Box(
                modifier = Modifier
                    .weight(segment.count.toFloat())
                    .fillMaxHeight()
                    .background(segment.color)
            )
        }
    }
}

@Composable
private fun StatusLegendItem(
    label: String,
    count: Int,
    dotColor: Color,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(8.dp)
                    .clip(CircleShape)
                    .background(dotColor)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Spacer(modifier = Modifier.width(6.dp))
        Text(
            text = formatStatNumber(count),
            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}

@Composable
private fun SecondaryMetricItem(
    icon: ImageVector,
    label: String,
    value: String,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .clip(MaterialTheme.shapes.small)
            .background(MaterialTheme.colorScheme.surfaceContainer)
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(16.dp)
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = value,
                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

private fun formatStatNumber(value: Int): String =
    NumberFormat.getIntegerInstance(Locale.FRENCH).format(value)

@Preview(showBackground = true)
@Preview(showBackground = true, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun StatisticsCardPreview() {
    QLibraryTheme(dynamicColor = false) {
        Surface {
            StatisticsCard(
                stats = LibraryStats(
                    totalBooks = 48,
                    readBooks = 22,
                    readingBooks = 4,
                    onHoldBooks = 3,
                    toReadBooks = 19,
                    totalShelves = 6,
                    totalCollections = 4,
                    totalPagesRead = 8420,
                    totalPages = 16500,
                    averageRating = 4.3f,
                    ratedBooksCount = 18,
                    readThisYear = 9,
                    distinctAuthorsCount = 29,
                    topAuthor = TopAuthorStat("Brandon Sanderson", 6)
                ),
                currentYear = 2026,
                modifier = Modifier.padding(16.dp)
            )
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun StatisticsCardEmptyPreview() {
    QLibraryTheme(dynamicColor = false) {
        Surface {
            StatisticsCard(
                stats = LibraryStats(),
                currentYear = 2026,
                modifier = Modifier.padding(16.dp)
            )
        }
    }
}
