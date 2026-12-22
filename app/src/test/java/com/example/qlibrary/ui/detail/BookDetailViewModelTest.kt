package com.example.qlibrary.ui.detail

import com.example.qlibrary.FakeBookDao
import com.example.qlibrary.FakeDatabaseState
import com.example.qlibrary.FakeGoogleBooksApiService
import com.example.qlibrary.FakeOpenLibraryApiService
import com.example.qlibrary.FakeShelfDao
import com.example.qlibrary.data.local.dao.BookDao
import com.example.qlibrary.data.local.entity.Book
import com.example.qlibrary.data.local.entity.ReadingStatus
import com.example.qlibrary.data.local.relation.BookWithShelves
import com.example.qlibrary.data.repository.BookRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class BookDetailViewModelTest {

    private val testDispatcher = StandardTestDispatcher()
    private lateinit var dbState: FakeDatabaseState
    private lateinit var fakeBookDao: FakeBookDao
    private lateinit var booksFlow: MutableStateFlow<List<Book>>
    private lateinit var repository: BookRepository

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
        dbState = FakeDatabaseState()
        fakeBookDao = FakeBookDao(dbState)
        booksFlow = MutableStateFlow(emptyList())

        val reactiveBookDao = object : BookDao by fakeBookDao {
            override fun getBookWithShelves(id: Long): Flow<BookWithShelves?> =
                booksFlow.map { list ->
                    val book = list.find { it.id == id } ?: return@map null
                    BookWithShelves(book = book, shelves = emptyList())
                }
        }

        repository = BookRepository(
            bookDao = reactiveBookDao,
            shelfDao = FakeShelfDao(dbState),
            googleBooksApi = FakeGoogleBooksApiService(),
            openLibraryApi = FakeOpenLibraryApiService(),
            onDataChanged = {
                booksFlow.value = fakeBookDao.books.toList()
            }
        )
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun updateCoverUrl_deletesPreviousLocalCoverAfterPersisting() = runTest {
        val oldCover = "file:///data/user/0/com.example.qlibrary/files/covers/old.jpg"
        val newCover = "file:///data/user/0/com.example.qlibrary/files/covers/new.jpg"
        fakeBookDao.books.add(Book(id = 1L, title = "Dune", coverUrl = oldCover))
        booksFlow.value = fakeBookDao.books.toList()

        val deleted = mutableListOf<String?>()
        val viewModel = BookDetailViewModel(
            bookId = 1L,
            bookRepository = repository,
            onDeleteLocalCover = { deleted.add(it) },
            ioDispatcher = testDispatcher
        )

        val collectorJob = launch { viewModel.uiState.collect {} }
        advanceUntilIdle()

        viewModel.updateCoverUrl(newCover)
        advanceUntilIdle()

        assertEquals(newCover, fakeBookDao.books.first().coverUrl)
        assertEquals(listOf(oldCover), deleted)

        viewModel.updateCoverUrl(null)
        advanceUntilIdle()

        assertNull(fakeBookDao.books.first().coverUrl)
        assertEquals(listOf(oldCover, newCover), deleted)

        collectorJob.cancel()
    }

    @Test
    fun updateProgress_transitionsReadingStatusAndClampsValues() = runTest {
        fakeBookDao.books.add(
            Book(id = 2L, title = "1984", pageCount = 300, currentPage = 0, readingStatus = ReadingStatus.TO_READ)
        )
        booksFlow.value = fakeBookDao.books.toList()

        val viewModel = BookDetailViewModel(
            bookId = 2L,
            bookRepository = repository,
            ioDispatcher = testDispatcher
        )
        val collectorJob = launch { viewModel.uiState.collect {} }
        advanceUntilIdle()

        viewModel.updateProgress(currentPage = 50, pageCount = 300)
        advanceUntilIdle()
        assertEquals(ReadingStatus.READING, fakeBookDao.books.first().readingStatus)
        assertEquals(50, fakeBookDao.books.first().currentPage)

        viewModel.updateProgress(currentPage = 999, pageCount = 300)
        advanceUntilIdle()
        assertEquals(ReadingStatus.READ, fakeBookDao.books.first().readingStatus)
        assertEquals(300, fakeBookDao.books.first().currentPage)

        collectorJob.cancel()
    }

    @Test
    fun updateSpineColors_ignoresInvalidHexAndNormalizesValidHex() = runTest {
        fakeBookDao.books.add(
            Book(id = 3L, title = "Le Petit Prince", spinePrimaryColor = "#2C3E50", spineSecondaryColor = "#F0E6D2")
        )
        booksFlow.value = fakeBookDao.books.toList()

        val viewModel = BookDetailViewModel(
            bookId = 3L,
            bookRepository = repository,
            ioDispatcher = testDispatcher
        )
        val collectorJob = launch { viewModel.uiState.collect {} }
        advanceUntilIdle()

        viewModel.updateSpineColors("invalid", "#FFF")
        advanceUntilIdle()
        assertEquals("#2C3E50", fakeBookDao.books.first().spinePrimaryColor)

        viewModel.updateSpineColors("#6b2737", "#f4dfb0")
        advanceUntilIdle()
        assertEquals("#6B2737", fakeBookDao.books.first().spinePrimaryColor)
        assertEquals("#F4DFB0", fakeBookDao.books.first().spineSecondaryColor)

        collectorJob.cancel()
    }
}
