package com.example.qlibrary.data.local.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.RawQuery
import androidx.room.Transaction
import androidx.room.Update
import androidx.sqlite.db.SupportSQLiteQuery
import com.example.qlibrary.data.local.entity.Book
import com.example.qlibrary.data.local.entity.BookCollection
import com.example.qlibrary.data.local.entity.BookShelfCrossRef
import com.example.qlibrary.data.local.entity.CollectionShelfCrossRef
import com.example.qlibrary.data.local.entity.ReadingStatus
import com.example.qlibrary.data.local.entity.Shelf
import com.example.qlibrary.data.local.relation.BookWithShelves
import com.example.qlibrary.util.ParsedBookRow
import kotlinx.coroutines.flow.Flow

private val DAO_NON_ISBN_REGEX = Regex("[^0-9X]")
private const val SQLITE_IN_CHUNK_SIZE = 500

@Dao
interface BookDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertBook(book: Book): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertBooks(books: List<Book>): List<Long>

    @Update
    suspend fun updateBook(book: Book)

    @Update
    suspend fun updateBooks(books: List<Book>)

    @Delete
    suspend fun deleteBook(book: Book)

    @Query("DELETE FROM books WHERE id = :bookId")
    suspend fun deleteBookById(bookId: Long)

    @Query("DELETE FROM books WHERE id IN (:bookIds)")
    suspend fun deleteBooksByIdList(bookIds: List<Long>)

    @Query("SELECT * FROM books WHERE id = :id")
    fun getBookById(id: Long): Flow<Book?>

    @Query("SELECT * FROM books WHERE id = :id")
    suspend fun getBookByIdDirect(id: Long): Book?

    @Query("SELECT * FROM books WHERE id IN (:bookIds)")
    suspend fun getBooksByIdsDirect(bookIds: List<Long>): List<Book>

    @Query("SELECT * FROM books")
    suspend fun getAllBooksDirect(): List<Book>

    @Query("SELECT * FROM books WHERE isbn13 = :isbn OR isbn10 = :isbn LIMIT 1")
    suspend fun getBookByIsbn(isbn: String): Book?

    @Transaction
    @Query("SELECT * FROM books WHERE id = :id")
    fun getBookWithShelves(id: Long): Flow<BookWithShelves?>

    @Transaction
    @Query("SELECT * FROM books WHERE id = :id")
    suspend fun getBookWithShelvesDirect(id: Long): BookWithShelves?

    @Transaction
    @Query("SELECT * FROM books ORDER BY addedAt DESC")
    fun getAllBooksWithShelves(): Flow<List<BookWithShelves>>

    @Query("SELECT * FROM books ORDER BY addedAt DESC")
    fun getAllBooks(): Flow<List<Book>>

    @Query("SELECT * FROM books WHERE readingStatus = :status ORDER BY title ASC")
    fun getBooksByStatus(status: ReadingStatus): Flow<List<Book>>

    @Transaction
    @Query("SELECT * FROM books WHERE readingStatus = :status ORDER BY title ASC")
    fun getBooksWithShelvesByStatus(status: ReadingStatus): Flow<List<BookWithShelves>>

    @Transaction
    @Query("SELECT * FROM books WHERE seriesName = :seriesName ORDER BY seriesVolume ASC, title ASC")
    fun getBooksWithShelvesBySeries(seriesName: String): Flow<List<BookWithShelves>>

    @Transaction
    @Query("""
        SELECT b.* FROM books b 
        INNER JOIN book_shelf_cross_ref ref ON b.id = ref.bookId 
        WHERE ref.shelfId = :shelfId 
        ORDER BY b.title ASC
    """)
    fun getBooksWithShelvesByShelf(shelfId: Long): Flow<List<BookWithShelves>>

    @Query("SELECT DISTINCT seriesName FROM books WHERE seriesName IS NOT NULL AND seriesName != '' ORDER BY seriesName ASC")
    fun getAllSeriesNames(): Flow<List<String>>

    @RawQuery(observedEntities = [Book::class, Shelf::class, BookShelfCrossRef::class])
    fun getBooksRaw(query: SupportSQLiteQuery): Flow<List<BookWithShelves>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertBookShelfCrossRef(crossRef: BookShelfCrossRef)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertBookShelfCrossRefIgnore(crossRef: BookShelfCrossRef)

    @Query("SELECT * FROM books WHERE collectionId = :collectionId")
    suspend fun getBooksByCollectionDirect(collectionId: Long): List<Book>

    @Query("UPDATE books SET collectionId = NULL WHERE collectionId = :collectionId")
    suspend fun clearCollectionForBooks(collectionId: Long)

    @Query("SELECT shelfId FROM book_shelf_cross_ref WHERE bookId = :bookId")
    suspend fun getShelfIdsForBook(bookId: Long): List<Long>

    @Query("SELECT bookId FROM book_shelf_cross_ref WHERE shelfId = :shelfId")
    suspend fun getBookIdsForShelf(shelfId: Long): List<Long>

    @Query("SELECT COALESCE(MAX(position) + 1, 0) FROM book_shelf_cross_ref WHERE shelfId = :shelfId")
    suspend fun getNextPositionForShelf(shelfId: Long): Int

    @Query("UPDATE books SET spineStyle = :spineStyle WHERE collectionId = :collectionId")
    suspend fun applySpineStyleToCollection(collectionId: Long, spineStyle: String): Int

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertCollectionShelfCrossRefInternal(crossRef: CollectionShelfCrossRef)

    @Query("DELETE FROM collections WHERE collectionId = :collectionId")
    suspend fun deleteCollectionByIdInternal(collectionId: Long)

    @Query("SELECT * FROM shelves WHERE name = :name LIMIT 1")
    suspend fun getShelfByNameInternal(name: String): Shelf?

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertShelfInternal(shelf: Shelf): Long

    @Query("SELECT * FROM collections WHERE name = :name LIMIT 1")
    suspend fun getCollectionByNameInternal(name: String): BookCollection?

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertCollectionInternal(collection: BookCollection): Long

    @Query("SELECT shelfId FROM collection_shelf_cross_ref WHERE collectionId = :collectionId")
    suspend fun getShelfIdsForCollectionInternal(collectionId: Long): List<Long>

    @Query("DELETE FROM book_shelf_cross_ref WHERE bookId = :bookId AND shelfId = :shelfId")
    suspend fun deleteBookShelfCrossRefByIds(bookId: Long, shelfId: Long)

    @Delete
    suspend fun deleteBookShelfCrossRef(crossRef: BookShelfCrossRef)

    @Query("DELETE FROM book_shelf_cross_ref WHERE bookId = :bookId")
    suspend fun deleteCrossRefsForBook(bookId: Long)

    @Query("DELETE FROM book_shelf_cross_ref WHERE shelfId = :shelfId")
    suspend fun deleteCrossRefsForShelf(shelfId: Long)

    @Transaction
    suspend fun setBookShelves(bookId: Long, shelfIds: List<Long>) {
        val targetSet = shelfIds.toSet()
        val existingSet = getShelfIdsForBook(bookId).toSet()
        (existingSet - targetSet).forEach { removedShelfId ->
            deleteBookShelfCrossRefByIds(bookId, removedShelfId)
        }
        (targetSet - existingSet).forEach { addedShelfId ->
            val nextPosition = getNextPositionForShelf(addedShelfId)
            insertBookShelfCrossRefIgnore(
                BookShelfCrossRef(bookId = bookId, shelfId = addedShelfId, position = nextPosition)
            )
        }
    }

    @Transaction
    suspend fun addBookToShelfAtEnd(bookId: Long, shelfId: Long) {
        if (bookId in getBookIdsForShelf(shelfId)) return
        val nextPosition = getNextPositionForShelf(shelfId)
        insertBookShelfCrossRefIgnore(
            BookShelfCrossRef(bookId = bookId, shelfId = shelfId, position = nextPosition)
        )
    }

    @Transaction
    suspend fun addBooksToShelvesAtomic(bookIds: List<Long>, shelfIds: List<Long>) {
        val distinctBookIds = bookIds.distinct()
        val distinctShelfIds = shelfIds.distinct()
        if (distinctBookIds.isEmpty() || distinctShelfIds.isEmpty()) return
        distinctShelfIds.forEach { shelfId ->
            val existingBookIds = getBookIdsForShelf(shelfId).toMutableSet()
            var nextPosition = getNextPositionForShelf(shelfId)
            distinctBookIds.forEach { bookId ->
                if (existingBookIds.add(bookId)) {
                    insertBookShelfCrossRefIgnore(
                        BookShelfCrossRef(bookId = bookId, shelfId = shelfId, position = nextPosition++)
                    )
                }
            }
        }
    }

    @Transaction
    suspend fun insertBookWithCollectionShelves(book: Book, subscribedShelfIds: List<Long>): Long {
        val newId = insertBook(book)
        if (newId > 0L && subscribedShelfIds.isNotEmpty()) {
            addBooksToShelvesAtomic(listOf(newId), subscribedShelfIds)
        }
        return newId
    }

    @Transaction
    suspend fun insertBooksWithCollectionShelves(
        books: List<Book>,
        collectionShelvesMap: Map<Long, List<Long>>
    ): List<Long> {
        val ids = insertBooks(books)
        if (collectionShelvesMap.isEmpty()) return ids
        val booksByShelf = linkedMapOf<Long, MutableList<Long>>()
        books.zip(ids).forEach { (book, id) ->
            val collectionId = book.collectionId ?: return@forEach
            if (id <= 0L) return@forEach
            val shelfIds = collectionShelvesMap[collectionId].orEmpty()
            shelfIds.forEach { shelfId ->
                booksByShelf.getOrPut(shelfId) { mutableListOf() }.add(id)
            }
        }
        booksByShelf.forEach { (shelfId, bookIdsForShelf) ->
            addBooksToShelvesAtomic(bookIdsForShelf, listOf(shelfId))
        }
        return ids
    }

    @Transaction
    suspend fun updateBookWithCollectionShelves(book: Book, subscribedShelfIds: List<Long>) {
        updateBook(book)
        if (book.id > 0L && subscribedShelfIds.isNotEmpty()) {
            addBooksToShelvesAtomic(listOf(book.id), subscribedShelfIds)
        }
    }

    @Transaction
    suspend fun saveBookWithShelves(book: Book, shelfIds: List<Long>): Long {
        val savedId = if (book.id > 0L) {
            updateBook(book)
            book.id
        } else {
            insertBook(book)
        }
        setBookShelves(savedId, shelfIds)
        return savedId
    }

    @Transaction
    suspend fun deleteBookByIdAtomic(bookId: Long): Book? {
        val existing = getBookByIdDirect(bookId)
        deleteBookById(bookId)
        return existing
    }

    @Transaction
    suspend fun deleteBooksByIdsAtomic(bookIds: List<Long>): List<Book> {
        if (bookIds.isEmpty()) return emptyList()
        val deletedBooks = mutableListOf<Book>()
        bookIds.distinct().chunked(SQLITE_IN_CHUNK_SIZE).forEach { chunk ->
            deletedBooks.addAll(getBooksByIdsDirect(chunk))
            deleteBooksByIdList(chunk)
        }
        return deletedBooks
    }

    @Transaction
    suspend fun updateBooksReadingStatusAtomic(
        bookIds: List<Long>,
        status: ReadingStatus,
        now: Long
    ) {
        if (bookIds.isEmpty()) return
        bookIds.distinct().chunked(SQLITE_IN_CHUNK_SIZE).forEach { chunk ->
            val existing = getBooksByIdsDirect(chunk)
            if (existing.isEmpty()) return@forEach
            val updated = existing.map { current ->
                when (status) {
                    ReadingStatus.READING -> current.copy(
                        readingStatus = status,
                        startDate = current.startDate ?: now
                    )
                    ReadingStatus.READ -> current.copy(
                        readingStatus = status,
                        currentPage = if (current.pageCount > 0) current.pageCount else current.currentPage,
                        startDate = current.startDate ?: now,
                        finishDate = current.finishDate ?: now
                    )
                    else -> current.copy(readingStatus = status)
                }
            }
            updateBooks(updated)
        }
    }

    @Transaction
    suspend fun setBooksCollectionAtomic(
        bookIds: List<Long>,
        collectionId: Long?,
        subscribedShelfIds: List<Long>
    ) {
        if (bookIds.isEmpty()) return
        val updatedBookIds = mutableListOf<Long>()
        bookIds.distinct().chunked(SQLITE_IN_CHUNK_SIZE).forEach { chunk ->
            val existing = getBooksByIdsDirect(chunk)
            if (existing.isEmpty()) return@forEach
            updateBooks(existing.map { it.copy(collectionId = collectionId) })
            updatedBookIds.addAll(existing.map { it.id })
        }
        if (collectionId != null && subscribedShelfIds.isNotEmpty() && updatedBookIds.isNotEmpty()) {
            addBooksToShelvesAtomic(updatedBookIds, subscribedShelfIds)
        }
    }

    @Transaction
    suspend fun addCollectionToShelfAtomic(collectionId: Long, shelfId: Long) {
        insertCollectionShelfCrossRefInternal(CollectionShelfCrossRef(collectionId, shelfId))
        val bookIds = getBooksByCollectionDirect(collectionId).map { it.id }
        if (bookIds.isNotEmpty()) {
            addBooksToShelvesAtomic(bookIds, listOf(shelfId))
        }
    }

    @Transaction
    suspend fun deleteCollectionAtomic(collectionId: Long) {
        clearCollectionForBooks(collectionId)
        deleteCollectionByIdInternal(collectionId)
    }

    @Transaction
    suspend fun setBooksForShelfAtomic(shelfId: Long, selectedBookIds: Set<Long>): Boolean {
        val currentBookIds = getBookIdsForShelf(shelfId).toSet()
        val toRemove = currentBookIds - selectedBookIds
        val toAdd = selectedBookIds - currentBookIds
        if (toRemove.isEmpty() && toAdd.isEmpty()) return false
        toRemove.forEach { bookId ->
            deleteBookShelfCrossRefByIds(bookId, shelfId)
        }
        if (toAdd.isNotEmpty()) {
            var nextPos = getNextPositionForShelf(shelfId)
            toAdd.forEach { bookId ->
                insertBookShelfCrossRefIgnore(
                    BookShelfCrossRef(bookId = bookId, shelfId = shelfId, position = nextPos++)
                )
            }
        }
        return true
    }

    @Transaction
    suspend fun setBooksForCollectionAtomic(
        collectionId: Long,
        selectedBookIds: Set<Long>,
        subscribedShelfIds: List<Long>
    ): Boolean {
        val currentBooks = getBooksByCollectionDirect(collectionId)
        val currentIds = currentBooks.map { it.id }.toSet()
        val toRemove = currentBooks.filter { it.id !in selectedBookIds }
        val toAddIds = (selectedBookIds - currentIds).toList()

        if (toRemove.isEmpty() && toAddIds.isEmpty()) return false

        if (toRemove.isNotEmpty()) {
            updateBooks(toRemove.map { it.copy(collectionId = null) })
        }

        val addedBookIds = mutableListOf<Long>()
        toAddIds.chunked(SQLITE_IN_CHUNK_SIZE).forEach { chunk ->
            val booksToAdd = getBooksByIdsDirect(chunk)
            if (booksToAdd.isNotEmpty()) {
                updateBooks(booksToAdd.map { it.copy(collectionId = collectionId) })
                addedBookIds.addAll(booksToAdd.map { it.id })
            }
        }

        if (subscribedShelfIds.isNotEmpty() && addedBookIds.isNotEmpty()) {
            addBooksToShelvesAtomic(addedBookIds, subscribedShelfIds)
        }

        return true
    }

    @Transaction
    suspend fun importBooksAtomic(
        rows: List<ParsedBookRow>,
        includeCollections: Boolean
    ): Pair<Int, Int> {
        val existingBooks = getAllBooksDirect()
        val existingIsbns = existingBooks.flatMap { listOfNotNull(it.isbn13, it.isbn10) }
            .map { it.uppercase().replace(DAO_NON_ISBN_REGEX, "") }
            .filter { it.isNotEmpty() }
            .toMutableSet()
        val existingTitleAuthors = existingBooks
            .map { buildTitleAuthorKey(it.title, it.authors) }
            .toMutableSet()

        val shelfCache = mutableMapOf<String, Long>()
        val collectionCache = mutableMapOf<String, Long>()
        val collectionShelvesCache = mutableMapOf<Long, List<Long>>()
        val shelfBookIdsCache = mutableMapOf<Long, MutableSet<Long>>()
        val shelfNextPosCache = mutableMapOf<Long, Int>()

        var importedCount = 0
        var skippedDuplicatesCount = 0

        for (row in rows) {
            val book = row.book
            val isbn13 = book.isbn13?.uppercase()?.replace(DAO_NON_ISBN_REGEX, "")?.takeIf { it.isNotEmpty() }
            val isbn10 = book.isbn10?.uppercase()?.replace(DAO_NON_ISBN_REGEX, "")?.takeIf { it.isNotEmpty() }
            val titleKey = buildTitleAuthorKey(book.title, book.authors)

            val isDuplicate = (isbn13 != null && isbn13 in existingIsbns) ||
                (isbn10 != null && isbn10 in existingIsbns) ||
                (isbn13 == null && isbn10 == null && titleKey in existingTitleAuthors)

            if (isDuplicate) {
                skippedDuplicatesCount++
                continue
            }

            val collectionId = if (includeCollections) {
                row.collectionName?.trim()?.takeIf { it.isNotEmpty() }?.let { trimmed ->
                    collectionCache[trimmed.lowercase()] ?: run {
                        val existing = getCollectionByNameInternal(trimmed)
                        val insertedId = existing?.collectionId
                            ?: insertCollectionInternal(BookCollection(name = trimmed)).let { id ->
                                if (id > 0L) id else getCollectionByNameInternal(trimmed)?.collectionId ?: 0L
                            }
                        if (insertedId > 0L) {
                            collectionCache[trimmed.lowercase()] = insertedId
                            insertedId
                        } else {
                            null
                        }
                    }
                }
            } else {
                null
            }

            val newBookId = insertBook(
                book.copy(
                    id = 0,
                    isbn13 = isbn13,
                    isbn10 = isbn10,
                    collectionId = collectionId
                )
            )

            val subscribedShelfIds = if (includeCollections && collectionId != null) {
                collectionShelvesCache.getOrPut(collectionId) {
                    getShelfIdsForCollectionInternal(collectionId)
                }
            } else {
                emptyList()
            }

            val explicitShelfIds = row.shelfNames.mapNotNull { shelfName ->
                val trimmed = shelfName.trim()
                if (trimmed.isEmpty()) {
                    null
                } else {
                    shelfCache[trimmed.lowercase()] ?: run {
                        val existing = getShelfByNameInternal(trimmed)
                        val insertedId = existing?.shelfId
                            ?: insertShelfInternal(Shelf(name = trimmed)).let { id ->
                                if (id > 0L) id else getShelfByNameInternal(trimmed)?.shelfId ?: 0L
                            }
                        if (insertedId > 0L) {
                            shelfCache[trimmed.lowercase()] = insertedId
                            insertedId
                        } else {
                            null
                        }
                    }
                }
            }

            val allShelfIds = (subscribedShelfIds + explicitShelfIds).distinct()
            allShelfIds.forEach { shelfId ->
                val existingBookIds = shelfBookIdsCache.getOrPut(shelfId) {
                    getBookIdsForShelf(shelfId).toMutableSet()
                }
                if (existingBookIds.add(newBookId)) {
                    val nextPos = shelfNextPosCache.getOrPut(shelfId) {
                        getNextPositionForShelf(shelfId)
                    }
                    insertBookShelfCrossRefIgnore(
                        BookShelfCrossRef(bookId = newBookId, shelfId = shelfId, position = nextPos)
                    )
                    shelfNextPosCache[shelfId] = nextPos + 1
                }
            }

            if (isbn13 != null) existingIsbns.add(isbn13)
            if (isbn10 != null) existingIsbns.add(isbn10)
            existingTitleAuthors.add(titleKey)
            importedCount++
        }

        return importedCount to skippedDuplicatesCount
    }
}

private fun buildTitleAuthorKey(title: String, authors: List<String>): String {
    val normalizedTitle = title.trim().lowercase()
    val normalizedAuthors = authors.map { it.trim().lowercase() }.sorted().joinToString("|")
    return "$normalizedTitle::$normalizedAuthors"
}
