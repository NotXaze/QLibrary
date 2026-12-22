package com.example.qlibrary.ui.scanner

import com.example.qlibrary.FakeBookDao
import com.example.qlibrary.FakeGoogleBooksApiService
import com.example.qlibrary.FakeOpenLibraryApiService
import com.example.qlibrary.FakeShelfDao
import com.example.qlibrary.data.local.entity.Book
import com.example.qlibrary.data.remote.model.GoogleBookItem
import com.example.qlibrary.data.remote.model.GoogleBooksResponse
import com.example.qlibrary.data.remote.model.GoogleVolumeInfo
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
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class ScannerViewModelTest {

    private val testDispatcher = StandardTestDispatcher()

    private lateinit var fakeBookDao: FakeBookDao
    private lateinit var fakeShelfDao: FakeShelfDao
    private lateinit var fakeGoogleApi: FakeGoogleBooksApiService
    private lateinit var fakeOpenLibraryApi: FakeOpenLibraryApiService
    private lateinit var repository: BookRepository
    private lateinit var viewModel: ScannerViewModel

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)

        fakeBookDao = FakeBookDao()
        fakeShelfDao = FakeShelfDao()
        fakeGoogleApi = FakeGoogleBooksApiService()
        fakeOpenLibraryApi = FakeOpenLibraryApiService()

        repository = BookRepository(
            bookDao = fakeBookDao,
            shelfDao = fakeShelfDao,
            googleBooksApi = fakeGoogleApi,
            openLibraryApi = fakeOpenLibraryApi
        )

        viewModel = ScannerViewModel(repository)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun testOnIsbnDetectedLocalDuplicateFound() = runTest {
        val localBook = Book(id = 10, isbn13 = "9780134685991", title = "Effective Java")
        fakeBookDao.books.add(localBook)

        viewModel.onIsbnDetected("978-0-13-468599-1")
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertTrue(state is ScannerUiState.DuplicateFound)
        val duplicate = state as ScannerUiState.DuplicateFound
        assertEquals("9780134685991", duplicate.isbn)
        assertEquals(localBook, duplicate.existingBook)
    }

    @Test
    fun testOnIsbnDetectedRemoteFetchSuccess() = runTest {
        fakeGoogleApi.responseToReturn = GoogleBooksResponse(
            items = listOf(
                GoogleBookItem(
                    id = "g1",
                    volumeInfo = GoogleVolumeInfo(
                        title = "Clean Architecture",
                        authors = listOf("Robert C. Martin")
                    )
                )
            )
        )

        viewModel.onIsbnDetected("9780134494166")
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertTrue(state is ScannerUiState.Success)
        val success = state as ScannerUiState.Success
        assertEquals("Clean Architecture", success.book.title)
        assertEquals("Google Books", success.source)
    }

    @Test
    fun testOnIsbnDetectedRemoteFetchNotFoundFallback() = runTest {
        fakeGoogleApi.responseToReturn = GoogleBooksResponse(items = emptyList())
        fakeOpenLibraryApi.searchResponseToReturn = com.example.qlibrary.data.remote.model.OpenLibrarySearchResponse(docs = emptyList())

        viewModel.onIsbnDetected("9780000000000")
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertTrue(state is ScannerUiState.ManualFallback)
        val fallback = state as ScannerUiState.ManualFallback
        assertEquals("9780000000000", fallback.book.isbn13)
        assertTrue(fallback.message.contains("Aucune donnée en ligne trouvée"))
    }

    @Test
    fun testOnManualIsbnSubmitInvalid() = runTest {
        viewModel.onManualIsbnSubmit("")
        advanceUntilIdle()

        assertEquals("Veuillez saisir un ISBN valide.", viewModel.errorMessage.value)

        viewModel.clearErrorMessage()
        viewModel.onManualIsbnSubmit("12345")
        advanceUntilIdle()

        assertEquals("Veuillez saisir un ISBN valide.", viewModel.errorMessage.value)
        assertEquals(ScannerUiState.Idle, viewModel.uiState.value)
    }

    @Test
    fun testFetchMetadataIgnoreDuplicateCreatesCopyWithoutPrimaryKey() = runTest {
        val localBook = Book(id = 42, isbn13 = "9780134685991", title = "Effective Java")
        fakeBookDao.books.add(localBook)

        viewModel.fetchMetadataForIsbn("9780134685991", ignoreDuplicate = true)
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertTrue(state is ScannerUiState.Success)
        val success = state as ScannerUiState.Success
        assertEquals(0L, success.book.id)
        assertEquals("Effective Java", success.book.title)
        assertEquals("Copie locale", success.source)
    }

    @Test
    fun testResetStateCancelsInFlightLookup() = runTest {
        fakeGoogleApi.responseToReturn = GoogleBooksResponse(
            items = listOf(
                GoogleBookItem(
                    id = "g1",
                    volumeInfo = GoogleVolumeInfo(title = "Dune")
                )
            )
        )

        viewModel.onIsbnDetected("9780134685991")
        viewModel.resetState()
        advanceUntilIdle()

        assertEquals(ScannerUiState.Idle, viewModel.uiState.value)
    }

    @Test
    fun testOnIsbnDetectedIgnoredWhileNotIdle() = runTest {
        val localBook = Book(id = 10, isbn13 = "9780134685991", title = "Effective Java")
        fakeBookDao.books.add(localBook)

        viewModel.onIsbnDetected("9780134685991")
        // Second scan while first is still processing must be ignored
        viewModel.onIsbnDetected("9780134494166")
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertTrue(state is ScannerUiState.DuplicateFound)
        assertEquals("9780134685991", (state as ScannerUiState.DuplicateFound).isbn)
    }
}
