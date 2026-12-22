package com.example.qlibrary.data.remote.model

import com.squareup.moshi.Json
import com.squareup.moshi.JsonClass

@JsonClass(generateAdapter = true)
data class OpenLibrarySearchResponse(
    @Json(name = "numFound") val numFound: Int? = 0,
    @Json(name = "docs") val docs: List<OpenLibraryDoc>? = null
)

@JsonClass(generateAdapter = true)
data class OpenLibraryDoc(
    @Json(name = "key") val key: String? = null,
    @Json(name = "title") val title: String? = null,
    @Json(name = "subtitle") val subtitle: String? = null,
    @Json(name = "author_name") val authorName: List<String>? = null,
    @Json(name = "publisher") val publisher: List<String>? = null,
    @Json(name = "first_publish_year") val firstPublishYear: Int? = null,
    @Json(name = "publish_date") val publishDate: List<String>? = null,
    @Json(name = "number_of_pages_median") val numberOfPagesMedian: Int? = null,
    @Json(name = "isbn") val isbn: List<String>? = null,
    @Json(name = "cover_i") val coverI: Long? = null
)

@JsonClass(generateAdapter = true)
data class OpenLibraryBookData(
    @Json(name = "title") val title: String? = null,
    @Json(name = "subtitle") val subtitle: String? = null,
    @Json(name = "authors") val authors: List<OpenLibraryAuthor>? = null,
    @Json(name = "publishers") val publishers: List<OpenLibraryPublisher>? = null,
    @Json(name = "publish_date") val publishDate: String? = null,
    @Json(name = "number_of_pages") val numberOfPages: Int? = null,
    @Json(name = "cover") val cover: OpenLibraryCover? = null,
    @Json(name = "identifiers") val identifiers: OpenLibraryIdentifiers? = null
)

@JsonClass(generateAdapter = true)
data class OpenLibraryAuthor(
    @Json(name = "name") val name: String? = null
)

@JsonClass(generateAdapter = true)
data class OpenLibraryPublisher(
    @Json(name = "name") val name: String? = null
)

@JsonClass(generateAdapter = true)
data class OpenLibraryCover(
    @Json(name = "small") val small: String? = null,
    @Json(name = "medium") val medium: String? = null,
    @Json(name = "large") val large: String? = null
)

@JsonClass(generateAdapter = true)
data class OpenLibraryIdentifiers(
    @Json(name = "isbn_10") val isbn10: List<String>? = null,
    @Json(name = "isbn_13") val isbn13: List<String>? = null
)
