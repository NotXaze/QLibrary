package com.example.qlibrary.widget

import com.example.qlibrary.data.local.entity.Book
import kotlin.math.roundToInt

data class PlacedShelfBook(
    val book: Book,
    val globalIndex: Int,
    val weightUnits: Int
)

data class DistributedShelf(
    val rows: List<List<PlacedShelfBook>>,
    val displayedCount: Int,
    val overflowCount: Int
)

/**
 * Pure JVM layout calculations for the responsive multi-row Shelf Widget.
 */
object ShelfWidgetLayout {
    const val MAX_ROWS = 3
    private const val PAGES_PER_UNIT = 150f
    private const val DEFAULT_PAGE_COUNT = 250
    private const val TARGET_UNIT_DP = 10.5f

    fun calculateRowCount(minHeightDp: Int, showHeader: Boolean): Int {
        val headerReservationDp = if (showHeader) 32 else 0
        val availableDp = (minHeightDp - headerReservationDp).coerceAtLeast(60)
        return when {
            availableDp >= 300 -> 3
            availableDp >= 175 -> 2
            else -> 1
        }
    }

    fun calculateRowWeightUnits(minWidthDp: Int): Int {
        val usableWidthDp = (minWidthDp - 28).coerceAtLeast(140)
        return (usableWidthDp / TARGET_UNIT_DP).roundToInt().coerceIn(14, 44)
    }

    fun spineWeightUnits(pageCount: Int): Int {
        val effectivePages = if (pageCount > 0) pageCount else DEFAULT_PAGE_COUNT
        return (effectivePages / PAGES_PER_UNIT).roundToInt().coerceIn(1, 8)
    }

    fun distributeBooksIntoRows(
        books: List<Book>,
        rowCount: Int,
        rowWeightUnits: Int
    ): DistributedShelf {
        val safeRowCount = rowCount.coerceIn(1, MAX_ROWS)
        val safeRowUnits = rowWeightUnits.coerceAtLeast(1)
        val rows = List(safeRowCount) { mutableListOf<PlacedShelfBook>() }

        var currentRow = 0
        var usedUnits = 0
        var displayed = 0

        for ((index, book) in books.withIndex()) {
            val weight = spineWeightUnits(book.pageCount).coerceAtMost(safeRowUnits)
            if (usedUnits + weight > safeRowUnits) {
                currentRow++
                usedUnits = 0
            }
            if (currentRow >= safeRowCount) {
                break
            }
            rows[currentRow].add(
                PlacedShelfBook(
                    book = book,
                    globalIndex = index,
                    weightUnits = weight
                )
            )
            usedUnits += weight
            displayed++
        }

        return DistributedShelf(
            rows = rows,
            displayedCount = displayed,
            overflowCount = (books.size - displayed).coerceAtLeast(0)
        )
    }

    fun formatCountBadge(totalBooks: Int, overflowCount: Int): String {
        val base = "$totalBooks livre${if (totalBooks > 1) "s" else ""}"
        return if (overflowCount > 0) "$base · +$overflowCount" else base
    }
}
