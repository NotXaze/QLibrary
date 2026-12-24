package com.example.qlibrary.widget

import com.example.qlibrary.data.local.entity.Book

/**
 * Available decorative bookends that can be inserted between books or collections on a shelf widget.
 */
enum class ShelfBookendStyle(
    val label: String,
    val shortLabel: String,
    val weightUnits: Int,
    val variantOf: ShelfBookendStyle? = null
) {
    POTTED_PLANT(
        label = "Plante en pot",
        shortLabel = "Plante",
        weightUnits = 4
    ),
    MANDRAKE(
        label = "Mandragore",
        shortLabel = "Mandragore",
        weightUnits = 4,
        variantOf = POTTED_PLANT
    ),
    ANTIQUE_COLUMN(
        label = "Colonne antique",
        shortLabel = "Colonne",
        weightUnits = 4
    ),
    BARAD_DUR(
        label = "Barad-dûr",
        shortLabel = "Barad-dûr",
        weightUnits = 4,
        variantOf = ANTIQUE_COLUMN
    ),
    ATREIDES_BULL(
        label = "Taureau de Salusa",
        shortLabel = "Atréides",
        weightUnits = 5,
        variantOf = ANTIQUE_COLUMN
    ),
    HOLLOW_KNIGHT(
        label = "Statuette Hollow Knight",
        shortLabel = "Hollow Knight",
        weightUnits = 4,
        variantOf = ANTIQUE_COLUMN
    ),
    AMETHYST_GEODE(
        label = "Géode d'améthyste",
        shortLabel = "Géode",
        weightUnits = 4
    ),
    COLOSSEUM(
        label = "Colisée de Rome",
        shortLabel = "Colisée",
        weightUnits = 6,
        variantOf = AMETHYST_GEODE
    ),
    CERBERUS_STATUE(
        label = "Statuette de Cerbère",
        shortLabel = "Cerbère",
        weightUnits = 5,
        variantOf = AMETHYST_GEODE
    ),
    WORLD_GLOBE(
        label = "Globe terrestre",
        shortLabel = "Globe",
        weightUnits = 5
    ),
    DEATH_STAR_GLOBE(
        label = "Globe Étoile Noire",
        shortLabel = "Étoile Noire",
        weightUnits = 5,
        variantOf = WORLD_GLOBE
    ),
    HELLDIVER_HELMET(
        label = "Casque Helldiver",
        shortLabel = "Helldiver",
        weightUnits = 5,
        variantOf = WORLD_GLOBE
    );

    val baseStyle: ShelfBookendStyle
        get() = variantOf ?: this

    val isAlternative: Boolean
        get() = variantOf != null

    val isGlobeVariant: Boolean
        get() = variantOf == WORLD_GLOBE

    fun alternatives(): List<ShelfBookendStyle> {
        val root = baseStyle
        return entries.filter { it.variantOf == root }
    }

    fun family(): List<ShelfBookendStyle> {
        val root = baseStyle
        return listOf(root) + entries.filter { it.variantOf == root }
    }

    fun hasAlternatives(): Boolean = alternatives().isNotEmpty()

    fun nextVariant(): ShelfBookendStyle {
        val group = family()
        if (group.size <= 1) return this
        val currentIndex = group.indexOf(this).coerceAtLeast(0)
        return group[(currentIndex + 1) % group.size]
    }

    companion object {
        val baseStyles: List<ShelfBookendStyle>
            get() = entries.filter { !it.isAlternative }

        fun fromName(name: String?): ShelfBookendStyle? {
            if (name.isNullOrBlank()) return null
            return entries.firstOrNull { it.name.equals(name.trim(), ignoreCase = true) }
        }
    }
}

/**
 * Persisted placement of a bookend on a shelf widget.
 * [anchorBookId] is the id of the book immediately preceding this bookend,
 * or [ANCHOR_START] (-1L) when placed before the first book.
 */
data class WidgetBookendPlacement(
    val anchorBookId: Long,
    val style: ShelfBookendStyle
) {
    companion object {
        const val ANCHOR_START = -1L
    }
}

/**
 * Serialization & reconciliation helpers for widget bookends and custom virtual-shelf book order.
 * Pure JVM (no Android framework dependencies) so it can be unit-tested directly.
 */
object WidgetBookendCodec {

    fun encodePlacements(placements: List<WidgetBookendPlacement>): String {
        if (placements.isEmpty()) return ""
        return placements.joinToString(separator = ";") { "${it.anchorBookId}:${it.style.name}" }
    }

    fun decodePlacements(raw: String?): List<WidgetBookendPlacement> {
        if (raw.isNullOrBlank()) return emptyList()
        return raw.split(';')
            .mapNotNull { token ->
                val parts = token.split(':')
                if (parts.size != 2) return@mapNotNull null
                val anchorId = parts[0].trim().toLongOrNull() ?: return@mapNotNull null
                val style = ShelfBookendStyle.fromName(parts[1]) ?: return@mapNotNull null
                WidgetBookendPlacement(anchorBookId = anchorId, style = style)
            }
    }

    fun encodeBookOrder(bookIds: List<Long>): String {
        if (bookIds.isEmpty()) return ""
        return bookIds.joinToString(separator = ",")
    }

    fun decodeBookOrder(raw: String?): List<Long> {
        if (raw.isNullOrBlank()) return emptyList()
        return raw.split(',').mapNotNull { it.trim().toLongOrNull() }
    }

    /**
     * Applies a persisted custom order (used for virtual shelves such as "Pile à lire")
     * onto live books, preserving newly added books at the end and dropping removed ones.
     */
    fun applyCustomBookOrder(books: List<Book>, customOrderIds: List<Long>): List<Book> {
        if (customOrderIds.isEmpty() || books.size <= 1) return books
        val byId = books.associateBy { it.id }
        val result = ArrayList<Book>(books.size)
        val seen = HashSet<Long>(books.size)
        for (id in customOrderIds) {
            val match = byId[id]
            if (match != null && seen.add(id)) {
                result.add(match)
            }
        }
        for (book in books) {
            if (seen.add(book.id)) {
                result.add(book)
            }
        }
        return result
    }

    /**
     * Interleaves [books] and [placements] into an ordered flat sequence of [ShelfInputItem].
     * Bookends whose anchor book is no longer present on the shelf are ignored cleanly.
     */
    fun mergeBooksAndBookends(
        books: List<Book>,
        placements: List<WidgetBookendPlacement>
    ): List<ShelfInputItem> {
        if (placements.isEmpty()) {
            return books.map { ShelfInputItem.BookItem(it) }
        }
        val groupedByAnchor = placements.groupBy { it.anchorBookId }
        val result = ArrayList<ShelfInputItem>(books.size + placements.size)

        groupedByAnchor[WidgetBookendPlacement.ANCHOR_START]?.forEach { placement ->
            result.add(ShelfInputItem.BookendItem(placement.style))
        }
        for (book in books) {
            result.add(ShelfInputItem.BookItem(book))
            groupedByAnchor[book.id]?.forEach { placement ->
                result.add(ShelfInputItem.BookendItem(placement.style))
            }
        }
        return result
    }

    /**
     * Extracts persisted [WidgetBookendPlacement]s from a flat ordered sequence of [ShelfInputItem].
     */
    fun extractPlacements(items: List<ShelfInputItem>): List<WidgetBookendPlacement> {
        val placements = mutableListOf<WidgetBookendPlacement>()
        var lastBookId = WidgetBookendPlacement.ANCHOR_START
        for (item in items) {
            when (item) {
                is ShelfInputItem.BookItem -> lastBookId = item.book.id
                is ShelfInputItem.BookendItem -> placements.add(
                    WidgetBookendPlacement(anchorBookId = lastBookId, style = item.style)
                )
            }
        }
        return placements
    }

    /**
     * Automatically inserts bookends between consecutive books belonging to different collections
     * (falling back to series grouping when collectionId is null).
     * If [styles] has multiple entries, cycles through them cleanly.
     */
    fun autoInsertBetweenCollections(
        books: List<Book>,
        styles: List<ShelfBookendStyle>
    ): List<ShelfInputItem> {
        if (books.isEmpty()) return emptyList()
        val palette = styles.ifEmpty { listOf(ShelfBookendStyle.POTTED_PLANT) }
        val result = mutableListOf<ShelfInputItem>()
        var styleIndex = 0
        var prevGroupKey: String? = null

        for ((index, book) in books.withIndex()) {
            val groupKey = groupKeyFor(book)
            if (index > 0 && groupKey != prevGroupKey) {
                result.add(ShelfInputItem.BookendItem(palette[styleIndex % palette.size]))
                styleIndex++
            }
            result.add(ShelfInputItem.BookItem(book))
            prevGroupKey = groupKey
        }
        return result
    }

    private fun groupKeyFor(book: Book): String = when {
        book.collectionId != null -> "col:${book.collectionId}"
        !book.seriesName.isNullOrBlank() -> "ser:${book.seriesName.trim().lowercase()}"
        else -> "none"
    }
}
