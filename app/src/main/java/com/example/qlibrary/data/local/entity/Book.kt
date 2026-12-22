package com.example.qlibrary.data.local.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "books",
    indices = [
        Index(value = ["isbn13"]),
        Index(value = ["isbn10"]),
        Index(value = ["seriesName"]),
        Index(value = ["collectionId"]),
        Index(value = ["readingStatus"]),
        Index(value = ["addedAt"]),
        Index(value = ["finishDate"])
    ]
)
data class Book(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val isbn13: String? = null,
    val isbn10: String? = null,
    val title: String,
    val subtitle: String? = null,
    val authors: List<String> = emptyList(),
    val publisher: String? = null,
    val publishedDate: String? = null,
    val description: String? = null,
    val coverUrl: String? = null,
    val pageCount: Int = 0,
    val currentPage: Int = 0,
    val readingStatus: ReadingStatus = ReadingStatus.TO_READ,
    val seriesName: String? = null,
    val seriesVolume: Int? = null,
    val userRating: Int = 0,
    val userNotes: String? = null,
    val startDate: Long? = null,
    val finishDate: Long? = null,
    val addedAt: Long = System.currentTimeMillis(),
    val spinePrimaryColor: String? = null,
    val spineSecondaryColor: String? = null,
    val spineStyle: String? = null,
    val collectionId: Long? = null
) {
    val progressPercentage: Int
        get() = if (pageCount <= 0) 0 else ((currentPage.toFloat() / pageCount) * 100).toInt().coerceIn(0, 100)
}
