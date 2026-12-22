package com.example.qlibrary.widget

import com.example.qlibrary.data.local.entity.Book
import com.example.qlibrary.data.local.entity.ReadingStatus
import java.util.Calendar
import java.util.TimeZone

/**
 * Pure JVM layout and filtering rules for the Read Stack Widget.
 */
object ReadStackWidgetLayout {
    private const val HEADER_AND_PADDING_DP = 76
    private const val AVG_BOOK_SLOT_DP = 25

    fun calculateMaxVisibleBooks(minHeightDp: Int): Int {
        val availableDp = (minHeightDp - HEADER_AND_PADDING_DP).coerceAtLeast(75)
        return (availableDp / AVG_BOOK_SLOT_DP).coerceIn(4, 18)
    }

    fun spineHeightDpForPages(pageCount: Int): Int = when {
        pageCount >= 500 -> 28
        pageCount >= 300 -> 24
        else -> 20
    }

    /**
     * Deterministic subtle trim-width variation (86%..100%) so stacked books look natural
     * while books belonging to the same series or collection keep identical widths.
     */
    fun spineWidthRatioForBook(book: Book): Float {
        val seed = when {
            book.collectionId != null -> ((book.collectionId.hashCode() * 37) and 0x7FFFFFFF) % 13
            !book.seriesName.isNullOrBlank() -> ((book.seriesName.trim().lowercase().hashCode() * 29) and 0x7FFFFFFF) % 13
            else -> ((book.title.hashCode() * 19 + book.pageCount) and 0x7FFFFFFF) % 13
        }
        return (0.86f + seed * 0.011f).coerceIn(0.86f, 1.0f)
    }

    fun filterBooksForPeriod(
        books: List<Book>,
        period: ReadStackPeriod,
        currentYear: Int,
        currentMonth: Int,
        timeZone: TimeZone = TimeZone.getDefault()
    ): List<Book> = when (period) {
        ReadStackPeriod.TO_READ -> {
            books
                .filter { it.readingStatus == ReadingStatus.TO_READ }
                .sortedByDescending { it.addedAt }
        }
        ReadStackPeriod.YEAR, ReadStackPeriod.MONTH -> {
            val cal = Calendar.getInstance(timeZone)
            books
                .filter { book ->
                    if (book.readingStatus != ReadingStatus.READ) return@filter false
                    val ts = book.finishDate ?: return@filter false
                    cal.timeInMillis = ts
                    when (period) {
                        ReadStackPeriod.YEAR -> cal.get(Calendar.YEAR) == currentYear
                        ReadStackPeriod.MONTH ->
                            cal.get(Calendar.YEAR) == currentYear &&
                                cal.get(Calendar.MONTH) == currentMonth
                        ReadStackPeriod.TO_READ -> false
                    }
                }
                .sortedByDescending { it.finishDate ?: 0L }
        }
    }
}
