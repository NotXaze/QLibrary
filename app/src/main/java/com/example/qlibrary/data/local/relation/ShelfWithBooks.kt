package com.example.qlibrary.data.local.relation

import androidx.room.Embedded
import androidx.room.Junction
import androidx.room.Relation
import com.example.qlibrary.data.local.entity.Book
import com.example.qlibrary.data.local.entity.BookShelfCrossRef
import com.example.qlibrary.data.local.entity.Shelf

data class ShelfWithBooks(
    @Embedded val shelf: Shelf,
    @Relation(
        parentColumn = "shelfId",
        entityColumn = "id",
        associateBy = Junction(
            value = BookShelfCrossRef::class,
            parentColumn = "shelfId",
            entityColumn = "bookId"
        )
    )
    val books: List<Book>
)
