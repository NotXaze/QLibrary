package com.example.qlibrary

import androidx.sqlite.db.SupportSQLiteProgram
import androidx.sqlite.db.SupportSQLiteQuery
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
import com.example.qlibrary.data.remote.model.GoogleBookItem
import com.example.qlibrary.data.remote.model.GoogleBooksResponse
import com.example.qlibrary.data.remote.model.GoogleIndustryIdentifier
import com.example.qlibrary.data.remote.model.GoogleVolumeInfo
import com.example.qlibrary.data.remote.model.OpenLibraryBookData
import com.example.qlibrary.data.remote.model.OpenLibraryDoc
import com.example.qlibrary.data.remote.model.OpenLibrarySearchResponse
import com.example.qlibrary.data.repository.BookRepository
import com.example.qlibrary.data.repository.IsbnFetchResult
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import okhttp3.ResponseBody
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.io.IOException

class BookRepositoryApiTest {

    private lateinit var dbState: FakeDatabaseState
    private lateinit var fakeBookDao: FakeBookDao
    private lateinit var fakeShelfDao: FakeShelfDao
    private lateinit var fakeCollectionDao: FakeCollectionDao
    private lateinit var fakeGoogleApi: FakeGoogleBooksApiService
    private lateinit var fakeOpenLibraryApi: FakeOpenLibraryApiService
    private lateinit var repository: BookRepository

    @Before
    fun setUp() {
        dbState = FakeDatabaseState()
        fakeBookDao = FakeBookDao(dbState)
        fakeShelfDao = FakeShelfDao(dbState)
        fakeCollectionDao = FakeCollectionDao(dbState)
        fakeGoogleApi = FakeGoogleBooksApiService()
        fakeOpenLibraryApi = FakeOpenLibraryApiService()
        repository = BookRepository(
            bookDao = fakeBookDao,
            shelfDao = fakeShelfDao,
            googleBooksApi = fakeGoogleApi,
            openLibraryApi = fakeOpenLibraryApi
        )
    }

    @Test
    fun testCleanIsbn() {
        assertEquals("9780134685991", repository.cleanIsbn("978-0-13-468599-1"))
        assertEquals("0134685997", repository.cleanIsbn("0-13-468599-7"))
        assertEquals("9780134685991", repository.cleanIsbn("ISBN: 978 0 13 468599 1"))
        assertEquals("123456789X", repository.cleanIsbn("1-234-567-89x"))
    }

    @Test
    fun testFetchBookByIsbnLocalDuplicate() = runTest {
        val existing = Book(id = 1, isbn13 = "9780134685991", title = "Effective Java")
        fakeBookDao.books.add(existing)

        val result = repository.fetchBookByIsbn("978-0-13-468599-1")
        assertTrue(result is IsbnFetchResult.AlreadyExists)
        assertEquals(existing, (result as IsbnFetchResult.AlreadyExists).existingBook)
    }

    @Test
    fun testFetchBookByIsbnGoogleBooksSuccess() = runTest {
        fakeGoogleApi.responseToReturn = GoogleBooksResponse(
            totalItems = 1,
            items = listOf(
                GoogleBookItem(
                    id = "g1",
                    volumeInfo = GoogleVolumeInfo(
                        title = "Effective Java 3rd Edition",
                        authors = listOf("Joshua Bloch"),
                        industryIdentifiers = listOf(
                            GoogleIndustryIdentifier(type = "ISBN_13", identifier = "9780134685991")
                        )
                    )
                )
            )
        )

        val result = repository.fetchBookByIsbn("9780134685991")
        assertTrue(result is IsbnFetchResult.Success)
        val success = result as IsbnFetchResult.Success
        assertEquals("Google Books", success.source)
        assertEquals("Effective Java 3rd Edition", success.book.title)
        assertEquals(listOf("Joshua Bloch"), success.book.authors)
    }

    @Test
    fun testFetchBookByIsbnFallbackToOpenLibrary() = runTest {
        fakeGoogleApi.shouldThrow = true
        fakeOpenLibraryApi.bibkeysResponseToReturn = mapOf(
            "ISBN:9780134685991" to OpenLibraryBookData(
                title = "Effective Java OpenLibrary",
                publishDate = "2017"
            )
        )

        val result = repository.fetchBookByIsbn("9780134685991")
        assertTrue(result is IsbnFetchResult.Success)
        val success = result as IsbnFetchResult.Success
        assertEquals("Open Library", success.source)
        assertEquals("Effective Java OpenLibrary", success.book.title)
    }

    @Test
    fun testFetchBookByIsbnBnfErrorReturnsErrorResult() = runTest {
        fakeGoogleApi.responseToReturn = GoogleBooksResponse(items = emptyList())
        fakeOpenLibraryApi.searchResponseToReturn = OpenLibrarySearchResponse(docs = emptyList())
        val fakeBnf = FakeBnfApiService().apply { shouldThrow = true }
        val repoWithBnf = BookRepository(
            bookDao = fakeBookDao,
            shelfDao = fakeShelfDao,
            googleBooksApi = fakeGoogleApi,
            openLibraryApi = fakeOpenLibraryApi,
            bnfApi = fakeBnf
        )

        val result = repoWithBnf.fetchBookByIsbn("9782070360024")
        assertTrue(result is IsbnFetchResult.Error)
    }

    @Test
    fun testSearchRemoteBooksFallback() = runTest {
        fakeGoogleApi.responseToReturn = GoogleBooksResponse(items = emptyList())
        fakeOpenLibraryApi.searchResponseToReturn = OpenLibrarySearchResponse(
            numFound = 1,
            docs = listOf(
                OpenLibraryDoc(
                    title = "Kotlin in Action",
                    authorName = listOf("Dmitry Jemerov", "Svetlana Isakova")
                )
            )
        )

        val results = repository.searchRemoteBooks("Kotlin")
        assertEquals(1, results.size)
        assertEquals("Kotlin in Action", results[0].title)
    }

    @Test
    fun testSearchRemoteBooksThrowsWhenAllSourcesFail() = runTest {
        fakeGoogleApi.shouldThrow = true
        fakeOpenLibraryApi.shouldThrow = true

        var caught = false
        try {
            repository.searchRemoteBooks("Kotlin")
        } catch (_: RuntimeException) {
            caught = true
        }
        assertTrue(caught)
    }

    @Test
    fun testDeleteCollectionClearsBookCollectionId() = runTest {
        val repoWithCollections = BookRepository(
            bookDao = fakeBookDao,
            shelfDao = fakeShelfDao,
            googleBooksApi = fakeGoogleApi,
            openLibraryApi = fakeOpenLibraryApi,
            collectionDao = fakeCollectionDao
        )
        val col = BookCollection(collectionId = 5L, name = "Folio")
        fakeCollectionDao.collections.add(col)
        fakeBookDao.books.add(Book(id = 1L, title = "Dune", collectionId = 5L))

        repoWithCollections.deleteCollection(col)

        assertNull(fakeBookDao.books.single().collectionId)
        assertTrue(fakeCollectionDao.collections.isEmpty())
    }

    @Test
    fun testSaveBookWithShelvesKeepsCollectionShelvesAndPositions() = runTest {
        fakeCollectionDao.collectionShelves.add(CollectionShelfCrossRef(collectionId = 3L, shelfId = 99L))
        val repoWithCollections = BookRepository(
            bookDao = fakeBookDao,
            shelfDao = fakeShelfDao,
            googleBooksApi = fakeGoogleApi,
            openLibraryApi = fakeOpenLibraryApi,
            collectionDao = fakeCollectionDao
        )
        fakeBookDao.books.add(Book(id = 1L, title = "Fondation", collectionId = 3L))
        fakeBookDao.crossRefs.add(BookShelfCrossRef(bookId = 1L, shelfId = 10L, position = 4))
        fakeBookDao.crossRefs.add(BookShelfCrossRef(bookId = 2L, shelfId = 99L, position = 7))

        repoWithCollections.saveBookWithShelves(
            book = Book(id = 1L, title = "Fondation", collectionId = 3L),
            shelfIds = listOf(10L)
        )

        val kept = fakeBookDao.crossRefs.find { it.bookId == 1L && it.shelfId == 10L }
        val inherited = fakeBookDao.crossRefs.find { it.bookId == 1L && it.shelfId == 99L }
        assertEquals(4, kept?.position)
        assertEquals(8, inherited?.position)
    }

    @Test
    fun testDeleteBookByIdNotifiesCleanupCallback() = runTest {
        var deletedCover: String? = null
        val repoWithCallback = BookRepository(
            bookDao = fakeBookDao,
            shelfDao = fakeShelfDao,
            googleBooksApi = fakeGoogleApi,
            openLibraryApi = fakeOpenLibraryApi,
            onBookDeleted = { deletedCover = it.coverUrl }
        )
        fakeBookDao.books.add(Book(id = 7L, title = "1984", coverUrl = "file:///covers/1984.jpg"))

        repoWithCallback.deleteBookById(7L)

        assertEquals("file:///covers/1984.jpg", deletedCover)
    }

    @Test
    fun testDeleteBooksByIdsDeletesAllAndNotifiesCallback() = runTest {
        val deletedTitles = mutableListOf<String>()
        val repoWithCallback = BookRepository(
            bookDao = fakeBookDao,
            shelfDao = fakeShelfDao,
            googleBooksApi = fakeGoogleApi,
            openLibraryApi = fakeOpenLibraryApi,
            onBookDeleted = { deletedTitles.add(it.title) }
        )
        fakeBookDao.books.add(Book(id = 1L, title = "Dune"))
        fakeBookDao.books.add(Book(id = 2L, title = "1984"))
        fakeBookDao.books.add(Book(id = 3L, title = "Fondation"))

        repoWithCallback.deleteBooksByIds(listOf(1L, 3L))

        assertEquals(listOf(2L), fakeBookDao.books.map { it.id })
        assertEquals(setOf("Dune", "Fondation"), deletedTitles.toSet())
    }

    @Test
    fun testUpdateBooksReadingStatusSetsDatesAndPagesAtomically() = runTest {
        fakeBookDao.books.add(
            Book(id = 1L, title = "Dune", pageCount = 700, currentPage = 50, readingStatus = ReadingStatus.TO_READ)
        )
        fakeBookDao.books.add(
            Book(
                id = 2L,
                title = "1984",
                pageCount = 320,
                currentPage = 100,
                readingStatus = ReadingStatus.READING,
                startDate = 1000L
            )
        )

        repository.updateBooksReadingStatus(listOf(1L, 2L), ReadingStatus.READ)

        val dune = fakeBookDao.books.first { it.id == 1L }
        val book1984 = fakeBookDao.books.first { it.id == 2L }
        assertEquals(ReadingStatus.READ, dune.readingStatus)
        assertEquals(700, dune.currentPage)
        assertNotNull(dune.startDate)
        assertNotNull(dune.finishDate)
        assertEquals(1000L, book1984.startDate)
        assertEquals(320, book1984.currentPage)
        assertNotNull(book1984.finishDate)
    }

    @Test
    fun testAddBookToShelfAppendsAtEndAndPreservesExistingPosition() = runTest {
        fakeBookDao.crossRefs.add(BookShelfCrossRef(bookId = 1L, shelfId = 10L, position = 0))
        fakeBookDao.crossRefs.add(BookShelfCrossRef(bookId = 2L, shelfId = 10L, position = 5))

        repository.addBookToShelf(bookId = 3L, shelfId = 10L)
        // Re-adding an already present book must not alter its existing position
        repository.addBookToShelf(bookId = 2L, shelfId = 10L)

        assertEquals(6, fakeBookDao.crossRefs.first { it.bookId == 3L && it.shelfId == 10L }.position)
        assertEquals(5, fakeBookDao.crossRefs.first { it.bookId == 2L && it.shelfId == 10L }.position)
    }

    @Test
    fun testAddBooksToShelvesAppendsSequentiallyAfterMaxPosition() = runTest {
        fakeBookDao.crossRefs.add(BookShelfCrossRef(bookId = 1L, shelfId = 10L, position = 3))

        repository.addBooksToShelves(bookIds = listOf(1L, 2L, 3L), shelfIds = listOf(10L))

        assertEquals(3, fakeBookDao.crossRefs.first { it.bookId == 1L && it.shelfId == 10L }.position)
        assertEquals(4, fakeBookDao.crossRefs.first { it.bookId == 2L && it.shelfId == 10L }.position)
        assertEquals(5, fakeBookDao.crossRefs.first { it.bookId == 3L && it.shelfId == 10L }.position)
    }

    @Test
    fun testSetBookShelvesAppendsNewShelvesAtEndAndKeepsExistingPosition() = runTest {
        fakeBookDao.crossRefs.add(BookShelfCrossRef(bookId = 1L, shelfId = 10L, position = 4))
        fakeBookDao.crossRefs.add(BookShelfCrossRef(bookId = 9L, shelfId = 20L, position = 7))

        repository.setBookShelves(bookId = 1L, shelfIds = listOf(10L, 20L))

        assertEquals(4, fakeBookDao.crossRefs.first { it.bookId == 1L && it.shelfId == 10L }.position)
        assertEquals(8, fakeBookDao.crossRefs.first { it.bookId == 1L && it.shelfId == 20L }.position)
    }

    @Test
    fun testSetBooksForShelfRemovesAndAppendsAfterMaxPosition() = runTest {
        fakeBookDao.books.addAll(
            listOf(
                Book(id = 1L, title = "A"),
                Book(id = 2L, title = "B"),
                Book(id = 3L, title = "C"),
                Book(id = 4L, title = "D")
            )
        )
        fakeBookDao.crossRefs.add(BookShelfCrossRef(bookId = 1L, shelfId = 10L, position = 0))
        fakeBookDao.crossRefs.add(BookShelfCrossRef(bookId = 2L, shelfId = 10L, position = 2))
        fakeBookDao.crossRefs.add(BookShelfCrossRef(bookId = 3L, shelfId = 10L, position = 5))

        repository.setBooksForShelf(shelfId = 10L, selectedBookIds = setOf(2L, 3L, 4L))

        assertNull(fakeBookDao.crossRefs.find { it.bookId == 1L && it.shelfId == 10L })
        assertEquals(2, fakeBookDao.crossRefs.first { it.bookId == 2L && it.shelfId == 10L }.position)
        assertEquals(5, fakeBookDao.crossRefs.first { it.bookId == 3L && it.shelfId == 10L }.position)
        assertEquals(6, fakeBookDao.crossRefs.first { it.bookId == 4L && it.shelfId == 10L }.position)
    }

    @Test
    fun testUpdateShelfBooksOrderReordersAtomically() = runTest {
        fakeBookDao.books.addAll(
            listOf(
                Book(id = 1L, title = "A"),
                Book(id = 2L, title = "B"),
                Book(id = 3L, title = "C")
            )
        )
        fakeBookDao.crossRefs.add(BookShelfCrossRef(bookId = 1L, shelfId = 10L, position = 0))
        fakeBookDao.crossRefs.add(BookShelfCrossRef(bookId = 2L, shelfId = 10L, position = 1))
        fakeBookDao.crossRefs.add(BookShelfCrossRef(bookId = 3L, shelfId = 10L, position = 2))

        repository.updateShelfBooksOrder(shelfId = 10L, orderedBookIds = listOf(3L, 1L, 2L))

        val ordered = repository.getBooksForShelfOrdered(10L)
        assertEquals(listOf(3L, 1L, 2L), ordered.map { it.id })
    }

    @Test
    fun testGetFilteredBooksEscapesLikeWildcards() = runTest {
        repository.getFilteredBooks(searchQuery = "100%_\\test").first()

        val captured = dbState.lastRawQuery
        assertNotNull(captured)
        assertTrue(captured!!.sql.contains("ESCAPE '\\'"))

        val boundStrings = mutableListOf<String>()
        captured.bindTo(object : SupportSQLiteProgram {
            override fun bindNull(index: Int) {}
            override fun bindLong(index: Int, value: Long) {}
            override fun bindDouble(index: Int, value: Double) {}
            override fun bindString(index: Int, value: String) {
                boundStrings.add(value)
            }
            override fun bindBlob(index: Int, value: ByteArray) {}
            override fun clearBindings() {}
            override fun close() {}
        })

        assertEquals(5, boundStrings.size)
        assertTrue(boundStrings.all { it == "%100\\%\\_\\\\test%" })
    }

    @Test
    fun testImportLibraryFromCsvAppendsToShelfEndAndSkipsDuplicates() = runTest {
        val repoWithCollections = BookRepository(
            bookDao = fakeBookDao,
            shelfDao = fakeShelfDao,
            googleBooksApi = fakeGoogleApi,
            openLibraryApi = fakeOpenLibraryApi,
            collectionDao = fakeCollectionDao
        )
        val existingShelf = Shelf(shelfId = 1L, name = "SF")
        fakeShelfDao.shelves.add(existingShelf)
        fakeBookDao.books.add(
            Book(id = 1L, isbn13 = "9782266320542", title = "Dune", authors = listOf("Frank Herbert"))
        )
        fakeBookDao.crossRefs.add(BookShelfCrossRef(bookId = 1L, shelfId = 1L, position = 4))

        val csv = """
            title,authors,isbn13,collection,shelves
            Dune,Frank Herbert,9782266320542,Folio SF,SF
            Fondation,Isaac Asimov,9782070360536,Folio SF,SF
            Hypérion,Dan Simmons,,Folio SF,SF
            Hypérion,Dan Simmons,,Folio SF,SF
        """.trimIndent()

        val result = repoWithCollections.importLibraryFromCsv(csv)

        assertEquals(2, result.importedCount)
        assertEquals(2, result.skippedDuplicatesCount)
        assertEquals(0, result.invalidRowsCount)
        val fondationId = fakeBookDao.books.first { it.title == "Fondation" }.id
        val hyperionId = fakeBookDao.books.first { it.title == "Hypérion" }.id
        assertEquals(4, fakeBookDao.crossRefs.first { it.bookId == 1L && it.shelfId == 1L }.position)
        assertEquals(5, fakeBookDao.crossRefs.first { it.bookId == fondationId && it.shelfId == 1L }.position)
        assertEquals(6, fakeBookDao.crossRefs.first { it.bookId == hyperionId && it.shelfId == 1L }.position)
    }

    @Test
    fun testSetBooksForCollectionAssignsRemovesAndSyncsLinkedShelves() = runTest {
        fakeCollectionDao.collectionShelves.add(CollectionShelfCrossRef(collectionId = 4L, shelfId = 20L))
        val repoWithCollections = BookRepository(
            bookDao = fakeBookDao,
            shelfDao = fakeShelfDao,
            googleBooksApi = fakeGoogleApi,
            openLibraryApi = fakeOpenLibraryApi,
            collectionDao = fakeCollectionDao
        )
        fakeBookDao.books.add(Book(id = 1L, title = "Dune", collectionId = 4L))
        fakeBookDao.books.add(Book(id = 2L, title = "Le Messie de Dune", collectionId = null))

        repoWithCollections.setBooksForCollection(collectionId = 4L, selectedBookIds = setOf(2L))

        assertNull(fakeBookDao.books.first { it.id == 1L }.collectionId)
        assertEquals(4L, fakeBookDao.books.first { it.id == 2L }.collectionId)
        assertTrue(fakeBookDao.crossRefs.any { it.bookId == 2L && it.shelfId == 20L })
    }

    @Test
    fun testApplySpineStyleToCollectionUpdatesAllMembers() = runTest {
        val repoWithCollections = BookRepository(
            bookDao = fakeBookDao,
            shelfDao = fakeShelfDao,
            googleBooksApi = fakeGoogleApi,
            openLibraryApi = fakeOpenLibraryApi,
            collectionDao = fakeCollectionDao
        )
        fakeBookDao.books.add(Book(id = 1L, title = "Tome 1", collectionId = 9L, spineStyle = "MINIMALIST"))
        fakeBookDao.books.add(Book(id = 2L, title = "Tome 2", collectionId = 9L, spineStyle = null))
        fakeBookDao.books.add(Book(id = 3L, title = "Autre", collectionId = 2L, spineStyle = "FRAMED"))

        val updated = repoWithCollections.applySpineStyleToCollection(collectionId = 9L, spineStyle = "PLEIADE")

        assertEquals(2, updated)
        assertEquals("PLEIADE", fakeBookDao.books.first { it.id == 1L }.spineStyle)
        assertEquals("PLEIADE", fakeBookDao.books.first { it.id == 2L }.spineStyle)
        assertEquals("FRAMED", fakeBookDao.books.first { it.id == 3L }.spineStyle)
    }

    @Test
    fun testOnPersistCoverRunsOnInsertSaveAndChangedUpdateOnly() = runTest {
        val persistedUrls = mutableListOf<String>()
        val repoWithCovers = BookRepository(
            bookDao = fakeBookDao,
            shelfDao = fakeShelfDao,
            googleBooksApi = fakeGoogleApi,
            openLibraryApi = fakeOpenLibraryApi,
            onPersistCover = { url ->
                persistedUrls.add(url)
                "file:///covers/local_${persistedUrls.size}.jpg"
            }
        )

        val insertedId = repoWithCovers.insertBook(
            Book(title = "Dune", coverUrl = "https://example.com/dune.jpg")
        )
        assertEquals("file:///covers/local_1.jpg", fakeBookDao.books.first { it.id == insertedId }.coverUrl)
        assertEquals(listOf("https://example.com/dune.jpg"), persistedUrls)

        // Updating rating without changing coverUrl must not re-invoke onPersistCover
        val current = fakeBookDao.books.first { it.id == insertedId }
        repoWithCovers.updateBook(current.copy(userRating = 5))
        assertEquals(1, persistedUrls.size)

        // Changing coverUrl must invoke onPersistCover and save the local URI
        repoWithCovers.updateBook(current.copy(coverUrl = "https://example.com/dune2.jpg"))
        assertEquals("file:///covers/local_2.jpg", fakeBookDao.books.first { it.id == insertedId }.coverUrl)
        assertEquals(listOf("https://example.com/dune.jpg", "https://example.com/dune2.jpg"), persistedUrls)

        // saveBookWithShelves also persists remote cover
        val savedId = repoWithCovers.saveBookWithShelves(
            Book(title = "Hyperion", coverUrl = "https://example.com/hyperion.jpg"),
            emptyList()
        )
        assertEquals("file:///covers/local_3.jpg", fakeBookDao.books.first { it.id == savedId }.coverUrl)
    }
}

// Shared in-memory DB state so FakeBookDao, FakeShelfDao and FakeCollectionDao mirror Room's single SQLite DB
class FakeDatabaseState {
    val books = mutableListOf<Book>()
    val shelves = mutableListOf<Shelf>()
    val collections = mutableListOf<BookCollection>()
    val crossRefs = mutableListOf<BookShelfCrossRef>()
    val collectionShelves = mutableListOf<CollectionShelfCrossRef>()
    var lastRawQuery: SupportSQLiteQuery? = null
}

// Fakes for testing
class FakeBookDao(val state: FakeDatabaseState = FakeDatabaseState()) : BookDao {
    val books: MutableList<Book> get() = state.books
    val crossRefs: MutableList<BookShelfCrossRef> get() = state.crossRefs

    override suspend fun insertBook(book: Book): Long {
        val id = if (book.id == 0L) (books.maxOfOrNull { it.id } ?: 0L) + 1L else book.id
        val newBook = book.copy(id = id)
        books.removeAll { it.id == id }
        books.add(newBook)
        return id
    }

    override suspend fun insertBooks(books: List<Book>): List<Long> {
        return books.map { insertBook(it) }
    }

    override suspend fun updateBook(book: Book) {
        val index = books.indexOfFirst { it.id == book.id }
        if (index != -1) books[index] = book
    }

    override suspend fun updateBooks(books: List<Book>) {
        books.forEach { updateBook(it) }
    }

    override suspend fun deleteBook(book: Book) {
        books.removeIf { it.id == book.id }
        crossRefs.removeAll { it.bookId == book.id }
    }

    override suspend fun deleteBookById(bookId: Long) {
        books.removeIf { it.id == bookId }
        crossRefs.removeAll { it.bookId == bookId }
    }

    override suspend fun deleteBooksByIdList(bookIds: List<Long>) {
        val idSet = bookIds.toSet()
        books.removeIf { it.id in idSet }
        crossRefs.removeAll { it.bookId in idSet }
    }

    override fun getBookById(id: Long): Flow<Book?> = flowOf(books.find { it.id == id })
    override suspend fun getBookByIdDirect(id: Long): Book? = books.find { it.id == id }
    override suspend fun getBooksByIdsDirect(bookIds: List<Long>): List<Book> {
        val idSet = bookIds.toSet()
        return books.filter { it.id in idSet }
    }
    override suspend fun getAllBooksDirect(): List<Book> = books.toList()

    override suspend fun getBookByIsbn(isbn: String): Book? {
        val clean = isbn.uppercase().replace(Regex("[^0-9X]"), "")
        return books.find { it.isbn13 == clean || it.isbn10 == clean }
    }

    override fun getBookWithShelves(id: Long): Flow<BookWithShelves?> = flowOf(null)
    override suspend fun getBookWithShelvesDirect(id: Long): BookWithShelves? = null
    override fun getAllBooksWithShelves(): Flow<List<BookWithShelves>> = flowOf(emptyList())
    override fun getAllBooks(): Flow<List<Book>> = flowOf(books.toList())
    override fun getBooksByStatus(status: ReadingStatus): Flow<List<Book>> = flowOf(books.filter { it.readingStatus == status })
    override fun getBooksWithShelvesByStatus(status: ReadingStatus): Flow<List<BookWithShelves>> = flowOf(emptyList())
    override fun getBooksWithShelvesBySeries(seriesName: String): Flow<List<BookWithShelves>> = flowOf(emptyList())
    override fun getBooksWithShelvesByShelf(shelfId: Long): Flow<List<BookWithShelves>> = flowOf(emptyList())
    override fun getAllSeriesNames(): Flow<List<String>> = flowOf(emptyList())
    override fun getBooksRaw(query: SupportSQLiteQuery): Flow<List<BookWithShelves>> {
        state.lastRawQuery = query
        return flowOf(emptyList())
    }
    override suspend fun insertBookShelfCrossRef(crossRef: BookShelfCrossRef) {
        crossRefs.removeAll { it.bookId == crossRef.bookId && it.shelfId == crossRef.shelfId }
        crossRefs.add(crossRef)
    }
    override suspend fun insertBookShelfCrossRefIgnore(crossRef: BookShelfCrossRef) {
        if (crossRefs.none { it.bookId == crossRef.bookId && it.shelfId == crossRef.shelfId }) {
            crossRefs.add(crossRef)
        }
    }
    override suspend fun getBooksByCollectionDirect(collectionId: Long): List<Book> =
        books.filter { it.collectionId == collectionId }
    override suspend fun clearCollectionForBooks(collectionId: Long) {
        for (i in books.indices) {
            if (books[i].collectionId == collectionId) {
                books[i] = books[i].copy(collectionId = null)
            }
        }
    }
    override suspend fun getShelfIdsForBook(bookId: Long): List<Long> =
        crossRefs.filter { it.bookId == bookId }.map { it.shelfId }
    override suspend fun getBookIdsForShelf(shelfId: Long): List<Long> =
        crossRefs.filter { it.shelfId == shelfId }.map { it.bookId }
    override suspend fun getNextPositionForShelf(shelfId: Long): Int =
        (crossRefs.filter { it.shelfId == shelfId }.maxOfOrNull { it.position } ?: -1) + 1
    override suspend fun applySpineStyleToCollection(collectionId: Long, spineStyle: String): Int {
        var count = 0
        for (i in books.indices) {
            if (books[i].collectionId == collectionId) {
                books[i] = books[i].copy(spineStyle = spineStyle)
                count++
            }
        }
        return count
    }
    override suspend fun insertCollectionShelfCrossRefInternal(crossRef: CollectionShelfCrossRef) {
        if (state.collectionShelves.none { it.collectionId == crossRef.collectionId && it.shelfId == crossRef.shelfId }) {
            state.collectionShelves.add(crossRef)
        }
    }
    override suspend fun deleteCollectionByIdInternal(collectionId: Long) {
        state.collections.removeAll { it.collectionId == collectionId }
        state.collectionShelves.removeAll { it.collectionId == collectionId }
    }
    override suspend fun getShelfByNameInternal(name: String): Shelf? =
        state.shelves.find { it.name == name }
    override suspend fun insertShelfInternal(shelf: Shelf): Long {
        if (state.shelves.any { it.name == shelf.name }) return -1L
        val id = if (shelf.shelfId == 0L) (state.shelves.maxOfOrNull { it.shelfId } ?: 0L) + 1L else shelf.shelfId
        state.shelves.add(shelf.copy(shelfId = id))
        return id
    }
    override suspend fun getCollectionByNameInternal(name: String): BookCollection? =
        state.collections.find { it.name == name }
    override suspend fun insertCollectionInternal(collection: BookCollection): Long {
        if (state.collections.any { it.name == collection.name }) return -1L
        val id = if (collection.collectionId == 0L) (state.collections.maxOfOrNull { it.collectionId } ?: 0L) + 1L else collection.collectionId
        state.collections.add(collection.copy(collectionId = id))
        return id
    }
    override suspend fun getShelfIdsForCollectionInternal(collectionId: Long): List<Long> =
        state.collectionShelves.filter { it.collectionId == collectionId }.map { it.shelfId }
    override suspend fun deleteBookShelfCrossRefByIds(bookId: Long, shelfId: Long) {
        crossRefs.removeAll { it.bookId == bookId && it.shelfId == shelfId }
    }
    override suspend fun deleteBookShelfCrossRef(crossRef: BookShelfCrossRef) {
        crossRefs.removeAll { it.bookId == crossRef.bookId && it.shelfId == crossRef.shelfId }
    }
    override suspend fun deleteCrossRefsForBook(bookId: Long) {
        crossRefs.removeAll { it.bookId == bookId }
    }
    override suspend fun deleteCrossRefsForShelf(shelfId: Long) {
        crossRefs.removeAll { it.shelfId == shelfId }
    }
}

class FakeCollectionDao(val state: FakeDatabaseState = FakeDatabaseState()) : CollectionDao {
    val collections: MutableList<BookCollection> get() = state.collections
    val collectionShelves: MutableList<CollectionShelfCrossRef> get() = state.collectionShelves

    override suspend fun insertCollection(collection: BookCollection): Long {
        if (collections.any { it.name == collection.name }) return -1L
        val id = if (collection.collectionId == 0L) (collections.maxOfOrNull { it.collectionId } ?: 0L) + 1L else collection.collectionId
        collections.add(collection.copy(collectionId = id))
        return id
    }

    override suspend fun updateCollection(collection: BookCollection) {
        val idx = collections.indexOfFirst { it.collectionId == collection.collectionId }
        if (idx != -1) collections[idx] = collection
    }

    override suspend fun deleteCollection(collection: BookCollection) {
        collections.removeAll { it.collectionId == collection.collectionId }
        collectionShelves.removeAll { it.collectionId == collection.collectionId }
    }

    override suspend fun deleteCollectionById(collectionId: Long) {
        collections.removeAll { it.collectionId == collectionId }
        collectionShelves.removeAll { it.collectionId == collectionId }
    }

    override fun getCollectionById(collectionId: Long): Flow<BookCollection?> =
        flowOf(collections.find { it.collectionId == collectionId })

    override suspend fun getCollectionByName(name: String): BookCollection? =
        collections.find { it.name == name }

    override fun getAllCollections(): Flow<List<BookCollection>> = flowOf(collections.toList())

    override suspend fun insertCollectionShelfCrossRef(crossRef: CollectionShelfCrossRef) {
        if (collectionShelves.none { it.collectionId == crossRef.collectionId && it.shelfId == crossRef.shelfId }) {
            collectionShelves.add(crossRef)
        }
    }

    override suspend fun deleteCollectionShelfCrossRef(crossRef: CollectionShelfCrossRef) {
        collectionShelves.removeAll { it.collectionId == crossRef.collectionId && it.shelfId == crossRef.shelfId }
    }

    override suspend fun getShelfIdsForCollection(collectionId: Long): List<Long> =
        collectionShelves.filter { it.collectionId == collectionId }.map { it.shelfId }

    override fun getShelfIdsForCollectionFlow(collectionId: Long): Flow<List<Long>> =
        flowOf(collectionShelves.filter { it.collectionId == collectionId }.map { it.shelfId })

    override fun getCollectionIdsForShelfFlow(shelfId: Long): Flow<List<Long>> =
        flowOf(collectionShelves.filter { it.shelfId == shelfId }.map { it.collectionId })

    override fun getAllCollectionShelfCrossRefs(): Flow<List<CollectionShelfCrossRef>> =
        flowOf(collectionShelves.toList())
}

class FakeShelfDao(val state: FakeDatabaseState = FakeDatabaseState()) : ShelfDao {
    val shelves: MutableList<Shelf> get() = state.shelves

    override suspend fun insertShelf(shelf: Shelf): Long {
        if (shelves.any { it.name == shelf.name }) return -1L
        val id = if (shelf.shelfId == 0L) (shelves.maxOfOrNull { it.shelfId } ?: 0L) + 1L else shelf.shelfId
        shelves.add(shelf.copy(shelfId = id))
        return id
    }
    override suspend fun updateShelf(shelf: Shelf) {
        val idx = shelves.indexOfFirst { it.shelfId == shelf.shelfId }
        if (idx != -1) shelves[idx] = shelf
    }
    override suspend fun deleteShelf(shelf: Shelf) {
        shelves.removeAll { it.shelfId == shelf.shelfId }
        state.crossRefs.removeAll { it.shelfId == shelf.shelfId }
    }
    override suspend fun deleteShelfById(shelfId: Long) {
        shelves.removeAll { it.shelfId == shelfId }
        state.crossRefs.removeAll { it.shelfId == shelfId }
    }
    override fun getShelfById(shelfId: Long): Flow<Shelf?> = flowOf(shelves.find { it.shelfId == shelfId })
    override suspend fun getShelfByName(name: String): Shelf? = shelves.find { it.name == name }
    override fun getAllShelves(): Flow<List<Shelf>> = flowOf(shelves.toList())
    override fun getShelfWithBooks(shelfId: Long): Flow<ShelfWithBooks?> = flowOf(null)
    override fun getAllShelvesWithBooks(): Flow<List<ShelfWithBooks>> = flowOf(emptyList())
    override suspend fun getBooksForShelfOrdered(shelfId: Long): List<Book> {
        val refs = state.crossRefs.filter { it.shelfId == shelfId }
        return refs.mapNotNull { ref ->
            state.books.find { it.id == ref.bookId }?.let { book -> ref to book }
        }
            .sortedWith(compareBy<Pair<BookShelfCrossRef, Book>> { it.first.position }.thenBy { it.second.addedAt })
            .map { it.second }
    }
    override suspend fun updateBookPositionInShelf(shelfId: Long, bookId: Long, position: Int) {
        val idx = state.crossRefs.indexOfFirst { it.shelfId == shelfId && it.bookId == bookId }
        if (idx != -1) {
            state.crossRefs[idx] = state.crossRefs[idx].copy(position = position)
        }
    }
}

class FakeGoogleBooksApiService : GoogleBooksApiService {
    var responseToReturn: GoogleBooksResponse = GoogleBooksResponse()
    var shouldThrow = false

    override suspend fun searchVolumes(query: String, maxResults: Int): GoogleBooksResponse {
        if (shouldThrow) throw RuntimeException("Google Books Error")
        return responseToReturn
    }

    override suspend fun getVolumeByIsbn(query: String): GoogleBooksResponse {
        if (shouldThrow) throw RuntimeException("Google Books Error")
        return responseToReturn
    }
}

class FakeOpenLibraryApiService : OpenLibraryApiService {
    var bibkeysResponseToReturn: Map<String, OpenLibraryBookData> = emptyMap()
    var searchResponseToReturn: OpenLibrarySearchResponse = OpenLibrarySearchResponse()
    var shouldThrow = false

    override suspend fun searchBooks(query: String, limit: Int): OpenLibrarySearchResponse {
        if (shouldThrow) throw RuntimeException("Open Library Error")
        return searchResponseToReturn
    }

    override suspend fun getBookByBibkeys(
        bibkeys: String,
        format: String,
        jscmd: String
    ): Map<String, OpenLibraryBookData> {
        if (shouldThrow) throw RuntimeException("Open Library Error")
        return bibkeysResponseToReturn
    }
}

class FakeBnfApiService : BnfApiService {
    var xmlToReturn: String = ""
    var shouldThrow = false

    override suspend fun searchByIsbn(
        version: String,
        operation: String,
        query: String,
        recordSchema: String,
        maximumRecords: Int
    ): ResponseBody {
        if (shouldThrow) throw IOException("BnF network error")
        return xmlToReturn.toResponseBody()
    }
}
