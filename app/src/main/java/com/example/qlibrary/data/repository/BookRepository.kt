package com.example.qlibrary.data.repository

import androidx.sqlite.db.SimpleSQLiteQuery
import com.example.qlibrary.data.local.dao.BookDao
import com.example.qlibrary.data.local.dao.CollectionDao
import com.example.qlibrary.data.local.dao.ShelfDao
import com.example.qlibrary.data.local.entity.Book
import com.example.qlibrary.data.local.entity.BookCollection
import com.example.qlibrary.data.local.entity.BookShelfCrossRef
import com.example.qlibrary.data.local.entity.CollectionShelfCrossRef
import com.example.qlibrary.data.local.entity.ReadingStatus
import com.example.qlibrary.data.local.entity.Shelf
import com.example.qlibrary.data.local.relation.BookWithShelves
import com.example.qlibrary.data.local.relation.ShelfWithBooks
import com.example.qlibrary.data.remote.api.BnfApiService
import com.example.qlibrary.data.remote.api.GoogleBooksApiService
import com.example.qlibrary.data.remote.api.OpenLibraryApiService
import com.example.qlibrary.data.remote.mapper.BnfXmlParser
import com.example.qlibrary.data.remote.mapper.toBook
import com.example.qlibrary.util.CsvHelper
import com.example.qlibrary.util.CsvImportResult
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeoutOrNull

class BookRepository(
    private val bookDao: BookDao,
    private val shelfDao: ShelfDao,
    private val googleBooksApi: GoogleBooksApiService,
    private val openLibraryApi: OpenLibraryApiService,
    private val collectionDao: CollectionDao? = null,
    private val bnfApi: BnfApiService? = null,
    private val onDataChanged: (() -> Unit)? = null,
    private val onBookDeleted: ((Book) -> Unit)? = null,
    private val onPersistCover: (suspend (String) -> String)? = null
) {
    private suspend fun resolveCoverForSave(book: Book): Book {
        val url = book.coverUrl?.trim()?.ifEmpty { null } ?: return book
        val persist = onPersistCover ?: return book
        val resolved = persist(url)
        return if (resolved != book.coverUrl) book.copy(coverUrl = resolved) else book
    }

    // --- Local Book Operations ---
    fun getAllBooks(): Flow<List<Book>> = bookDao.getAllBooks()

    fun getAllBooksWithShelves(): Flow<List<BookWithShelves>> = bookDao.getAllBooksWithShelves()

    fun getBookById(id: Long): Flow<Book?> = bookDao.getBookById(id)

    suspend fun getBookByIdDirect(id: Long): Book? = bookDao.getBookByIdDirect(id)

    fun getBookWithShelves(id: Long): Flow<BookWithShelves?> = bookDao.getBookWithShelves(id)

    suspend fun getBookWithShelvesDirect(id: Long): BookWithShelves? = bookDao.getBookWithShelvesDirect(id)

    suspend fun insertBook(book: Book): Long {
        val resolvedBook = resolveCoverForSave(book)
        val subscribedShelfIds = resolvedBook.collectionId?.let { collectionId ->
            collectionDao?.getShelfIdsForCollection(collectionId)
        }.orEmpty()
        val newId = bookDao.insertBookWithCollectionShelves(resolvedBook, subscribedShelfIds)
        onDataChanged?.invoke()
        return newId
    }

    suspend fun insertBooks(books: List<Book>): List<Long> {
        if (books.isEmpty()) return emptyList()
        val resolvedBooks = if (onPersistCover != null) {
            books.map { resolveCoverForSave(it) }
        } else {
            books
        }
        val collectionShelvesMap = if (collectionDao != null) {
            resolvedBooks.mapNotNull { it.collectionId }
                .distinct()
                .associateWith { collectionId ->
                    collectionDao.getShelfIdsForCollection(collectionId)
                }
                .filterValues { it.isNotEmpty() }
        } else {
            emptyMap()
        }
        val ids = bookDao.insertBooksWithCollectionShelves(resolvedBooks, collectionShelvesMap)
        onDataChanged?.invoke()
        return ids
    }

    suspend fun updateBook(book: Book) {
        val newCover = book.coverUrl?.trim()?.ifEmpty { null }
        val resolvedBook = if (onPersistCover != null && newCover != null) {
            val existingCover = bookDao.getBookByIdDirect(book.id)?.coverUrl?.trim()?.ifEmpty { null }
            if (newCover != existingCover) resolveCoverForSave(book) else book
        } else {
            book
        }
        val subscribedShelfIds = resolvedBook.collectionId?.let { collectionId ->
            collectionDao?.getShelfIdsForCollection(collectionId)
        }.orEmpty()
        bookDao.updateBookWithCollectionShelves(resolvedBook, subscribedShelfIds)
        onDataChanged?.invoke()
    }

    suspend fun saveBookWithShelves(book: Book, shelfIds: List<Long>): Long {
        val resolvedBook = resolveCoverForSave(book)
        val collectionShelfIds = resolvedBook.collectionId?.let { collectionId ->
            collectionDao?.getShelfIdsForCollection(collectionId)
        }.orEmpty()
        val effectiveShelfIds = (shelfIds + collectionShelfIds).distinct()
        val savedId = bookDao.saveBookWithShelves(resolvedBook, effectiveShelfIds)
        onDataChanged?.invoke()
        return savedId
    }

    suspend fun deleteBook(book: Book) {
        bookDao.deleteBook(book)
        onBookDeleted?.invoke(book)
        onDataChanged?.invoke()
    }

    suspend fun deleteBookById(id: Long) {
        val existing = bookDao.deleteBookByIdAtomic(id)
        existing?.let { onBookDeleted?.invoke(it) }
        onDataChanged?.invoke()
    }

    suspend fun deleteBooksByIds(bookIds: Collection<Long>) {
        if (bookIds.isEmpty()) return
        val deletedBooks = bookDao.deleteBooksByIdsAtomic(bookIds.toList())
        deletedBooks.forEach { onBookDeleted?.invoke(it) }
        onDataChanged?.invoke()
    }

    suspend fun updateBooksReadingStatus(bookIds: Collection<Long>, status: ReadingStatus) {
        if (bookIds.isEmpty()) return
        bookDao.updateBooksReadingStatusAtomic(
            bookIds = bookIds.toList(),
            status = status,
            now = System.currentTimeMillis()
        )
        onDataChanged?.invoke()
    }

    suspend fun setBooksCollection(bookIds: Collection<Long>, collectionId: Long?) {
        if (bookIds.isEmpty()) return
        val subscribedShelfIds = collectionId?.let { id ->
            collectionDao?.getShelfIdsForCollection(id)
        }.orEmpty()
        bookDao.setBooksCollectionAtomic(
            bookIds = bookIds.toList(),
            collectionId = collectionId,
            subscribedShelfIds = subscribedShelfIds
        )
        onDataChanged?.invoke()
    }

    suspend fun addBooksToShelves(bookIds: Collection<Long>, shelfIds: Collection<Long>) {
        if (bookIds.isEmpty() || shelfIds.isEmpty()) return
        bookDao.addBooksToShelvesAtomic(bookIds.toList(), shelfIds.toList())
        onDataChanged?.invoke()
    }

    suspend fun findLocalBookByIsbn(isbn: String): Book? {
        val cleaned = cleanIsbn(isbn)
        if (cleaned.isEmpty()) return null
        return bookDao.getBookByIsbn(cleaned)
    }

    // --- Local Shelf Operations ---
    fun getAllShelves(): Flow<List<Shelf>> = shelfDao.getAllShelves()

    fun getAllShelvesWithBooks(): Flow<List<ShelfWithBooks>> = shelfDao.getAllShelvesWithBooks()

    fun getShelfById(shelfId: Long): Flow<Shelf?> = shelfDao.getShelfById(shelfId)

    fun getShelfWithBooks(shelfId: Long): Flow<ShelfWithBooks?> = shelfDao.getShelfWithBooks(shelfId)

    suspend fun insertShelf(shelf: Shelf): Long = shelfDao.insertShelf(shelf).also { onDataChanged?.invoke() }

    suspend fun updateShelf(shelf: Shelf) {
        shelfDao.updateShelf(shelf)
        onDataChanged?.invoke()
    }

    suspend fun deleteShelf(shelf: Shelf) {
        shelfDao.deleteShelf(shelf)
        onDataChanged?.invoke()
    }

    suspend fun deleteShelfById(shelfId: Long) {
        shelfDao.deleteShelfById(shelfId)
        onDataChanged?.invoke()
    }

    suspend fun getShelfByName(name: String): Shelf? = shelfDao.getShelfByName(name)

    // --- Local Collection Operations ---
    fun getAllCollections(): Flow<List<BookCollection>> =
        collectionDao?.getAllCollections() ?: kotlinx.coroutines.flow.flowOf(emptyList())

    suspend fun insertCollection(collection: BookCollection): Long =
        (collectionDao?.insertCollection(collection) ?: 0L).also { onDataChanged?.invoke() }

    suspend fun updateCollection(collection: BookCollection) {
        collectionDao?.updateCollection(collection)
        onDataChanged?.invoke()
    }

    suspend fun deleteCollection(collection: BookCollection) {
        if (collectionDao != null) {
            bookDao.deleteCollectionAtomic(collection.collectionId)
        } else {
            bookDao.clearCollectionForBooks(collection.collectionId)
        }
        onDataChanged?.invoke()
    }

    suspend fun getCollectionByName(name: String): BookCollection? =
        collectionDao?.getCollectionByName(name)

    fun getShelfIdsForCollectionFlow(collectionId: Long): Flow<List<Long>> =
        collectionDao?.getShelfIdsForCollectionFlow(collectionId) ?: kotlinx.coroutines.flow.flowOf(emptyList())

    fun getCollectionIdsForShelfFlow(shelfId: Long): Flow<List<Long>> =
        collectionDao?.getCollectionIdsForShelfFlow(shelfId) ?: kotlinx.coroutines.flow.flowOf(emptyList())

    fun getAllCollectionShelfCrossRefs(): Flow<List<CollectionShelfCrossRef>> =
        collectionDao?.getAllCollectionShelfCrossRefs() ?: kotlinx.coroutines.flow.flowOf(emptyList())

    suspend fun addCollectionToShelf(collectionId: Long, shelfId: Long) {
        if (collectionDao != null) {
            bookDao.addCollectionToShelfAtomic(collectionId, shelfId)
        } else {
            val bookIds = bookDao.getBooksByCollectionDirect(collectionId).map { it.id }
            if (bookIds.isNotEmpty()) {
                bookDao.addBooksToShelvesAtomic(bookIds, listOf(shelfId))
            }
        }
        onDataChanged?.invoke()
    }

    suspend fun removeCollectionFromShelf(collectionId: Long, shelfId: Long) {
        collectionDao?.deleteCollectionShelfCrossRef(CollectionShelfCrossRef(collectionId, shelfId))
        onDataChanged?.invoke()
    }

    suspend fun setBooksForShelf(shelfId: Long, selectedBookIds: Set<Long>) {
        if (bookDao.setBooksForShelfAtomic(shelfId, selectedBookIds)) {
            onDataChanged?.invoke()
        }
    }

    suspend fun setBooksForCollection(collectionId: Long, selectedBookIds: Set<Long>) {
        val subscribedShelfIds = collectionDao?.getShelfIdsForCollection(collectionId).orEmpty()
        if (bookDao.setBooksForCollectionAtomic(collectionId, selectedBookIds, subscribedShelfIds)) {
            onDataChanged?.invoke()
        }
    }

    suspend fun applySpineStyleToCollection(collectionId: Long, spineStyle: String): Int {
        val updatedCount = bookDao.applySpineStyleToCollection(collectionId, spineStyle)
        if (updatedCount > 0) {
            onDataChanged?.invoke()
        }
        return updatedCount
    }

    // --- Book Shelf Cross References ---
    suspend fun setBookShelves(bookId: Long, shelfIds: List<Long>) {
        bookDao.setBookShelves(bookId, shelfIds)
        onDataChanged?.invoke()
    }

    suspend fun addBookToShelf(bookId: Long, shelfId: Long) {
        bookDao.addBookToShelfAtEnd(bookId, shelfId)
        onDataChanged?.invoke()
    }

    suspend fun removeBookFromShelf(bookId: Long, shelfId: Long) {
        bookDao.deleteBookShelfCrossRef(BookShelfCrossRef(bookId, shelfId))
        onDataChanged?.invoke()
    }

    suspend fun getBooksForShelfOrdered(shelfId: Long): List<Book> =
        shelfDao.getBooksForShelfOrdered(shelfId)

    suspend fun updateShelfBooksOrder(shelfId: Long, orderedBookIds: List<Long>) {
        if (orderedBookIds.isEmpty()) return
        shelfDao.updateShelfBooksOrder(shelfId, orderedBookIds)
        onDataChanged?.invoke()
    }

    fun getAllSeriesNames(): Flow<List<String>> = bookDao.getAllSeriesNames()

    // --- Dynamic Filtering & Sorting ---
    fun getFilteredBooks(
        status: ReadingStatus? = null,
        shelfId: Long? = null,
        collectionId: Long? = null,
        seriesName: String? = null,
        searchQuery: String? = null,
        sortOrder: SortOrder = SortOrder.DATE_ADDED_DESC
    ): Flow<List<BookWithShelves>> {
        val conditions = mutableListOf<String>()
        val args = mutableListOf<Any>()

        var sql = "SELECT DISTINCT b.* FROM books b"
        if (shelfId != null) {
            sql += " INNER JOIN book_shelf_cross_ref ref ON b.id = ref.bookId"
            conditions.add("ref.shelfId = ?")
            args.add(shelfId)
        }

        if (status != null) {
            conditions.add("b.readingStatus = ?")
            args.add(status.name)
        }

        if (collectionId != null) {
            conditions.add("b.collectionId = ?")
            args.add(collectionId)
        }

        if (!seriesName.isNullOrBlank()) {
            conditions.add("b.seriesName = ?")
            args.add(seriesName)
        }

        if (!searchQuery.isNullOrBlank()) {
            val escapedQuery = escapeLikeQuery(searchQuery.trim())
            val queryPattern = "%$escapedQuery%"
            conditions.add(
                "(b.title LIKE ? ESCAPE '\\' OR b.subtitle LIKE ? ESCAPE '\\' OR b.authors LIKE ? ESCAPE '\\' OR b.description LIKE ? ESCAPE '\\' OR b.seriesName LIKE ? ESCAPE '\\')"
            )
            repeat(5) { args.add(queryPattern) }
        }

        if (conditions.isNotEmpty()) {
            sql += " WHERE " + conditions.joinToString(" AND ")
        }

        val orderBy = when (sortOrder) {
            SortOrder.TITLE_ASC -> "ORDER BY b.title COLLATE NOCASE ASC"
            SortOrder.TITLE_DESC -> "ORDER BY b.title COLLATE NOCASE DESC"
            SortOrder.AUTHOR_ASC -> "ORDER BY CASE WHEN b.authors = '[]' OR b.authors IS NULL THEN 1 ELSE 0 END ASC, b.authors COLLATE NOCASE ASC, b.title COLLATE NOCASE ASC"
            SortOrder.AUTHOR_DESC -> "ORDER BY CASE WHEN b.authors = '[]' OR b.authors IS NULL THEN 1 ELSE 0 END ASC, b.authors COLLATE NOCASE DESC, b.title COLLATE NOCASE ASC"
            SortOrder.SERIES_ASC -> "ORDER BY CASE WHEN b.seriesName IS NULL OR b.seriesName = '' THEN 1 ELSE 0 END ASC, b.seriesName COLLATE NOCASE ASC, b.seriesVolume ASC, b.title COLLATE NOCASE ASC"
            SortOrder.SERIES_DESC -> "ORDER BY CASE WHEN b.seriesName IS NULL OR b.seriesName = '' THEN 1 ELSE 0 END ASC, b.seriesName COLLATE NOCASE DESC, b.seriesVolume DESC, b.title COLLATE NOCASE ASC"
            SortOrder.DATE_ADDED_DESC -> "ORDER BY b.addedAt DESC"
            SortOrder.DATE_ADDED_ASC -> "ORDER BY b.addedAt ASC"
            SortOrder.PROGRESS_DESC -> "ORDER BY (CASE WHEN b.pageCount <= 0 THEN 0 ELSE (CAST(b.currentPage AS REAL) / b.pageCount) * 100 END) DESC, b.title COLLATE NOCASE ASC"
            SortOrder.PROGRESS_ASC -> "ORDER BY (CASE WHEN b.pageCount <= 0 THEN 0 ELSE (CAST(b.currentPage AS REAL) / b.pageCount) * 100 END) ASC, b.title COLLATE NOCASE ASC"
        }

        sql += " $orderBy"

        val query = SimpleSQLiteQuery(sql, args.toTypedArray())
        return bookDao.getBooksRaw(query)
    }

    // --- Remote API Operations ---
    suspend fun fetchBookByIsbn(isbn: String): IsbnFetchResult {
        val cleaned = cleanIsbn(isbn)
        if (cleaned.isEmpty()) {
            return IsbnFetchResult.Error("Invalid or empty ISBN provided.")
        }

        // Check local DB to prevent duplicates
        val localBook = bookDao.getBookByIsbn(cleaned)
        if (localBook != null) {
            return IsbnFetchResult.AlreadyExists(localBook)
        }

        // 1. Try Google Books API with 5s timeout
        try {
            val googleResult = withTimeoutOrNull(5000L) {
                googleBooksApi.getVolumeByIsbn("isbn:$cleaned")
            }

            val googleItem = googleResult?.items?.firstOrNull()
            if (googleItem?.volumeInfo != null) {
                val mapped = googleItem.toBook()
                val book = mapped.copy(
                    isbn13 = if (cleaned.length == 13) cleaned else mapped.isbn13,
                    isbn10 = if (cleaned.length == 10) cleaned else mapped.isbn10
                )
                return IsbnFetchResult.Success(book, source = "Google Books")
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            // Google Books call failed, proceed to Open Library fallback
        }

        // 2. Fallback to Open Library Book API
        try {
            val bibkey = "ISBN:$cleaned"
            val openLibraryMap = withTimeoutOrNull(5000L) {
                openLibraryApi.getBookByBibkeys(bibkey)
            }
            val openLibraryData = openLibraryMap?.get(bibkey)
            if (openLibraryData != null) {
                val book = openLibraryData.toBook(defaultIsbn = cleaned)
                return IsbnFetchResult.Success(book, source = "Open Library")
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            // Open Library bibkeys call failed, try search endpoint
        }

        // 3. Fallback to Open Library Search API
        try {
            val searchResponse = withTimeoutOrNull(5000L) {
                openLibraryApi.searchBooks("isbn:$cleaned")
            }
            val doc = searchResponse?.docs?.firstOrNull()
            if (doc != null) {
                val mapped = doc.toBook()
                val book = mapped.copy(
                    isbn13 = if (cleaned.length == 13) cleaned else mapped.isbn13,
                    isbn10 = if (cleaned.length == 10) cleaned else mapped.isbn10
                )
                return IsbnFetchResult.Success(book, source = "Open Library Search")
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            // Open Library search failed, proceed to BnF fallback
        }

        // 4. Fallback to BnF (Bibliothèque nationale de France) SRU API
        if (bnfApi != null) {
            try {
                val xml = withTimeoutOrNull(5000L) {
                    bnfApi.searchByIsbn(query = "bib.isbn all \"$cleaned\"").use { it.string() }
                }
                if (!xml.isNullOrBlank()) {
                    val bnfBook = BnfXmlParser.parseDublinCoreToBook(xml, cleaned)
                    if (bnfBook != null) {
                        return IsbnFetchResult.Success(bnfBook, source = "BnF")
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                return IsbnFetchResult.Error("Impossible de contacter les services en ligne : ${e.message}", e)
            }
        }

        return IsbnFetchResult.NotFound("Aucune donnée trouvée pour l'ISBN : $cleaned")
    }

    suspend fun searchRemoteBooks(query: String): List<Book> {
        if (query.isBlank()) return emptyList()

        var googleError: Exception? = null
        // 1. Try Google Books API
        try {
            val googleResponse = googleBooksApi.searchVolumes(query = query, maxResults = 20)
            val items = googleResponse.items
            if (!items.isNullOrEmpty()) {
                val books = items.mapNotNull { item ->
                    if (item.volumeInfo?.title != null) item.toBook() else null
                }
                if (books.isNotEmpty()) {
                    return books
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            googleError = e
            // Google Books search failed, fallback to Open Library
        }

        // 2. Fallback to Open Library API
        try {
            val openLibraryResponse = openLibraryApi.searchBooks(query = query, limit = 20)
            val docs = openLibraryResponse.docs
            if (!docs.isNullOrEmpty()) {
                return docs.mapNotNull { doc ->
                    if (doc.title != null) doc.toBook() else null
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (googleError != null) {
                throw e
            }
        }

        return emptyList()
    }

    fun cleanIsbn(raw: String): String {
        return raw.uppercase().replace(NON_ISBN_REGEX, "")
    }

    internal fun escapeLikeQuery(raw: String): String {
        return raw
            .replace("\\", "\\\\")
            .replace("%", "\\%")
            .replace("_", "\\_")
    }

    // --- CSV Import / Export ---
    suspend fun exportLibraryToCsv(): Pair<String, Int> {
        val booksWithShelves = bookDao.getAllBooksWithShelves().first()
        val collectionsById = collectionDao?.getAllCollections()?.first()
            ?.associate { it.collectionId to it.name }
            ?: emptyMap()
        val csv = CsvHelper.exportToCsv(booksWithShelves, collectionsById)
        return csv to booksWithShelves.size
    }

    suspend fun importLibraryFromCsv(csvContent: String): CsvImportResult {
        val parsed = CsvHelper.parseCsv(csvContent)
        if (parsed.rows.isEmpty()) {
            return CsvImportResult(
                importedCount = 0,
                skippedDuplicatesCount = 0,
                invalidRowsCount = parsed.invalidRowCount
            )
        }

        val rowsToImport = if (onPersistCover != null) {
            parsed.rows.map { row -> row.copy(book = resolveCoverForSave(row.book)) }
        } else {
            parsed.rows
        }

        val (importedCount, skippedDuplicatesCount) = bookDao.importBooksAtomic(
            rows = rowsToImport,
            includeCollections = collectionDao != null
        )

        if (importedCount > 0) {
            onDataChanged?.invoke()
        }

        return CsvImportResult(
            importedCount = importedCount,
            skippedDuplicatesCount = skippedDuplicatesCount,
            invalidRowsCount = parsed.invalidRowCount
        )
    }

    companion object {
        private val NON_ISBN_REGEX = Regex("[^0-9X]")
    }
}
