package com.example.qlibrary.data.local.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import com.example.qlibrary.data.local.entity.Book
import com.example.qlibrary.data.local.entity.Shelf
import com.example.qlibrary.data.local.relation.ShelfWithBooks
import kotlinx.coroutines.flow.Flow

@Dao
interface ShelfDao {
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertShelf(shelf: Shelf): Long

    @Update
    suspend fun updateShelf(shelf: Shelf)

    @Delete
    suspend fun deleteShelf(shelf: Shelf)

    @Query("DELETE FROM shelves WHERE shelfId = :shelfId")
    suspend fun deleteShelfById(shelfId: Long)

    @Query("SELECT * FROM shelves WHERE shelfId = :shelfId")
    fun getShelfById(shelfId: Long): Flow<Shelf?>

    @Query("SELECT * FROM shelves WHERE name = :name LIMIT 1")
    suspend fun getShelfByName(name: String): Shelf?

    @Query("SELECT * FROM shelves ORDER BY name ASC")
    fun getAllShelves(): Flow<List<Shelf>>

    @Transaction
    @Query("SELECT * FROM shelves WHERE shelfId = :shelfId")
    fun getShelfWithBooks(shelfId: Long): Flow<ShelfWithBooks?>

    @Transaction
    @Query("SELECT * FROM shelves ORDER BY name ASC")
    fun getAllShelvesWithBooks(): Flow<List<ShelfWithBooks>>

    @Query("""
        SELECT b.* FROM books b
        INNER JOIN book_shelf_cross_ref ref ON b.id = ref.bookId
        WHERE ref.shelfId = :shelfId
        ORDER BY ref.position ASC, b.addedAt ASC
    """)
    suspend fun getBooksForShelfOrdered(shelfId: Long): List<Book>

    @Query("UPDATE book_shelf_cross_ref SET position = :position WHERE shelfId = :shelfId AND bookId = :bookId")
    suspend fun updateBookPositionInShelf(shelfId: Long, bookId: Long, position: Int)

    @Transaction
    suspend fun updateShelfBooksOrder(shelfId: Long, orderedBookIds: List<Long>) {
        orderedBookIds.forEachIndexed { index, bookId ->
            updateBookPositionInShelf(shelfId, bookId, index)
        }
    }
}
