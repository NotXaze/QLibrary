package com.example.qlibrary.ui.edit

import com.example.qlibrary.FakeBookDao
import com.example.qlibrary.FakeDatabaseState
import com.example.qlibrary.FakeGoogleBooksApiService
import com.example.qlibrary.FakeOpenLibraryApiService
import com.example.qlibrary.FakeShelfDao
import com.example.qlibrary.data.local.dao.BookDao
import com.example.qlibrary.data.local.entity.Book
import com.example.qlibrary.data.local.relation.BookWithShelves
import com.example.qlibrary.data.repository.BookRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class BookEditViewModelTest {

    private val testDispatcher = StandardTestDispatcher()
    private lateinit var dbState: FakeDatabaseState
    private lateinit var fakeBookDao: FakeBookDao
    private lateinit var reactiveBookDao: BookDao
    private lateinit var repository: BookRepository

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
        dbState = FakeDatabaseState()
        fakeBookDao = FakeBookDao(dbState)
        reactiveBookDao = object : BookDao by fakeBookDao {
            override suspend fun getBookWithShelvesDirect(id: Long): BookWithShelves? {
                val book = fakeBookDao.books.find { it.id == id } ?: return null
                val shelfIds = fakeBookDao.crossRefs.filter { it.bookId == id }.map { it.shelfId }.toSet()
                val shelves = dbState.shelves.filter { it.shelfId in shelfIds }
                return BookWithShelves(book = book, shelves = shelves)
            }
        }
        repository = BookRepository(
            bookDao = reactiveBookDao,
            shelfDao = FakeShelfDao(dbState),
            googleBooksApi = FakeGoogleBooksApiService(),
            openLibraryApi = FakeOpenLibraryApiService()
        )
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun saveBook_rejectsBlankTitleAndClearsErrorWhenTitleTyped() = runTest {
        val viewModel = BookEditViewModel(
            bookRepository = repository,
            ioDispatcher = testDispatcher
        )

        var savedId: Long? = null
        viewModel.saveBook { savedId = it }
        advanceUntilIdle()

        assertNull(savedId)
        assertNotNull(viewModel.uiState.value.titleError)

        viewModel.updateField { it.copy(title = "Dune") }
        assertNull(viewModel.uiState.value.titleError)

        viewModel.saveBook { savedId = it }
        advanceUntilIdle()

        assertNotNull(savedId)
        assertEquals(1, fakeBookDao.books.size)
        assertEquals("Dune", fakeBookDao.books.first().title)
    }

    @Test
    fun saveBook_deletesReplacedAndIntermediateLocalCovers() = runTest {
        val initialCover = "file:///data/user/0/com.example.qlibrary/files/covers/old.jpg"
        val intermediateCover = "file:///data/user/0/com.example.qlibrary/files/covers/temp1.jpg"
        val finalCover = "file:///data/user/0/com.example.qlibrary/files/covers/final.jpg"

        val existing = Book(id = 7L, title = "Hyperion", coverUrl = initialCover)
        fakeBookDao.books.add(existing)

        val deletedCovers = mutableListOf<String?>()
        val viewModel = BookEditViewModel(
            bookRepository = repository,
            bookId = 7L,
            onDeleteLocalCover = { deletedCovers.add(it) },
            ioDispatcher = testDispatcher
        )
        advanceUntilIdle()

        viewModel.updateField { it.copy(coverUrl = intermediateCover) }
        viewModel.updateField { it.copy(coverUrl = finalCover) }

        var savedId: Long? = null
        viewModel.saveBook { savedId = it }
        advanceUntilIdle()

        assertEquals(7L, savedId)
        assertTrue(initialCover in deletedCovers)
        assertTrue(intermediateCover in deletedCovers)
        assertTrue(finalCover !in deletedCovers)
    }

    @Test
    fun discardUnsavedChanges_deletesNewTransientCoversWithoutDeletingPersistedCover() = runTest {
        val persistedCover = "file:///data/user/0/com.example.qlibrary/files/covers/persisted.jpg"
        val unsavedCover = "file:///data/user/0/com.example.qlibrary/files/covers/unsaved.jpg"
        fakeBookDao.books.add(Book(id = 3L, title = "Fondation", coverUrl = persistedCover))

        val deletedCovers = mutableListOf<String?>()
        val viewModel = BookEditViewModel(
            bookRepository = repository,
            bookId = 3L,
            onDeleteLocalCover = { deletedCovers.add(it) },
            ioDispatcher = testDispatcher
        )
        advanceUntilIdle()

        viewModel.updateField { it.copy(coverUrl = unsavedCover) }
        viewModel.discardUnsavedChanges()
        advanceUntilIdle()

        assertEquals(listOf(unsavedCover), deletedCovers)
        assertTrue(persistedCover !in deletedCovers)
    }
}
