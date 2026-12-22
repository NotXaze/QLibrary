package com.example.qlibrary.widget

import com.example.qlibrary.data.local.entity.Book
import com.example.qlibrary.data.local.entity.ReadingStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar
import java.util.TimeZone

class ShelfWidgetLayoutTest {

    @Test
    fun calculateRowCount_scalesFromOneToThreeRowsWithHeight() {
        assertEquals(1, ShelfWidgetLayout.calculateRowCount(minHeightDp = 120, showHeader = true))
        assertEquals(1, ShelfWidgetLayout.calculateRowCount(minHeightDp = 190, showHeader = true))
        assertEquals(2, ShelfWidgetLayout.calculateRowCount(minHeightDp = 220, showHeader = true))
        assertEquals(2, ShelfWidgetLayout.calculateRowCount(minHeightDp = 310, showHeader = true))
        assertEquals(3, ShelfWidgetLayout.calculateRowCount(minHeightDp = 360, showHeader = true))
        // Without header, slightly less height is needed to unlock a second row
        assertEquals(2, ShelfWidgetLayout.calculateRowCount(minHeightDp = 185, showHeader = false))
    }

    @Test
    fun calculateRowWeightUnits_adaptsToWidgetWidth() {
        val narrow = ShelfWidgetLayout.calculateRowWeightUnits(180)
        val medium = ShelfWidgetLayout.calculateRowWeightUnits(300)
        val wide = ShelfWidgetLayout.calculateRowWeightUnits(440)
        assertTrue(narrow in 14..20)
        assertTrue(medium > narrow)
        assertTrue(wide > medium)
        assertTrue(wide <= 44)
    }

    @Test
    fun distributeBooksIntoRows_overflowsAcrossRowsAndTracksOverflowCount() {
        val books = List(15) { i ->
            Book(id = i.toLong() + 1, title = "Livre $i", pageCount = 300) // 2 units each
        }

        val twoRows = ShelfWidgetLayout.distributeBooksIntoRows(
            books = books,
            rowCount = 2,
            rowWeightUnits = 10 // 5 books per row -> 10 displayed, 5 overflow
        )

        assertEquals(2, twoRows.rows.size)
        assertEquals(5, twoRows.rows[0].size)
        assertEquals(5, twoRows.rows[1].size)
        assertEquals(10, twoRows.displayedCount)
        assertEquals(5, twoRows.overflowCount)
        assertEquals(0, twoRows.rows[0].first().globalIndex)
        assertEquals(5, twoRows.rows[1].first().globalIndex)
    }

    @Test
    fun formatCountBadge_formatsSingularPluralAndOverflow() {
        assertEquals("0 livre", ShelfWidgetLayout.formatCountBadge(0, 0))
        assertEquals("1 livre", ShelfWidgetLayout.formatCountBadge(1, 0))
        assertEquals("8 livres", ShelfWidgetLayout.formatCountBadge(8, 0))
        assertEquals("18 livres · +6", ShelfWidgetLayout.formatCountBadge(18, 6))
    }

    @Test
    fun woodFinishAndBackdrop_parseCaseInsensitivelyWithSafeFallback() {
        for (finish in ShelfWoodFinish.entries) {
            assertEquals(finish, ShelfWoodFinish.fromName(finish.name))
            assertEquals(finish, ShelfWoodFinish.fromName(finish.name.lowercase()))
        }
        assertTrue(ShelfWoodFinish.entries.contains(ShelfWoodFinish.MATERIAL_YOU))
        assertEquals(ShelfWoodFinish.MATERIAL_YOU, ShelfWoodFinish.fromName("material_you"))
        assertEquals(ShelfWoodFinish.OAK, ShelfWoodFinish.fromName(null))
        assertEquals(ShelfWoodFinish.OAK, ShelfWoodFinish.fromName("unknown"))

        for (backdrop in ShelfWidgetBackdrop.entries) {
            assertEquals(backdrop, ShelfWidgetBackdrop.fromName(backdrop.name))
            assertEquals(backdrop, ShelfWidgetBackdrop.fromName(backdrop.name.lowercase()))
        }
        assertEquals(ShelfWidgetBackdrop.BOOKCASE, ShelfWidgetBackdrop.fromName(null))
        assertEquals(ShelfWidgetBackdrop.BOOKCASE, ShelfWidgetBackdrop.fromName("invalid"))

        for (stackBackdrop in ReadStackBackdrop.entries) {
            assertEquals(stackBackdrop, ReadStackBackdrop.fromName(stackBackdrop.name))
            assertEquals(stackBackdrop, ReadStackBackdrop.fromName(stackBackdrop.name.lowercase()))
        }
        assertEquals(ReadStackBackdrop.CARD, ReadStackBackdrop.fromName(null))
        assertEquals(ReadStackBackdrop.CARD, ReadStackBackdrop.fromName("unknown"))
    }

    @Test
    fun widgetBitmapBudget_keepsNormalWidgetsUnscaledAndCapsLargeWidgets() {
        val smallPlan = listOf(
            BitmapSizePx(520, 240),
            BitmapSizePx(500, 32),
            BitmapSizePx(80, 180),
            BitmapSizePx(80, 180)
        )
        assertEquals(
            1.0f,
            WidgetBitmapBudget.computeScaleFactor(smallPlan, WidgetBitmapBudget.SHELF_MAX_BITMAP_BYTES),
            0.0001f
        )

        // Large 3-row resized tablet widget (~7.8 MB unscaled) must scale down within 2.2 MB budget
        val largePlan = buildList {
            add(BitmapSizePx(560, 520))
            repeat(3) { add(BitmapSizePx(1200, 44)) }
            repeat(30) { add(BitmapSizePx(120, 340)) }
        }
        val scale = WidgetBitmapBudget.computeScaleFactor(largePlan, WidgetBitmapBudget.SHELF_MAX_BITMAP_BYTES)
        assertTrue("Expected scale < 1f for large widget, got $scale", scale < 1f)
        assertTrue("Expected scale >= 0.35f, got $scale", scale >= 0.35f)

        val scaledBytes = largePlan.sumOf {
            BitmapSizePx(
                WidgetBitmapBudget.scaleDimension(it.widthPx, scale, 16),
                WidgetBitmapBudget.scaleDimension(it.heightPx, scale, 16)
            ).byteCount
        }
        assertTrue(
            "Scaled bytes ($scaledBytes) should fit under budget (${WidgetBitmapBudget.SHELF_MAX_BITMAP_BYTES})",
            scaledBytes <= WidgetBitmapBudget.SHELF_MAX_BITMAP_BYTES
        )
    }

    @Test
    fun widgetBitmapBudget_capAspectPreservingMaintainsProportions() {
        val capped = WidgetBitmapBudget.capAspectPreserving(
            widthPx = 1120,
            heightPx = 560,
            maxWidthPx = 560,
            maxHeightPx = 520
        )
        assertEquals(560, capped.widthPx)
        assertEquals(280, capped.heightPx)
    }

    @Test
    fun readStackWidgetLayout_filtersAndSizesResponsively() {
        val tz = TimeZone.getTimeZone("UTC")
        fun utcMillis(year: Int, month: Int, day: Int): Long = Calendar.getInstance(tz).apply {
            set(year, month, day, 12, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis

        val books = listOf(
            Book(id = 1, title = "Janvier", readingStatus = ReadingStatus.READ, finishDate = utcMillis(2026, Calendar.JANUARY, 10)),
            Book(id = 2, title = "Mai ancien", readingStatus = ReadingStatus.READ, finishDate = utcMillis(2026, Calendar.MAY, 2)),
            Book(id = 3, title = "Mai récent", readingStatus = ReadingStatus.READ, finishDate = utcMillis(2026, Calendar.MAY, 18)),
            Book(id = 4, title = "Année passée", readingStatus = ReadingStatus.READ, finishDate = utcMillis(2025, Calendar.MAY, 12)),
            Book(id = 5, title = "Lu sans date", readingStatus = ReadingStatus.READ, finishDate = null),
            Book(id = 6, title = "Pile A", readingStatus = ReadingStatus.TO_READ, addedAt = 100L),
            Book(id = 7, title = "Pile B", readingStatus = ReadingStatus.TO_READ, addedAt = 200L)
        )

        val monthFiltered = ReadStackWidgetLayout.filterBooksForPeriod(books, ReadStackPeriod.MONTH, 2026, Calendar.MAY, tz)
        assertEquals(listOf(3L, 2L), monthFiltered.map { it.id })

        val yearFiltered = ReadStackWidgetLayout.filterBooksForPeriod(books, ReadStackPeriod.YEAR, 2026, Calendar.MAY, tz)
        assertEquals(listOf(3L, 2L, 1L), yearFiltered.map { it.id })

        val toReadFiltered = ReadStackWidgetLayout.filterBooksForPeriod(books, ReadStackPeriod.TO_READ, 2026, Calendar.MAY, tz)
        assertEquals(listOf(7L, 6L), toReadFiltered.map { it.id })

        // Height responsiveness & deterministic series trim width
        val compactMax = ReadStackWidgetLayout.calculateMaxVisibleBooks(220)
        val tallMax = ReadStackWidgetLayout.calculateMaxVisibleBooks(520)
        assertTrue(compactMax in 4..8)
        assertTrue(tallMax > compactMax)
        assertTrue(tallMax <= 18)

        val seriesBook1 = Book(id = 10, title = "Tome 1", seriesName = "Dune")
        val seriesBook2 = Book(id = 11, title = "Tome 2", seriesName = "dune ")
        assertEquals(
            ReadStackWidgetLayout.spineWidthRatioForBook(seriesBook1),
            ReadStackWidgetLayout.spineWidthRatioForBook(seriesBook2),
            0.0001f
        )
    }
}
