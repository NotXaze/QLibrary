package com.example.qlibrary.data.remote.model

import com.squareup.moshi.Json
import com.squareup.moshi.JsonClass

@JsonClass(generateAdapter = true)
data class GoogleBooksResponse(
    @Json(name = "totalItems") val totalItems: Int? = 0,
    @Json(name = "items") val items: List<GoogleBookItem>? = null
)

@JsonClass(generateAdapter = true)
data class GoogleBookItem(
    @Json(name = "id") val id: String? = null,
    @Json(name = "volumeInfo") val volumeInfo: GoogleVolumeInfo? = null
)

@JsonClass(generateAdapter = true)
data class GoogleVolumeInfo(
    @Json(name = "title") val title: String? = null,
    @Json(name = "subtitle") val subtitle: String? = null,
    @Json(name = "authors") val authors: List<String>? = null,
    @Json(name = "publisher") val publisher: String? = null,
    @Json(name = "publishedDate") val publishedDate: String? = null,
    @Json(name = "description") val description: String? = null,
    @Json(name = "industryIdentifiers") val industryIdentifiers: List<GoogleIndustryIdentifier>? = null,
    @Json(name = "pageCount") val pageCount: Int? = null,
    @Json(name = "imageLinks") val imageLinks: GoogleImageLinks? = null
)

@JsonClass(generateAdapter = true)
data class GoogleIndustryIdentifier(
    @Json(name = "type") val type: String? = null,
    @Json(name = "identifier") val identifier: String? = null
)

@JsonClass(generateAdapter = true)
data class GoogleImageLinks(
    @Json(name = "smallThumbnail") val smallThumbnail: String? = null,
    @Json(name = "thumbnail") val thumbnail: String? = null,
    @Json(name = "small") val small: String? = null,
    @Json(name = "medium") val medium: String? = null,
    @Json(name = "large") val large: String? = null,
    @Json(name = "extraLarge") val extraLarge: String? = null
)
