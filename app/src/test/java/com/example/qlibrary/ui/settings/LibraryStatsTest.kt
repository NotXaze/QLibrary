package com.example.qlibrary.ui.settings

import com.example.qlibrary.data.local.entity.Book
import com.example.qlibrary.data.local.entity.ReadingStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneOffset

class LibraryStatsTest {

    @Test
    fun `empty library returns zeroed stats while preserving shelves and collections`() {
        val stats = computeLibraryStats(
            books = emptyList(),
            shelvesCount = 3,
            collectionsCount = 2,
            currentYear = 2026,
            zoneId = ZoneOffset.UTC
        )

        assertEquals(0, stats.totalBooks)
        assertEquals(0, stats.readBooks)
        assertEquals(0, stats.readingBooks)
        assertEquals(0, stats.onHoldBooks)
        assertEquals(0, stats.toReadBooks)
        assertEquals(3, stats.totalShelves)
        assertEquals(2, stats.totalCollections)
        assertEquals(0, stats.totalPagesRead)
        assertEquals(0, stats.totalPages)
        assertEquals(0, stats.completionPercent)
        assertNull(stats.averageRating)
        assertNull(stats.topAuthor)
    }

    @Test
    fun `computes status counts, pages, rating, yearly reads, and top author`() {
        val finishIn2026 = LocalDate.of(2026, 3, 15).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
        val finishIn2025 = LocalDate.of(2025, 11, 2).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()

        val books = listOf(
            Book(
                id = 1,
                title = "Mistborn",
                authors = listOf("Brandon Sanderson"),
                pageCount = 540,
                currentPage = 100, // READ should count full pageCount
                readingStatus = ReadingStatus.READ,
                userRating = 5,
                finishDate = finishIn2026
            ),
            Book(
                id = 2,
                title = "The Well of Ascension",
                authors = listOf("  brandon sanderson "),
                pageCount = 590,
                currentPage = 590,
                readingStatus = ReadingStatus.READ,
                userRating = 4,
                finishDate = finishIn2025
            ),
            Book(
                id = 3,
                title = "Dune",
                authors = listOf("Frank Herbert"),
                pageCount = 600,
                currentPage = 250,
                readingStatus = ReadingStatus.READING,
                userRating = 0
            ),
            Book(
                id = 4,
                title = "Hyperion",
                authors = listOf("Dan Simmons"),
                pageCount = 480,
                currentPage = 120,
                readingStatus = ReadingStatus.ON_HOLD,
                userRating = 3
            ),
            Book(
                id = 5,
                title = "Foundation",
                authors = listOf("Isaac Asimov"),
                pageCount = 300,
                currentPage = 0,
                readingStatus = ReadingStatus.TO_READ
            )
        )

        val stats = computeLibraryStats(
            books = books,
            shelvesCount = 4,
            collectionsCount = 1,
            currentYear = 2026,
            zoneId = ZoneOffset.UTC
        )

        assertEquals(5, stats.totalBooks)
        assertEquals(2, stats.readBooks)
        assertEquals(1, stats.readingBooks)
        assertEquals(1, stats.onHoldBooks)
        assertEquals(1, stats.toReadBooks)
        assertEquals(40, stats.completionPercent)
        assertEquals(540 + 590 + 250 + 120, stats.totalPagesRead)
        assertEquals(540 + 590 + 600 + 480 + 300, stats.totalPages)
        assertEquals(4.0f, stats.averageRating!!, 0.001f)
        assertEquals(3, stats.ratedBooksCount)
        assertEquals(1, stats.readThisYear)
        assertEquals(4, stats.distinctAuthorsCount)
        assertEquals(TopAuthorStat("Brandon Sanderson", 2), stats.topAuthor)
    }

    @Test
    fun `topAuthor is null when no author has at least two books`() {
        val books = listOf(
            Book(id = 1, title = "Book A", authors = listOf("Author One")),
            Book(id = 2, title = "Book B", authors = listOf("Author Two"))
        )

        val stats = computeLibraryStats(
            books = books,
            shelvesCount = 0,
            collectionsCount = 0,
            currentYear = 2026,
            zoneId = ZoneOffset.UTC
        )

        assertEquals(2, stats.distinctAuthorsCount)
        assertNull(stats.topAuthor)
    }

    @Test
    fun `clamps out-of-range pages, deduplicates authors per book, and breaks topAuthor ties alphabetically`() {
        val books = listOf(
            Book(
                id = 1,
                title = "Book 1",
                authors = listOf("Zola", " zola ", ""),
                pageCount = -50,
                currentPage = -10,
                readingStatus = ReadingStatus.READING,
                userRating = 99 // Invalid rating should be ignored
            ),
            Book(
                id = 2,
                title = "Book 2",
                authors = listOf("Zola"),
                pageCount = 200,
                currentPage = 999, // Clamped to 200
                readingStatus = ReadingStatus.READING,
                userRating = -1 // Invalid rating should be ignored
            ),
            Book(
                id = 3,
                title = "Book 3",
                authors = listOf("Camus"),
                pageCount = 0,
                currentPage = 45,
                readingStatus = ReadingStatus.READING
            ),
            Book(
                id = 4,
                title = "Book 4",
                authors = listOf("Camus"),
                pageCount = 100,
                currentPage = 100,
                readingStatus = ReadingStatus.READ
            )
        )

        val stats = computeLibraryStats(
            books = books,
            shelvesCount = 1,
            collectionsCount = 1,
            currentYear = 2026,
            zoneId = ZoneOffset.UTC
        )

        assertEquals(4, stats.totalBooks)
        assertEquals(300, stats.totalPages)
        assertEquals(0 + 200 + 45 + 100, stats.totalPagesRead)
        assertEquals(1f, stats.pagesCompletionRate, 0.0001f)
        assertNull(stats.averageRating)
        assertEquals(0, stats.ratedBooksCount)
        assertEquals(2, stats.distinctAuthorsCount)
        // Both Camus and Zola have 2 books; alphabetical tie-break selects Camus
        assertEquals(TopAuthorStat("Camus", 2), stats.topAuthor)
    }
}
