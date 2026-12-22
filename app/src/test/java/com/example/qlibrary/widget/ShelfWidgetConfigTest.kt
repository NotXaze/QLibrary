package com.example.qlibrary.widget

import com.example.qlibrary.data.local.entity.Book
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ShelfWidgetConfigTest {

    @Test
    fun shelfWidgetConfig_defaultsToStandardModeAndGatesAdvancedFields() {
        val defaultConfig = ShelfWidgetConfig()
        assertFalse(defaultConfig.advancedMode)
        assertTrue(defaultConfig.effectiveBookends.isEmpty())
        assertTrue(defaultConfig.effectiveCustomBookOrder.isEmpty())

        val bookends = listOf(WidgetBookendPlacement(10L, ShelfBookendStyle.POTTED_PLANT))
        val customOrder = listOf(3L, 1L, 2L)

        // Defense-in-depth: standard mode ignores persisted bookends & custom order
        val standardConfig = ShelfWidgetConfig(
            shelfId = ShelfWidgetPreferences.TO_READ_SHELF_ID,
            advancedMode = false,
            bookends = bookends,
            customBookOrder = customOrder
        )
        assertTrue(standardConfig.effectiveBookends.isEmpty())
        assertTrue(standardConfig.effectiveCustomBookOrder.isEmpty())

        // Advanced mode exposes both
        val advancedConfig = standardConfig.copy(advancedMode = true)
        assertEquals(bookends, advancedConfig.effectiveBookends)
        assertEquals(customOrder, advancedConfig.effectiveCustomBookOrder)
    }

    @Test
    fun widgetBitmapBudget_handlesBoundaryInputsAndEstimatesFloorClamping() {
        assertEquals(0L, WidgetBitmapBudget.effectiveBudgetBytes(0L, 1080, 2400))
        assertEquals(-5L, WidgetBitmapBudget.effectiveBudgetBytes(-5L, 1080, 2400))

        val clampedMax = WidgetBitmapBudget.capAspectPreserving(
            widthPx = 500,
            heightPx = 300,
            maxWidthPx = 10,
            maxHeightPx = 10,
            minWidthPx = 50,
            minHeightPx = 40
        )
        assertEquals(50, clampedMax.widthPx)
        assertEquals(40, clampedMax.heightPx)

        assertEquals(1f, WidgetBitmapBudget.computeScaleFactor(emptyList(), 1_000_000L), 0.0001f)
        val tinyBudgetScale = WidgetBitmapBudget.computeScaleFactor(
            plannedBitmaps = listOf(BitmapSizePx(1000, 1000)),
            maxTotalBytes = 100L,
            minScale = 0.01f // clamped to 0.05f
        )
        assertEquals(0.05f, tinyBudgetScale, 0.0001f)

        val bitmaps = listOf(BitmapSizePx(20, 20), BitmapSizePx(100, 50))
        val estimated = WidgetBitmapBudget.estimateScaledBytes(
            plannedBitmaps = bitmaps,
            scale = 0.5f,
            minWidthPx = 16,
            minHeightPx = 14
        )
        // First: max(10, 16) * max(10, 14) * 4 = 16 * 14 * 4 = 896
        // Second: max(50, 16) * max(25, 14) * 4 = 50 * 25 * 4 = 5000
        assertEquals(5896L, estimated)
    }

    @Test
    fun shelfWidgetLayout_handlesNegativeAndMinValueSeedsSafely() {
        val rowBooks = List(4) { i ->
            PlacedShelfBook(Book(id = i.toLong() + 1, title = "Livre $i", pageCount = 300), i, 2)
        }
        val seeds = listOf(Long.MIN_VALUE, -999_999L, -1L, 0L, Long.MAX_VALUE)
        for (seed in seeds) {
            val arranged = ShelfWidgetLayout.arrangeRowItems(
                rowBooks = rowBooks,
                rowIndex = 1,
                rowWeightUnits = 11,
                shelfSeed = seed
            )
            assertTrue(arranged.sumOf { it.weightUnits } <= 11)
            val leaning = arranged.filterIsInstance<ShelfRowItem.LeaningBook>()
            for (item in leaning) {
                assertTrue(
                    "Expected tilt in 8.5..13.5 for seed=$seed, got ${item.tiltDegrees}",
                    item.tiltDegrees in 8.5f..13.5f
                )
            }
        }
    }

    @Test
    fun mergeExtractedSpineColors_replacesNullAndBlankValuesOnly() {
        val blankBoth = Book(id = 1L, title = "A", spinePrimaryColor = "", spineSecondaryColor = "   ")
        val mergedBlank = mergeExtractedSpineColors(blankBoth, "#112233", "#DDEEFF")
        assertEquals("#112233", mergedBlank.spinePrimaryColor)
        assertEquals("#DDEEFF", mergedBlank.spineSecondaryColor)

        val partial = Book(id = 2L, title = "B", spinePrimaryColor = "#AA0000", spineSecondaryColor = null)
        val mergedPartial = mergeExtractedSpineColors(partial, "#112233", "#DDEEFF")
        assertEquals("#AA0000", mergedPartial.spinePrimaryColor)
        assertEquals("#DDEEFF", mergedPartial.spineSecondaryColor)

        val complete = Book(id = 3L, title = "C", spinePrimaryColor = "#AA0000", spineSecondaryColor = "#FFFFFF")
        val mergedComplete = mergeExtractedSpineColors(complete, "#112233", "#DDEEFF")
        assertEquals(complete, mergedComplete)
    }

    @Test
    fun reconcileConfigItems_preservesBookendsAndOrderWhileRefreshingMetadata() {
        val b1 = Book(id = 1L, title = "Dune", spinePrimaryColor = null)
        val b2 = Book(id = 2L, title = "Fondation", spinePrimaryColor = "#223344")
        val b3 = Book(id = 3L, title = "Hypérion")
        val existing = listOf(
            ConfigShelfItem.BookRow(b2),
            ConfigShelfItem.BookendRow(uid = 42L, style = ShelfBookendStyle.WORLD_GLOBE),
            ConfigShelfItem.BookRow(b1),
            ConfigShelfItem.BookRow(b3)
        )

        val b1Hydrated = b1.copy(spinePrimaryColor = "#C8A464", spineSecondaryColor = "#1E1B18")
        val b4Added = Book(id = 4L, title = "Le Cycle d'Ender")
        // b3 removed, b1 hydrated, b4 added
        val reconciled = reconcileConfigItems(existing, listOf(b1Hydrated, b2, b4Added))

        assertEquals(4, reconciled.size)
        assertEquals(ConfigShelfItem.BookRow(b2), reconciled[0])
        assertEquals(ConfigShelfItem.BookendRow(uid = 42L, style = ShelfBookendStyle.WORLD_GLOBE), reconciled[1])
        assertEquals(ConfigShelfItem.BookRow(b1Hydrated), reconciled[2])
        assertEquals(ConfigShelfItem.BookRow(b4Added), reconciled[3])
    }
}
