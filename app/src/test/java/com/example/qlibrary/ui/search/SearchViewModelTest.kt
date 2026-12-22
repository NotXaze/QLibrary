package com.example.qlibrary.ui.search

import com.example.qlibrary.FakeBookDao
import com.example.qlibrary.FakeDatabaseState
import com.example.qlibrary.FakeGoogleBooksApiService
import com.example.qlibrary.FakeOpenLibraryApiService
import com.example.qlibrary.FakeShelfDao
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
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class SearchViewModelTest {

    private val testDispatcher = StandardTestDispatcher()
    private lateinit var fakeGoogleApi: FakeGoogleBooksApiService
    private lateinit var fakeOpenLibraryApi: FakeOpenLibraryApiService
    private lateinit var viewModel: SearchViewModel

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
        val state = FakeDatabaseState()
        fakeGoogleApi = FakeGoogleBooksApiService()
        fakeOpenLibraryApi = FakeOpenLibraryApiService()
        val repository = BookRepository(
            bookDao = FakeBookDao(state),
            shelfDao = FakeShelfDao(state),
            googleBooksApi = fakeGoogleApi,
            openLibraryApi = fakeOpenLibraryApi
        )
        viewModel = SearchViewModel(repository, ioDispatcher = testDispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun searchRemote_returnsRemoteBooksAndClearsWhenQueryCleared() = runTest {
        fakeGoogleApi.responseToReturn = GoogleBooksResponse(
            items = listOf(
                GoogleBookItem(
                    id = "1",
                    volumeInfo = GoogleVolumeInfo(title = "Dune", authors = listOf("Frank Herbert"))
                )
            )
        )

        viewModel.onQueryChange("Dune")
        viewModel.searchRemote()
        advanceUntilIdle()

        assertFalse(viewModel.isSearchingRemote.value)
        assertTrue(viewModel.remoteSearched.value)
        assertNull(viewModel.remoteError.value)
        assertEquals(1, viewModel.remoteResults.value.size)
        assertEquals("Dune", viewModel.remoteResults.value.first().title)

        viewModel.onQueryChange("   ")
        assertTrue(viewModel.remoteResults.value.isEmpty())
        assertFalse(viewModel.remoteSearched.value)
        assertNull(viewModel.remoteError.value)
    }

    @Test
    fun searchRemote_setsErrorMessageWhenAllApisFail() = runTest {
        fakeGoogleApi.shouldThrow = true
        fakeOpenLibraryApi.shouldThrow = true

        viewModel.onQueryChange("Inexistant")
        viewModel.searchRemote()
        advanceUntilIdle()

        assertFalse(viewModel.isSearchingRemote.value)
        assertTrue(viewModel.remoteSearched.value)
        assertNotNull(viewModel.remoteError.value)
    }

    @Test
    fun onQueryChangeBlank_cancelsInFlightRemoteSearch() = runTest {
        fakeGoogleApi.responseToReturn = GoogleBooksResponse(
            items = listOf(
                GoogleBookItem(
                    id = "1",
                    volumeInfo = GoogleVolumeInfo(title = "Stale Result")
                )
            )
        )

        viewModel.onQueryChange("Stale")
        viewModel.searchRemote()
        assertTrue(viewModel.isSearchingRemote.value)

        // Clearing query before coroutine executes must cancel it cleanly
        viewModel.onQueryChange("")
        advanceUntilIdle()

        assertFalse(viewModel.isSearchingRemote.value)
        assertFalse(viewModel.remoteSearched.value)
        assertTrue(viewModel.remoteResults.value.isEmpty())
        assertNull(viewModel.remoteError.value)
    }
}
