package com.example.qlibrary.data.local.relation

import androidx.room.Embedded
import androidx.room.Junction
import androidx.room.Relation
import com.example.qlibrary.data.local.entity.Book
import com.example.qlibrary.data.local.entity.BookShelfCrossRef
import com.example.qlibrary.data.local.entity.Shelf

data class BookWithShelves(
    @Embedded val book: Book,
    @Relation(
        parentColumn = "id",
        entityColumn = "shelfId",
        associateBy = Junction(
            value = BookShelfCrossRef::class,
            parentColumn = "bookId",
            entityColumn = "shelfId"
        )
    )
    val shelves: List<Shelf>
)
