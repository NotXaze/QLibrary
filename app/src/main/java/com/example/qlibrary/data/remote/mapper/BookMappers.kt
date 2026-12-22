package com.example.qlibrary.data.remote.mapper

import com.example.qlibrary.data.local.entity.Book
import com.example.qlibrary.data.local.entity.ReadingStatus
import com.example.qlibrary.data.remote.model.GoogleBookItem
import com.example.qlibrary.data.remote.model.OpenLibraryBookData
import com.example.qlibrary.data.remote.model.OpenLibraryDoc

private val MAPPER_NON_ISBN_REGEX = Regex("[^0-9X]")

private fun cleanIsbnValue(raw: String?): String? {
    val cleaned = raw?.uppercase()?.replace(MAPPER_NON_ISBN_REGEX, "")
    return cleaned?.takeIf { it.isNotEmpty() }
}

fun String?.toHttpsUrl(): String? {
    if (this == null) return null
    val trimmed = this.trim()
    if (trimmed.isEmpty()) return null
    return when {
        trimmed.startsWith("http://", ignoreCase = true) -> "https://" + trimmed.substring(7)
        trimmed.startsWith("//") -> "https:" + trimmed
        else -> trimmed
    }
}

fun GoogleBookItem.toBook(): Book {
    val info = this.volumeInfo
    var foundIsbn13: String? = null
    var foundIsbn10: String? = null

    info?.industryIdentifiers?.forEach { id ->
        val cleanId = cleanIsbnValue(id.identifier) ?: return@forEach
        when {
            id.type == "ISBN_13" || (id.type.isNullOrBlank() && cleanId.length == 13) -> {
                if (foundIsbn13 == null && cleanId.length == 13) foundIsbn13 = cleanId
            }
            id.type == "ISBN_10" || (id.type.isNullOrBlank() && cleanId.length == 10) -> {
                if (foundIsbn10 == null && cleanId.length == 10) foundIsbn10 = cleanId
            }
        }
    }

    val rawCover = info?.imageLinks?.let { links ->
        links.extraLarge ?: links.large ?: links.medium ?: links.thumbnail ?: links.smallThumbnail
    }

    return Book(
        isbn13 = foundIsbn13,
        isbn10 = foundIsbn10,
        title = info?.title?.trim()?.ifEmpty { null } ?: "Titre inconnu",
        subtitle = info?.subtitle?.trim()?.ifEmpty { null },
        authors = info?.authors?.map { it.trim() }?.filter { it.isNotEmpty() } ?: emptyList(),
        publisher = info?.publisher?.trim()?.ifEmpty { null },
        publishedDate = info?.publishedDate?.trim()?.ifEmpty { null },
        description = info?.description?.trim()?.ifEmpty { null },
        coverUrl = rawCover.toHttpsUrl(),
        pageCount = (info?.pageCount ?: 0).coerceAtLeast(0),
        readingStatus = ReadingStatus.TO_READ
    )
}

fun OpenLibraryDoc.toBook(): Book {
    var foundIsbn13: String? = null
    var foundIsbn10: String? = null

    this.isbn?.forEach { rawIsbn ->
        val clean = cleanIsbnValue(rawIsbn) ?: return@forEach
        if (clean.length == 13 && foundIsbn13 == null) {
            foundIsbn13 = clean
        } else if (clean.length == 10 && foundIsbn10 == null) {
            foundIsbn10 = clean
        }
    }

    val rawCover = this.coverI?.takeIf { it > 0L }?.let { "https://covers.openlibrary.org/b/id/$it-L.jpg" }

    return Book(
        isbn13 = foundIsbn13,
        isbn10 = foundIsbn10,
        title = this.title?.trim()?.ifEmpty { null } ?: "Titre inconnu",
        subtitle = this.subtitle?.trim()?.ifEmpty { null },
        authors = this.authorName?.map { it.trim() }?.filter { it.isNotEmpty() } ?: emptyList(),
        publisher = this.publisher?.firstOrNull { it.isNotBlank() }?.trim(),
        publishedDate = this.publishDate?.firstOrNull { it.isNotBlank() }?.trim()
            ?: this.firstPublishYear?.toString(),
        description = null,
        coverUrl = rawCover.toHttpsUrl(),
        pageCount = (this.numberOfPagesMedian ?: 0).coerceAtLeast(0),
        readingStatus = ReadingStatus.TO_READ
    )
}

fun OpenLibraryBookData.toBook(defaultIsbn: String? = null): Book {
    val cleanDefault = cleanIsbnValue(defaultIsbn)
    val foundIsbn13 = this.identifiers?.isbn13
        ?.mapNotNull(::cleanIsbnValue)
        ?.firstOrNull { it.length == 13 }
        ?: cleanDefault?.takeIf { it.length == 13 }
    val foundIsbn10 = this.identifiers?.isbn10
        ?.mapNotNull(::cleanIsbnValue)
        ?.firstOrNull { it.length == 10 }
        ?: cleanDefault?.takeIf { it.length == 10 }

    val rawCover = this.cover?.let { it.large ?: it.medium ?: it.small }

    return Book(
        isbn13 = foundIsbn13,
        isbn10 = foundIsbn10,
        title = this.title?.trim()?.ifEmpty { null } ?: "Titre inconnu",
        subtitle = this.subtitle?.trim()?.ifEmpty { null },
        authors = this.authors?.mapNotNull { it.name?.trim()?.ifEmpty { null } } ?: emptyList(),
        publisher = this.publishers?.firstOrNull { !it.name.isNullOrBlank() }?.name?.trim(),
        publishedDate = this.publishDate?.trim()?.ifEmpty { null },
        description = null,
        coverUrl = rawCover.toHttpsUrl(),
        pageCount = (this.numberOfPages ?: 0).coerceAtLeast(0),
        readingStatus = ReadingStatus.TO_READ
    )
}
