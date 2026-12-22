package com.example.qlibrary.data.remote.model

import com.squareup.moshi.Json
import com.squareup.moshi.JsonClass

@JsonClass(generateAdapter = true)
data class GitHubReleaseResponse(
    @param:Json(name = "tag_name") val tagName: String,
    @param:Json(name = "name") val name: String? = null,
    @param:Json(name = "body") val body: String? = null,
    @param:Json(name = "html_url") val htmlUrl: String? = null,
    @param:Json(name = "draft") val draft: Boolean = false,
    @param:Json(name = "prerelease") val prerelease: Boolean = false,
    @param:Json(name = "assets") val assets: List<GitHubReleaseAsset> = emptyList()
)

@JsonClass(generateAdapter = true)
data class GitHubReleaseAsset(
    @param:Json(name = "name") val name: String,
    @param:Json(name = "browser_download_url") val browserDownloadUrl: String,
    @param:Json(name = "content_type") val contentType: String? = null,
    @param:Json(name = "size") val size: Long = 0L
)
