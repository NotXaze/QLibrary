package com.example.qlibrary.util

import com.example.qlibrary.data.local.entity.Book
import com.example.qlibrary.data.local.entity.ReadingStatus
import com.example.qlibrary.data.local.relation.BookWithShelves

data class ParsedBookRow(
    val book: Book,
    val collectionName: String? = null,
    val shelfNames: List<String> = emptyList()
)

data class CsvParseResult(
    val rows: List<ParsedBookRow>,
    val invalidRowCount: Int
)

data class CsvImportResult(
    val importedCount: Int,
    val skippedDuplicatesCount: Int,
    val invalidRowsCount: Int
)

object CsvHelper {

    val HEADERS: List<String> = listOf(
        "isbn13",
        "isbn10",
        "title",
        "subtitle",
        "authors",
        "publisher",
        "publishedDate",
        "description",
        "coverUrl",
        "pageCount",
        "currentPage",
        "readingStatus",
        "seriesName",
        "seriesVolume",
        "userRating",
        "userNotes",
        "startDate",
        "finishDate",
        "addedAt",
        "spinePrimaryColor",
        "spineSecondaryColor",
        "spineStyle",
        "collection",
        "shelves"
    )

    private const val MULTI_VALUE_SEPARATOR = "|"
    private val NON_ISBN_REGEX = Regex("[^0-9X]")

    fun exportToCsv(
        books: List<BookWithShelves>,
        collectionNamesById: Map<Long, String>
    ): String {
        val sb = StringBuilder()
        // UTF-8 BOM for better compatibility with Excel when displaying accents
        sb.append('\uFEFF')
        sb.append(HEADERS.joinToString(",") { escapeCsvField(it) })
        sb.append("\r\n")

        for (item in books) {
            val book = item.book
            val collectionName = book.collectionId?.let { collectionNamesById[it] }.orEmpty()
            val shelvesText = item.shelves.joinToString(MULTI_VALUE_SEPARATOR) { it.name }
            val authorsText = book.authors.joinToString(MULTI_VALUE_SEPARATOR)

            val row = listOf(
                book.isbn13.orEmpty(),
                book.isbn10.orEmpty(),
                book.title,
                book.subtitle.orEmpty(),
                authorsText,
                book.publisher.orEmpty(),
                book.publishedDate.orEmpty(),
                book.description.orEmpty(),
                book.coverUrl.orEmpty(),
                book.pageCount.toString(),
                book.currentPage.toString(),
                book.readingStatus.name,
                book.seriesName.orEmpty(),
                book.seriesVolume?.toString().orEmpty(),
                book.userRating.toString(),
                book.userNotes.orEmpty(),
                book.startDate?.toString().orEmpty(),
                book.finishDate?.toString().orEmpty(),
                book.addedAt.toString(),
                book.spinePrimaryColor.orEmpty(),
                book.spineSecondaryColor.orEmpty(),
                book.spineStyle.orEmpty(),
                collectionName,
                shelvesText
            )

            sb.append(row.joinToString(",") { escapeCsvField(it) })
            sb.append("\r\n")
        }

        return sb.toString()
    }

    fun parseCsv(rawContent: String): CsvParseResult {
        val content = rawContent.removePrefix("\uFEFF")
        if (content.isBlank()) {
            return CsvParseResult(emptyList(), 0)
        }

        val delimiter = detectDelimiter(content)
        val records = parseRfc4180(content, delimiter)
            .filter { row -> row.any { it.isNotBlank() } }

        if (records.size < 2) {
            return CsvParseResult(emptyList(), 0)
        }

        val headerMap = mutableMapOf<String, Int>()
        records.first().forEachIndexed { index, rawHeader ->
            val normalized = normalizeHeader(rawHeader)
            if (normalized.isNotEmpty() && normalized !in headerMap) {
                headerMap[normalized] = index
            }
        }

        val parsedRows = mutableListOf<ParsedBookRow>()
        var invalidCount = 0

        for (i in 1 until records.size) {
            val fields = records[i]
            val title = getField(fields, headerMap, "title", "titre")
            if (title.isNullOrBlank()) {
                invalidCount++
                continue
            }

            val rawIsbn = getField(fields, headerMap, "isbn")
            var isbn13 = getField(fields, headerMap, "isbn13", "isbn-13", "isbn_13")?.let(::cleanIsbnOrNull)
            var isbn10 = getField(fields, headerMap, "isbn10", "isbn-10", "isbn_10")?.let(::cleanIsbnOrNull)
            if (!rawIsbn.isNullOrBlank()) {
                val cleaned = cleanIsbnOrNull(rawIsbn)
                if (cleaned != null) {
                    if (cleaned.length == 13 && isbn13 == null) {
                        isbn13 = cleaned
                    } else if (cleaned.length == 10 && isbn10 == null) {
                        isbn10 = cleaned
                    }
                }
            }

            val authorsRaw = getField(fields, headerMap, "authors", "author", "auteur", "auteurs")
            val authors = splitMultiValue(authorsRaw, delimiter)

            val pageCount = getField(fields, headerMap, "pagecount", "page_count", "pages")
                ?.toIntOrNull()?.coerceAtLeast(0) ?: 0
            val currentPage = getField(fields, headerMap, "currentpage", "current_page", "page_actuelle")
                ?.toIntOrNull()?.coerceAtLeast(0) ?: 0
            val readingStatus = parseReadingStatus(
                getField(fields, headerMap, "readingstatus", "reading_status", "status", "statut")
            )
            val seriesVolume = getField(fields, headerMap, "seriesvolume", "series_volume", "volume", "tome")
                ?.toIntOrNull()
                ?.takeIf { it >= 0 }
            val userRating = getField(fields, headerMap, "userrating", "user_rating", "rating", "note")
                ?.toIntOrNull()?.coerceIn(0, 5) ?: 0

            val startDate = getField(fields, headerMap, "startdate", "start_date")?.toLongOrNull()
            val finishDate = getField(fields, headerMap, "finishdate", "finish_date")?.toLongOrNull()
            val addedAt = getField(fields, headerMap, "addedat", "added_at")?.toLongOrNull()
                ?.takeIf { it > 0L }
                ?: System.currentTimeMillis()

            val collectionName = getField(fields, headerMap, "collection", "collection_name")
                ?.takeIf { it.isNotBlank() }
            val shelvesRaw = getField(
                fields,
                headerMap,
                "shelves",
                "shelf",
                "etagere",
                "étagère",
                "etageres",
                "étagères"
            )
            val shelfNames = splitMultiValue(shelvesRaw, delimiter)

            val book = Book(
                isbn13 = isbn13,
                isbn10 = isbn10,
                title = title.trim(),
                subtitle = getField(fields, headerMap, "subtitle", "sous-titre", "sous_titre"),
                authors = authors,
                publisher = getField(fields, headerMap, "publisher", "editeur", "éditeur"),
                publishedDate = getField(fields, headerMap, "publisheddate", "published_date", "date_publication", "date"),
                description = getField(fields, headerMap, "description", "resume", "résumé"),
                coverUrl = getField(fields, headerMap, "coverurl", "cover_url", "couverture"),
                pageCount = pageCount,
                currentPage = currentPage,
                readingStatus = readingStatus,
                seriesName = getField(fields, headerMap, "seriesname", "series_name", "serie", "série"),
                seriesVolume = seriesVolume,
                userRating = userRating,
                userNotes = getField(fields, headerMap, "usernotes", "user_notes", "notes", "commentaire"),
                startDate = startDate,
                finishDate = finishDate,
                addedAt = addedAt,
                spinePrimaryColor = getField(fields, headerMap, "spineprimarycolor", "spine_primary_color"),
                spineSecondaryColor = getField(fields, headerMap, "spinesecondarycolor", "spine_secondary_color"),
                spineStyle = getField(fields, headerMap, "spinestyle", "spine_style")
            )

            parsedRows.add(
                ParsedBookRow(
                    book = book,
                    collectionName = collectionName,
                    shelfNames = shelfNames
                )
            )
        }

        return CsvParseResult(parsedRows, invalidCount)
    }

    private fun escapeCsvField(value: String): String {
        val needsQuoting = value.contains(',') ||
            value.contains('"') ||
            value.contains('\n') ||
            value.contains('\r')
        if (!needsQuoting) return value
        return "\"" + value.replace("\"", "\"\"") + "\""
    }

    private fun detectDelimiter(content: String): Char {
        var inQuotes = false
        var commaCount = 0
        var semicolonCount = 0
        var i = 0

        while (i < content.length) {
            val ch = content[i]
            when {
                ch == '"' -> {
                    if (inQuotes && i + 1 < content.length && content[i + 1] == '"') {
                        i++ // Skip escaped double quote inside quoted header field
                    } else {
                        inQuotes = !inQuotes
                    }
                }
                !inQuotes && ch == ',' -> commaCount++
                !inQuotes && ch == ';' -> semicolonCount++
                !inQuotes && (ch == '\n' || ch == '\r') -> break
            }
            i++
        }
        return if (semicolonCount > commaCount) ';' else ','
    }

    private fun parseRfc4180(content: String, delimiter: Char): List<List<String>> {
        val rows = mutableListOf<List<String>>()
        val currentRow = mutableListOf<String>()
        val currentField = StringBuilder()
        var inQuotes = false
        var i = 0

        while (i < content.length) {
            val ch = content[i]
            if (inQuotes) {
                if (ch == '"') {
                    if (i + 1 < content.length && content[i + 1] == '"') {
                        currentField.append('"')
                        i++
                    } else {
                        inQuotes = false
                    }
                } else {
                    currentField.append(ch)
                }
            } else {
                when (ch) {
                    '"' -> if (currentField.isEmpty()) inQuotes = true else currentField.append(ch)
                    delimiter -> {
                        currentRow.add(currentField.toString())
                        currentField.setLength(0)
                    }
                    '\r' -> {
                        if (i + 1 < content.length && content[i + 1] == '\n') {
                            i++
                        }
                        currentRow.add(currentField.toString())
                        currentField.setLength(0)
                        rows.add(currentRow.toList())
                        currentRow.clear()
                    }
                    '\n' -> {
                        currentRow.add(currentField.toString())
                        currentField.setLength(0)
                        rows.add(currentRow.toList())
                        currentRow.clear()
                    }
                    else -> currentField.append(ch)
                }
            }
            i++
        }

        if (currentField.isNotEmpty() || currentRow.isNotEmpty()) {
            currentRow.add(currentField.toString())
            rows.add(currentRow.toList())
        }

        return rows
    }

    private fun normalizeHeader(raw: String): String {
        return raw.trim().lowercase()
    }

    private fun getField(
        fields: List<String>,
        headerMap: Map<String, Int>,
        vararg keys: String
    ): String? {
        for (key in keys) {
            val index = headerMap[key.lowercase()]
            if (index != null && index < fields.size) {
                val value = fields[index].trim()
                if (value.isNotEmpty()) return value
            }
        }
        return null
    }

    private fun splitMultiValue(raw: String?, delimiter: Char): List<String> {
        if (raw.isNullOrBlank()) return emptyList()
        val sep = when {
            raw.contains(MULTI_VALUE_SEPARATOR) -> '|'
            delimiter == ',' && raw.contains(';') -> ';'
            else -> '|'
        }
        return raw.split(sep)
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .distinct()
    }

    private fun cleanIsbnOrNull(raw: String): String? {
        val cleaned = raw.uppercase().replace(NON_ISBN_REGEX, "")
        return cleaned.takeIf { it.isNotEmpty() }
    }

    private fun parseReadingStatus(raw: String?): ReadingStatus {
        if (raw.isNullOrBlank()) return ReadingStatus.TO_READ
        return when (raw.trim().lowercase()) {
            "read", "lu", "lue", "terminé", "termine", "finished" -> ReadingStatus.READ
            "reading", "en cours", "en_cours", "currently reading" -> ReadingStatus.READING
            "on_hold", "on hold", "en pause", "en_pause", "paused" -> ReadingStatus.ON_HOLD
            "to_read", "to read", "à lire", "a lire", "a_lire" -> ReadingStatus.TO_READ
            else -> ReadingStatus.entries.find { it.name.equals(raw.trim(), ignoreCase = true) }
                ?: ReadingStatus.TO_READ
        }
    }
}
