package com.example.qlibrary.widget

import com.example.qlibrary.data.local.entity.Book
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ShelfWidgetLayoutTest {

    @Test
    fun calculateRowCount_scalesFromOneToFourRowsWithHeight() {
        // Chrome 24dp + header 36dp, then 90dp per fixed-height row
        val h = { d: Int -> ShelfWidgetLayout.calculateRowCount(d, showHeader = true) }
        assertEquals(1, h(100))
        assertEquals(1, h(150))
        assertEquals(1, h(239))
        assertEquals(2, h(240))
        assertEquals(2, h(329))
        assertEquals(3, h(330))
        assertEquals(3, h(419))
        assertEquals(4, h(420))
        assertEquals(4, h(480))
        assertEquals(4, h(640))

        val n = { d: Int -> ShelfWidgetLayout.calculateRowCount(d, showHeader = false) }
        assertEquals(1, n(114))
        assertEquals(1, n(203))
        assertEquals(2, n(204))
        assertEquals(3, n(294))
        assertEquals(4, n(384))
        assertEquals(4, n(600))
    }

    @Test
    fun rowGeometry_isFixedRegardlessOfWidgetHeight() {
        assertEquals(90, ShelfWidgetLayout.ROW_HEIGHT_DP)
        assertEquals(14, ShelfWidgetLayout.PLANK_HEIGHT_DP)
        assertEquals(
            ShelfWidgetLayout.ROW_HEIGHT_DP - ShelfWidgetLayout.PLANK_HEIGHT_DP,
            ShelfWidgetLayout.SPINE_SLOT_HEIGHT_DP
        )
        // Visible rows always fit in the widget without squashing.
        for (height in 150..640 step 5) {
            for (header in listOf(true, false)) {
                val rows = ShelfWidgetLayout.calculateRowCount(height, header)
                val needed = rows * ShelfWidgetLayout.ROW_HEIGHT_DP +
                    ShelfWidgetLayout.VERTICAL_CHROME_DP +
                    if (header) ShelfWidgetLayout.HEADER_RESERVATION_DP else 0
                assertTrue("height=$height header=$header", needed <= height)
            }
        }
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
    fun distributeBooksIntoRows_supportsFourRows() {
        val books = List(22) { i ->
            Book(id = i.toLong() + 1, title = "Livre $i", pageCount = 300) // 2 units each
        }
        val fourRows = ShelfWidgetLayout.distributeBooksIntoRows(
            books = books,
            rowCount = 4,
            rowWeightUnits = 10 // 5 books per row -> 20 displayed, 2 overflow
        )
        assertEquals(4, fourRows.rows.size)
        assertEquals(5, fourRows.rows[3].size)
        assertEquals(20, fourRows.displayedCount)
        assertEquals(2, fourRows.overflowCount)
    }

    @Test
    fun arrangeRowItems_keepsFullOrSingleBookRowsUpright() {
        val fullRow = List(5) { i ->
            PlacedShelfBook(Book(id = i.toLong() + 1, title = "Book $i", pageCount = 300), i, 2)
        }
        val fullArranged = ShelfWidgetLayout.arrangeRowItems(fullRow, rowIndex = 0, rowWeightUnits = 10, shelfSeed = 42L)
        assertEquals(5, fullArranged.size)
        assertTrue(fullArranged.all { it is ShelfRowItem.UprightBook })

        val singleBook = listOf(PlacedShelfBook(Book(id = 1L, title = "Solo", pageCount = 300), 0, 2))
        val singleArranged = ShelfWidgetLayout.arrangeRowItems(singleBook, rowIndex = 0, rowWeightUnits = 20, shelfSeed = 42L)
        assertEquals(1, singleArranged.size)
        assertTrue(singleArranged.first() is ShelfRowItem.UprightBook)
    }

    @Test
    fun arrangeRowItems_leansLastBookWhenModerateSpaceRemains() {
        val rowBooks = List(4) { i ->
            PlacedShelfBook(Book(id = i.toLong() + 1, title = "Roman $i", pageCount = 300), i, 2)
        } // 8 units used out of 11 -> 3 free units -> leans last book
        val arranged = ShelfWidgetLayout.arrangeRowItems(rowBooks, rowIndex = 1, rowWeightUnits = 11, shelfSeed = 7L)

        assertEquals(4, arranged.size)
        assertTrue(arranged.dropLast(1).all { it is ShelfRowItem.UprightBook })
        val last = arranged.last() as ShelfRowItem.LeaningBook
        assertEquals(rowBooks.last().book.id, last.placed.book.id)
        assertTrue("Expected tilt in 8..14 deg, got ${last.tiltDegrees}", last.tiltDegrees in 8f..14f)
        assertTrue(arranged.sumOf { it.weightUnits } <= 11)

        // Deterministic across refreshes
        val arrangedAgain = ShelfWidgetLayout.arrangeRowItems(rowBooks, rowIndex = 1, rowWeightUnits = 11, shelfSeed = 7L)
        assertEquals(arranged, arrangedAgain)
    }

    @Test
    fun arrangeRowItems_createsHorizontalStackWhenLargeSpaceRemains() {
        val rowBooks = List(5) { i ->
            PlacedShelfBook(Book(id = i.toLong() + 1, title = "Tome $i", pageCount = 300), i, 2)
        } // 10 units used out of 22 -> 12 free units -> horizontal stack at end
        val arranged = ShelfWidgetLayout.arrangeRowItems(rowBooks, rowIndex = 0, rowWeightUnits = 22, shelfSeed = 99L)

        val stack = arranged.last() as ShelfRowItem.HorizontalStack
        assertTrue("Expected 2 or 3 stacked books, got ${stack.books.size}", stack.books.size in 2..3)
        assertEquals(
            ShelfWidgetLayout.requiredStackWeightUnits(spineSlotHeightDp = 96),
            stack.weightUnits
        )
        assertTrue(arranged.sumOf { it.weightUnits } <= 22)

        // All books preserved in order
        val allIds = arranged.flatMap { item ->
            when (item) {
                is ShelfRowItem.UprightBook -> listOf(item.placed.book.id)
                is ShelfRowItem.LeaningBook -> listOf(item.placed.book.id)
                is ShelfRowItem.HorizontalStack -> item.books.map { it.book.id }
                is ShelfRowItem.Bookend -> emptyList()
            }
        }
        assertEquals(rowBooks.map { it.book.id }, allIds)

        // Deterministic across refreshes
        val arrangedAgain = ShelfWidgetLayout.arrangeRowItems(rowBooks, rowIndex = 0, rowWeightUnits = 22, shelfSeed = 99L)
        assertEquals(arranged, arrangedAgain)
    }

    @Test
    fun horizontalBookDimensions_matchVerticalSpineProportions() {
        assertEquals(10, ShelfWidgetLayout.horizontalBookHeightDp(1))
        assertEquals(20, ShelfWidgetLayout.horizontalBookHeightDp(2))
        assertEquals(30, ShelfWidgetLayout.horizontalBookHeightDp(3))
        assertEquals(40, ShelfWidgetLayout.horizontalBookHeightDp(4))
        assertEquals(50, ShelfWidgetLayout.horizontalBookHeightDp(5))

        // Tall 1-row widget (140dp slot) needs ~14 weight units for full-length horizontal books
        val tallStackUnits = ShelfWidgetLayout.requiredStackWeightUnits(spineSlotHeightDp = 140, unitWidthDp = 10.5f)
        assertTrue("Expected tall stack units in 13..15, got $tallStackUnits", tallStackUnits in 13..15)

        // On a compact row (spineSlotHeightDp = 64 -> max stack height = 51dp),
        // 3 books of 20dp (60dp) must fall back to 2 books (40dp) so they never overflow
        val books = List(5) { i ->
            PlacedShelfBook(Book(id = i.toLong() + 1, title = "Pavé $i", pageCount = 300), i, 2)
        }
        val compactArranged = ShelfWidgetLayout.arrangeRowItems(
            rowBooks = books,
            rowIndex = 0,
            rowWeightUnits = 22,
            shelfSeed = 99L,
            spineSlotHeightDp = 64
        )
        val compactStack = compactArranged.last() as ShelfRowItem.HorizontalStack
        assertEquals(2, compactStack.books.size)
        assertTrue(compactStack.books.sumOf { ShelfWidgetLayout.horizontalBookHeightDp(it.weightUnits) } <= 51)
    }

    @Test
    fun widgetBitmapBudget_keepsFourFullRowsWithinSafeBudget() {
        val fourRowPlan = buildList {
            add(BitmapSizePx(560, 520)) // capped backdrop
            add(BitmapSizePx(32, 32))   // header dot
            repeat(4) { add(BitmapSizePx(1240, 44)) } // 4 planks
            repeat(48) { add(BitmapSizePx(100, 280)) } // 4 full rows of 12 books
        }
        val scale = WidgetBitmapBudget.computeScaleFactor(fourRowPlan, WidgetBitmapBudget.SHELF_MAX_BITMAP_BYTES)
        assertTrue("Expected scale < 1f for 4 full rows, got $scale", scale < 1f)
        assertTrue("Expected scale >= 0.35f, got $scale", scale >= 0.35f)

        val scaledBytes = fourRowPlan.sumOf {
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
    fun bookendCodec_roundTripsPlacementsAndCustomOrderSafely() {
        val placements = listOf(
            WidgetBookendPlacement(WidgetBookendPlacement.ANCHOR_START, ShelfBookendStyle.ANTIQUE_COLUMN),
            WidgetBookendPlacement(12L, ShelfBookendStyle.POTTED_PLANT),
            WidgetBookendPlacement(12L, ShelfBookendStyle.MANDRAKE),
            WidgetBookendPlacement(12L, ShelfBookendStyle.AMETHYST_GEODE),
            WidgetBookendPlacement(24L, ShelfBookendStyle.COLOSSEUM),
            WidgetBookendPlacement(42L, ShelfBookendStyle.BARAD_DUR),
            WidgetBookendPlacement(77L, ShelfBookendStyle.ATREIDES_BULL),
            WidgetBookendPlacement(82L, ShelfBookendStyle.HOLLOW_KNIGHT),
            WidgetBookendPlacement(88L, ShelfBookendStyle.CERBERUS_STATUE),
            WidgetBookendPlacement(99L, ShelfBookendStyle.WORLD_GLOBE),
            WidgetBookendPlacement(105L, ShelfBookendStyle.DEATH_STAR_GLOBE),
            WidgetBookendPlacement(112L, ShelfBookendStyle.HELLDIVER_HELMET)
        )
        val encoded = WidgetBookendCodec.encodePlacements(placements)
        assertEquals(placements, WidgetBookendCodec.decodePlacements(encoded))

        // Invalid or legacy tokens are skipped safely
        val decodedPartial = WidgetBookendCodec.decodePlacements("bad;12:POTTED_PLANT;99:UNKNOWN;-1:death_star_globe")
        assertEquals(
            listOf(
                WidgetBookendPlacement(12L, ShelfBookendStyle.POTTED_PLANT),
                WidgetBookendPlacement(-1L, ShelfBookendStyle.DEATH_STAR_GLOBE)
            ),
            decodedPartial
        )

        val order = listOf(5L, 2L, 9L, 1L)
        assertEquals(order, WidgetBookendCodec.decodeBookOrder(WidgetBookendCodec.encodeBookOrder(order)))
    }

    @Test
    fun bookendCodec_mergesExtractsAndAutoInsertsBetweenCollections() {
        val b1 = Book(id = 1L, title = "Dune 1", collectionId = 10L)
        val b2 = Book(id = 2L, title = "Dune 2", collectionId = 10L)
        val b3 = Book(id = 3L, title = "Fondation 1", collectionId = 20L)
        val b4 = Book(id = 4L, title = "Fondation 2", collectionId = 20L)
        val books = listOf(b1, b2, b3, b4)

        val autoItems = WidgetBookendCodec.autoInsertBetweenCollections(
            books = books,
            styles = listOf(ShelfBookendStyle.WORLD_GLOBE)
        )
        assertEquals(5, autoItems.size)
        assertEquals(ShelfInputItem.BookendItem(ShelfBookendStyle.WORLD_GLOBE), autoItems[2])

        val extracted = WidgetBookendCodec.extractPlacements(autoItems)
        assertEquals(listOf(WidgetBookendPlacement(2L, ShelfBookendStyle.WORLD_GLOBE)), extracted)

        // Round-trip merge drops orphaned bookends whose anchor book was removed
        val withOrphan = extracted + WidgetBookendPlacement(999L, ShelfBookendStyle.POTTED_PLANT)
        val merged = WidgetBookendCodec.mergeBooksAndBookends(books, withOrphan)
        assertEquals(autoItems, merged)

        // Custom order preserves newly added books at the end
        val reordered = WidgetBookendCodec.applyCustomBookOrder(books, listOf(4L, 2L, 888L))
        assertEquals(listOf(4L, 2L, 1L, 3L), reordered.map { it.id })
    }

    @Test
    fun distributeAndArrangeEntries_countsOnlyBooksAndRespectsBookendCapacity() {
        val books = List(6) { i ->
            Book(id = i.toLong() + 1, title = "Tome $i", pageCount = 300) // 2 units each
        }
        val entries = listOf(
            ShelfInputItem.BookItem(books[0]),
            ShelfInputItem.BookItem(books[1]),
            ShelfInputItem.BookendItem(ShelfBookendStyle.AMETHYST_GEODE), // 4 units
            ShelfInputItem.BookItem(books[2]),
            ShelfInputItem.BookItem(books[3]),
            ShelfInputItem.BookendItem(ShelfBookendStyle.DEATH_STAR_GLOBE), // 5 units
            ShelfInputItem.BookItem(books[4]),
            ShelfInputItem.BookItem(books[5])
        )

        // Row capacity = 12 units -> Row 0: B0(2)+B1(2)+Geode(4)+B2(2)+B3(2)=12u; Row 1: Globe(5)+B4(2)+B5(2)=9u
        val distributed = ShelfWidgetLayout.distributeEntriesIntoRows(
            entries = entries,
            rowCount = 2,
            rowWeightUnits = 12
        )
        assertEquals(6, distributed.displayedBookCount)
        assertEquals(0, distributed.overflowBookCount)
        assertEquals(5, distributed.rows[0].size)
        assertEquals(3, distributed.rows[1].size)

        val arrangedRow0 = ShelfWidgetLayout.arrangeRowEntries(
            rowEntries = distributed.rows[0],
            rowIndex = 0,
            rowWeightUnits = 12,
            shelfSeed = 5L
        )
        assertTrue(arrangedRow0.any { it is ShelfRowItem.Bookend && it.style == ShelfBookendStyle.AMETHYST_GEODE })
        assertTrue(arrangedRow0.sumOf { it.weightUnits } <= 12)

        // Row ending on a bookend stays completely upright with no leaning book after it
        val endsWithBookend = listOf(
            PlacedShelfEntry.BookEntry(PlacedShelfBook(books[0], 0, 2)),
            PlacedShelfEntry.BookEntry(PlacedShelfBook(books[1], 1, 2)),
            PlacedShelfEntry.BookendEntry(ShelfBookendStyle.POTTED_PLANT, 4)
        )
        val arrangedEnding = ShelfWidgetLayout.arrangeRowEntries(
            rowEntries = endsWithBookend,
            rowIndex = 0,
            rowWeightUnits = 18,
            shelfSeed = 11L
        )
        assertEquals(3, arrangedEnding.size)
        assertTrue(arrangedEnding[0] is ShelfRowItem.UprightBook)
        assertTrue(arrangedEnding[1] is ShelfRowItem.UprightBook)
        assertTrue(arrangedEnding[2] is ShelfRowItem.Bookend)
    }

    @Test
    fun bookendStyles_groupAlternativesUnderOriginalStyle() {
        // Alternative styles must not appear as standalone base styles
        assertTrue(ShelfBookendStyle.baseStyles.none { it.isAlternative })
        assertTrue(ShelfBookendStyle.baseStyles.contains(ShelfBookendStyle.WORLD_GLOBE))
        assertTrue(!ShelfBookendStyle.baseStyles.contains(ShelfBookendStyle.DEATH_STAR_GLOBE))
        assertTrue(!ShelfBookendStyle.baseStyles.contains(ShelfBookendStyle.MANDRAKE))
        assertTrue(!ShelfBookendStyle.baseStyles.contains(ShelfBookendStyle.BARAD_DUR))
        assertTrue(!ShelfBookendStyle.baseStyles.contains(ShelfBookendStyle.ATREIDES_BULL))
        assertTrue(!ShelfBookendStyle.baseStyles.contains(ShelfBookendStyle.HOLLOW_KNIGHT))
        assertTrue(!ShelfBookendStyle.baseStyles.contains(ShelfBookendStyle.COLOSSEUM))
        assertTrue(!ShelfBookendStyle.baseStyles.contains(ShelfBookendStyle.CERBERUS_STATUE))
        assertTrue(!ShelfBookendStyle.baseStyles.contains(ShelfBookendStyle.HELLDIVER_HELMET))

        // World Globe owns Death Star Globe and Helldiver Helmet as alternative variants
        assertTrue(ShelfBookendStyle.WORLD_GLOBE.hasAlternatives())
        assertEquals(
            listOf(ShelfBookendStyle.DEATH_STAR_GLOBE, ShelfBookendStyle.HELLDIVER_HELMET),
            ShelfBookendStyle.WORLD_GLOBE.alternatives()
        )
        assertEquals(ShelfBookendStyle.WORLD_GLOBE, ShelfBookendStyle.DEATH_STAR_GLOBE.baseStyle)
        assertEquals(ShelfBookendStyle.WORLD_GLOBE, ShelfBookendStyle.HELLDIVER_HELMET.baseStyle)
        assertTrue(ShelfBookendStyle.DEATH_STAR_GLOBE.isAlternative)
        assertTrue(ShelfBookendStyle.HELLDIVER_HELMET.isAlternative)
        assertEquals(ShelfBookendStyle.DEATH_STAR_GLOBE, ShelfBookendStyle.WORLD_GLOBE.nextVariant())
        assertEquals(ShelfBookendStyle.HELLDIVER_HELMET, ShelfBookendStyle.DEATH_STAR_GLOBE.nextVariant())
        assertEquals(ShelfBookendStyle.WORLD_GLOBE, ShelfBookendStyle.HELLDIVER_HELMET.nextVariant())

        // Potted Plant owns Mandrake as its alternative variant
        assertTrue(ShelfBookendStyle.POTTED_PLANT.hasAlternatives())
        assertEquals(listOf(ShelfBookendStyle.MANDRAKE), ShelfBookendStyle.POTTED_PLANT.alternatives())
        assertEquals(ShelfBookendStyle.POTTED_PLANT, ShelfBookendStyle.MANDRAKE.baseStyle)
        assertTrue(ShelfBookendStyle.MANDRAKE.isAlternative)
        assertEquals(ShelfBookendStyle.MANDRAKE, ShelfBookendStyle.POTTED_PLANT.nextVariant())
        assertEquals(ShelfBookendStyle.POTTED_PLANT, ShelfBookendStyle.MANDRAKE.nextVariant())

        // Antique Column owns Barad-dûr, Atreides Bull and Hollow Knight as alternative variants
        assertTrue(ShelfBookendStyle.ANTIQUE_COLUMN.hasAlternatives())
        assertEquals(
            listOf(
                ShelfBookendStyle.BARAD_DUR,
                ShelfBookendStyle.ATREIDES_BULL,
                ShelfBookendStyle.HOLLOW_KNIGHT
            ),
            ShelfBookendStyle.ANTIQUE_COLUMN.alternatives()
        )
        assertEquals(ShelfBookendStyle.ANTIQUE_COLUMN, ShelfBookendStyle.BARAD_DUR.baseStyle)
        assertEquals(ShelfBookendStyle.ANTIQUE_COLUMN, ShelfBookendStyle.ATREIDES_BULL.baseStyle)
        assertEquals(ShelfBookendStyle.ANTIQUE_COLUMN, ShelfBookendStyle.HOLLOW_KNIGHT.baseStyle)
        assertEquals(ShelfBookendStyle.BARAD_DUR, ShelfBookendStyle.ANTIQUE_COLUMN.nextVariant())
        assertEquals(ShelfBookendStyle.ATREIDES_BULL, ShelfBookendStyle.BARAD_DUR.nextVariant())
        assertEquals(ShelfBookendStyle.HOLLOW_KNIGHT, ShelfBookendStyle.ATREIDES_BULL.nextVariant())
        assertEquals(ShelfBookendStyle.ANTIQUE_COLUMN, ShelfBookendStyle.HOLLOW_KNIGHT.nextVariant())

        // Amethyst Geode owns Colosseum and Cerberus Statue as alternative variants
        assertTrue(ShelfBookendStyle.AMETHYST_GEODE.hasAlternatives())
        assertEquals(
            listOf(ShelfBookendStyle.COLOSSEUM, ShelfBookendStyle.CERBERUS_STATUE),
            ShelfBookendStyle.AMETHYST_GEODE.alternatives()
        )
        assertEquals(ShelfBookendStyle.AMETHYST_GEODE, ShelfBookendStyle.COLOSSEUM.baseStyle)
        assertEquals(ShelfBookendStyle.AMETHYST_GEODE, ShelfBookendStyle.CERBERUS_STATUE.baseStyle)
        assertTrue(ShelfBookendStyle.COLOSSEUM.isAlternative)
        assertTrue(ShelfBookendStyle.CERBERUS_STATUE.isAlternative)
        assertEquals(ShelfBookendStyle.COLOSSEUM, ShelfBookendStyle.AMETHYST_GEODE.nextVariant())
        assertEquals(ShelfBookendStyle.CERBERUS_STATUE, ShelfBookendStyle.COLOSSEUM.nextVariant())
        assertEquals(ShelfBookendStyle.AMETHYST_GEODE, ShelfBookendStyle.CERBERUS_STATUE.nextVariant())
    }

    @Test
    fun frontFacingBooks_useFrontWeightAndStayUpright() {
        val books = listOf(
            Book(id = 1L, title = "Dune", pageCount = 150),
            Book(id = 2L, title = "Hyperion", pageCount = 150),
            Book(id = 3L, title = "Fondation", pageCount = 150)
        )
        val distributed = ShelfWidgetLayout.distributeEntriesIntoRows(
            entries = books.map { ShelfInputItem.BookItem(it) },
            rowCount = 1,
            rowWeightUnits = 28,
            frontFacingBookIds = setOf(2L, 3L)
        )
        val placed = distributed.rows.first().filterIsInstance<PlacedShelfEntry.BookEntry>().map { it.placed }
        assertEquals(3, placed.size)
        assertEquals(1, placed[0].weightUnits)
        assertEquals(ShelfWidgetLayout.FRONT_FACING_WEIGHT_UNITS, placed[1].weightUnits)
        assertEquals(ShelfWidgetLayout.FRONT_FACING_WEIGHT_UNITS, placed[2].weightUnits)
        assertTrue(!placed[0].isFrontFacing)
        assertTrue(placed[1].isFrontFacing)
        assertTrue(placed[2].isFrontFacing)

        val arranged = ShelfWidgetLayout.arrangeRowItems(
            rowBooks = placed,
            rowIndex = 0,
            rowWeightUnits = 28
        )
        assertTrue(arranged.all { it is ShelfRowItem.UprightBook })
    }
}
