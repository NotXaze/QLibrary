package com.example.qlibrary.widget

import com.example.qlibrary.data.local.entity.Book
import kotlin.math.ceil
import kotlin.math.roundToInt

data class PlacedShelfBook(
    val book: Book,
    val globalIndex: Int,
    val weightUnits: Int,
    val isFrontFacing: Boolean = false
)

/**
 * Input sequence item for a shelf widget row layout (either a book or a decorative bookend).
 */
sealed class ShelfInputItem {
    data class BookItem(val book: Book) : ShelfInputItem()
    data class BookendItem(val style: ShelfBookendStyle) : ShelfInputItem()
}

/**
 * Row-placed entry before final leaning / stacking arrangement.
 */
sealed class PlacedShelfEntry {
    abstract val weightUnits: Int

    data class BookEntry(val placed: PlacedShelfBook) : PlacedShelfEntry() {
        override val weightUnits: Int get() = placed.weightUnits
    }

    data class BookendEntry(
        val style: ShelfBookendStyle,
        override val weightUnits: Int = style.weightUnits
    ) : PlacedShelfEntry()
}

data class DistributedShelf(
    val rows: List<List<PlacedShelfBook>>,
    val displayedCount: Int,
    val overflowCount: Int
)

data class DistributedShelfEntries(
    val rows: List<List<PlacedShelfEntry>>,
    val displayedBookCount: Int,
    val overflowBookCount: Int
)

/**
 * Visual arrangement item inside a single shelf row.
 * Sum of [weightUnits] across all items in a row never exceeds the row's capacity.
 */
sealed class ShelfRowItem {
    abstract val weightUnits: Int

    data class UprightBook(
        val placed: PlacedShelfBook
    ) : ShelfRowItem() {
        override val weightUnits: Int get() = placed.weightUnits
    }

    data class LeaningBook(
        val placed: PlacedShelfBook,
        override val weightUnits: Int,
        val tiltDegrees: Float
    ) : ShelfRowItem()

    /**
     * 2 or 3 books laid horizontally on top of one another at the end of a row.
     * [books] is ordered from bottom-most (resting on the plank) to top-most.
     */
    data class HorizontalStack(
        val books: List<PlacedShelfBook>,
        override val weightUnits: Int
    ) : ShelfRowItem()

    /**
     * Decorative bookend standing flush on the shelf plank.
     */
    data class Bookend(
        val style: ShelfBookendStyle,
        override val weightUnits: Int
    ) : ShelfRowItem()
}

/**
 * Pure JVM layout calculations for the responsive multi-row Shelf Widget.
 */
object ShelfWidgetLayout {
    const val MAX_ROWS = 4
    /**
     * Fixed height of every shelf row (spine slot + plank). Never depends on widget height.
     * Keep in sync with @dimen/widget_shelf_row_height.
     */
    const val ROW_HEIGHT_DP = 90

    /** Keep in sync with @dimen/widget_shelf_plank_height. */
    const val PLANK_HEIGHT_DP = 14

    /** Keep in sync with @dimen/widget_shelf_spine_slot_height. */
    const val SPINE_SLOT_HEIGHT_DP = ROW_HEIGHT_DP - PLANK_HEIGHT_DP

    /** widget_shelf.xml root padding 4+4 and content padding 8+8. */
    const val VERTICAL_CHROME_DP = 24

    /** Header 32dp + 4dp marginBottom in widget_shelf.xml. */
    const val HEADER_RESERVATION_DP = 36
    const val FRONT_FACING_WEIGHT_UNITS = 5
    private const val PAGES_PER_UNIT = 150f
    private const val DEFAULT_PAGE_COUNT = 250
    private const val TARGET_UNIT_DP = 10.5f

    private const val LEAN_EXTRA_UNITS = 2
    private const val MAX_LEANING_BOOK_WEIGHT = 6
    private const val MAX_STACK_BOOK_THICKNESS = 5
    private const val MIN_STACK_WEIGHT_UNITS = 6
    private const val MAX_STACK_WEIGHT_UNITS = 16

    fun calculateRowCount(minHeightDp: Int, showHeader: Boolean): Int {
        val headerReservationDp = if (showHeader) HEADER_RESERVATION_DP else 0
        val availableDp = (minHeightDp - VERTICAL_CHROME_DP - headerReservationDp).coerceAtLeast(0)
        return (availableDp / ROW_HEIGHT_DP).coerceIn(1, MAX_ROWS)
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

    fun distributeEntriesIntoRows(
        entries: List<ShelfInputItem>,
        rowCount: Int,
        rowWeightUnits: Int,
        frontFacingBookIds: Set<Long> = emptySet()
    ): DistributedShelfEntries {
        val safeRowCount = rowCount.coerceIn(1, MAX_ROWS)
        val safeRowUnits = rowWeightUnits.coerceAtLeast(1)
        val rows = List(safeRowCount) { mutableListOf<PlacedShelfEntry>() }
        val totalBookCount = entries.count { it is ShelfInputItem.BookItem }

        var currentRow = 0
        var usedUnits = 0
        var bookGlobalIndex = 0
        var displayedBooks = 0

        for (entry in entries) {
            val isFrontFacing = entry is ShelfInputItem.BookItem && entry.book.id in frontFacingBookIds
            val weight = when (entry) {
                is ShelfInputItem.BookItem -> {
                    val rawWeight = if (isFrontFacing) FRONT_FACING_WEIGHT_UNITS else spineWeightUnits(entry.book.pageCount)
                    rawWeight.coerceAtMost(safeRowUnits)
                }
                is ShelfInputItem.BookendItem -> entry.style.weightUnits.coerceAtMost(safeRowUnits)
            }
            if (usedUnits + weight > safeRowUnits) {
                currentRow++
                usedUnits = 0
            }
            if (currentRow >= safeRowCount) {
                break
            }
            when (entry) {
                is ShelfInputItem.BookItem -> {
                    rows[currentRow].add(
                        PlacedShelfEntry.BookEntry(
                            PlacedShelfBook(
                                book = entry.book,
                                globalIndex = bookGlobalIndex,
                                weightUnits = weight,
                                isFrontFacing = isFrontFacing
                            )
                        )
                    )
                    bookGlobalIndex++
                    displayedBooks++
                }
                is ShelfInputItem.BookendItem -> {
                    rows[currentRow].add(
                        PlacedShelfEntry.BookendEntry(
                            style = entry.style,
                            weightUnits = weight
                        )
                    )
                }
            }
            usedUnits += weight
        }

        return DistributedShelfEntries(
            rows = rows,
            displayedBookCount = displayedBooks,
            overflowBookCount = (totalBookCount - displayedBooks).coerceAtLeast(0)
        )
    }

    fun arrangeRowEntries(
        rowEntries: List<PlacedShelfEntry>,
        rowIndex: Int,
        rowWeightUnits: Int,
        shelfSeed: Long = 0L,
        spineSlotHeightDp: Int = 96,
        unitWidthDp: Float = TARGET_UNIT_DP
    ): List<ShelfRowItem> {
        if (rowEntries.isEmpty()) return emptyList()
        val lastBookendIndex = rowEntries.indexOfLast { it is PlacedShelfEntry.BookendEntry }
        if (lastBookendIndex == -1) {
            val books = rowEntries.filterIsInstance<PlacedShelfEntry.BookEntry>().map { it.placed }
            return arrangeRowItems(
                rowBooks = books,
                rowIndex = rowIndex,
                rowWeightUnits = rowWeightUnits,
                shelfSeed = shelfSeed,
                spineSlotHeightDp = spineSlotHeightDp,
                unitWidthDp = unitWidthDp
            )
        }

        val prefixItems = rowEntries.take(lastBookendIndex + 1).map { entry ->
            when (entry) {
                is PlacedShelfEntry.BookEntry -> ShelfRowItem.UprightBook(entry.placed)
                is PlacedShelfEntry.BookendEntry -> ShelfRowItem.Bookend(entry.style, entry.weightUnits)
            }
        }
        val trailingBooks = rowEntries.drop(lastBookendIndex + 1)
            .filterIsInstance<PlacedShelfEntry.BookEntry>()
            .map { it.placed }

        if (trailingBooks.size < 2) {
            return prefixItems + trailingBooks.map { ShelfRowItem.UprightBook(it) }
        }

        val prefixUnits = prefixItems.sumOf { it.weightUnits }
        val remainingUnits = (rowWeightUnits - prefixUnits).coerceAtLeast(1)
        val arrangedTail = arrangeRowItems(
            rowBooks = trailingBooks,
            rowIndex = rowIndex,
            rowWeightUnits = remainingUnits,
            shelfSeed = shelfSeed,
            spineSlotHeightDp = spineSlotHeightDp,
            unitWidthDp = unitWidthDp
        )
        return prefixItems + arrangedTail
    }

    /**
     * Fixed dp thickness for a horizontal book matching the painted width of an upright
     * spine with the same [weightUnits] (~10dp per unit after side gaps, matching widget_hbar_h1..h5.xml).
     */
    fun horizontalBookHeightDp(weightUnits: Int): Int =
        weightUnits.coerceIn(1, MAX_STACK_BOOK_THICKNESS) * 10

    /**
     * Horizontal weight units needed for a stack container so books lying flat keep the exact
     * same length as upright books standing in a [spineSlotHeightDp]-tall row.
     */
    fun requiredStackWeightUnits(
        spineSlotHeightDp: Int,
        unitWidthDp: Float = TARGET_UNIT_DP
    ): Int {
        val safeUnitDp = unitWidthDp.coerceAtLeast(6f)
        // Standing books reach up to 0.91 * spineSlotHeightDp; allow 4dp container padding + subtle stagger
        val neededWidthDp = spineSlotHeightDp.coerceAtLeast(48) * 0.95f + 4f
        return ceil(neededWidthDp / safeUnitDp).toInt().coerceIn(MIN_STACK_WEIGHT_UNITS, MAX_STACK_WEIGHT_UNITS)
    }

    fun arrangeRowItems(
        rowBooks: List<PlacedShelfBook>,
        rowIndex: Int,
        rowWeightUnits: Int,
        shelfSeed: Long = 0L,
        spineSlotHeightDp: Int = 96,
        unitWidthDp: Float = TARGET_UNIT_DP
    ): List<ShelfRowItem> {
        if (rowBooks.isEmpty()) return emptyList()
        val safeRowUnits = rowWeightUnits.coerceAtLeast(1)
        val maxStackHeightDp = (spineSlotHeightDp.coerceAtLeast(48) * 0.80f).roundToInt()
        val stackWeightUnits = requiredStackWeightUnits(spineSlotHeightDp, unitWidthDp)
        val usedUnits = rowBooks.sumOf { it.weightUnits }
        val freeUnits = (safeRowUnits - usedUnits).coerceAtLeast(0)

        if (rowBooks.size < 2 || freeUnits < LEAN_EXTRA_UNITS) {
            return rowBooks.map { ShelfRowItem.UprightBook(it) }
        }

        val rawHash = (shelfSeed * 31L) +
            (rowIndex.toLong() * 97L) +
            (rowBooks.first().book.id * 17L) +
            (rowBooks.last().book.id * 53L) +
            (rowBooks.size.toLong() * 13L)
        val absHash = (rawHash xor (rawHash ushr 16)) and Long.MAX_VALUE

        val lastBook = rowBooks.last()
        val canLean = !lastBook.isFrontFacing && lastBook.weightUnits <= MAX_LEANING_BOOK_WEIGHT && freeUnits >= LEAN_EXTRA_UNITS

        // Try 3-book stack first when eligible, falling back to 2-book stack if too tall for the row
        val preferThree = rowBooks.size >= 5 && (absHash % 3L == 0L || freeUnits >= 9)
        val candidateSizes = if (preferThree) listOf(3, 2) else listOf(2)
        var chosenStack: Pair<List<PlacedShelfBook>, List<PlacedShelfBook>>? = null
        if (rowBooks.size >= 3 && freeUnits >= 4) {
            for (count in candidateSizes) {
                if (rowBooks.size <= count) continue
                val stacked = rowBooks.takeLast(count)
                val upright = rowBooks.dropLast(count)
                val totalHeightDp = stacked.sumOf { horizontalBookHeightDp(it.weightUnits) }
                val allReasonableThickness = stacked.all { !it.isFrontFacing && it.weightUnits <= MAX_STACK_BOOK_THICKNESS }
                val uprightUsed = upright.sumOf { it.weightUnits }
                val availableForStack = safeRowUnits - uprightUsed
                if (allReasonableThickness &&
                    totalHeightDp <= maxStackHeightDp &&
                    availableForStack >= stackWeightUnits
                ) {
                    chosenStack = upright to stacked
                    break
                }
            }
        }

        val stackPair = chosenStack
        if (stackPair != null && (freeUnits >= 8 || !canLean || (absHash % 2L == 0L))) {
            val (uprightForStack, stackedBooks) = stackPair
            return uprightForStack.map { ShelfRowItem.UprightBook(it) } +
                ShelfRowItem.HorizontalStack(
                    books = stackedBooks,
                    weightUnits = stackWeightUnits
                )
        }

        if (canLean) {
            val tiltDegrees = 8.5f + ((absHash % 11L) * 0.5f)
            return rowBooks.dropLast(1).map { ShelfRowItem.UprightBook(it) } +
                ShelfRowItem.LeaningBook(
                    placed = lastBook,
                    weightUnits = lastBook.weightUnits + LEAN_EXTRA_UNITS,
                    tiltDegrees = tiltDegrees
                )
        }

        return rowBooks.map { ShelfRowItem.UprightBook(it) }
    }

    fun formatCountBadge(totalBooks: Int, overflowCount: Int): String {
        val base = "$totalBooks livre${if (totalBooks > 1) "s" else ""}"
        return if (overflowCount > 0) "$base · +$overflowCount" else base
    }
}
