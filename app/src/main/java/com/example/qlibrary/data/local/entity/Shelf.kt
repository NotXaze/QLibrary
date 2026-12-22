package com.example.qlibrary.data.local.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "shelves",
    indices = [
        Index(value = ["name"], unique = true)
    ]
)
data class Shelf(
    @PrimaryKey(autoGenerate = true)
    val shelfId: Long = 0,
    val name: String,
    val colorHex: String? = null,
    val createdAt: Long = System.currentTimeMillis()
)
