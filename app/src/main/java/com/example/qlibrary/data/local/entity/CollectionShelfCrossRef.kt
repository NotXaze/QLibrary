package com.example.qlibrary.data.local.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index

@Entity(
    tableName = "collection_shelf_cross_ref",
    primaryKeys = ["collectionId", "shelfId"],
    foreignKeys = [
        ForeignKey(
            entity = BookCollection::class,
            parentColumns = ["collectionId"],
            childColumns = ["collectionId"],
            onDelete = ForeignKey.CASCADE
        ),
        ForeignKey(
            entity = Shelf::class,
            parentColumns = ["shelfId"],
            childColumns = ["shelfId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [
        Index(value = ["collectionId"]),
        Index(value = ["shelfId"])
    ]
)
data class CollectionShelfCrossRef(
    val collectionId: Long,
    val shelfId: Long
)
