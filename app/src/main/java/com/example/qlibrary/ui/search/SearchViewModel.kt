package com.example.qlibrary.ui.search

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.qlibrary.data.local.entity.Book
import com.example.qlibrary.data.local.relation.BookWithShelves
import com.example.qlibrary.data.repository.BookRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@OptIn(FlowPreview::class, ExperimentalCoroutinesApi::class)
class SearchViewModel(
    private val bookRepository: BookRepository,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO
) : ViewModel() {

    private val _query = MutableStateFlow("")
    private val _remoteResults = MutableStateFlow<List<Book>>(emptyList())
    private val _isSearchingRemote = MutableStateFlow(false)
    private val _remoteSearched = MutableStateFlow(false)
    private val _remoteError = MutableStateFlow<String?>(null)
    private var remoteSearchJob: Job? = null

    val query: StateFlow<String> = _query.asStateFlow()

    val localResults: StateFlow<List<BookWithShelves>> = _query
        .map { it.trim() }
        .debounce(200L)
        .distinctUntilChanged()
        .flatMapLatest { q ->
            if (q.isEmpty()) {
                flowOf(emptyList())
            } else {
                bookRepository.getFilteredBooks(searchQuery = q)
            }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = emptyList()
        )

    val remoteResults: StateFlow<List<Book>> = _remoteResults.asStateFlow()
    val isSearchingRemote: StateFlow<Boolean> = _isSearchingRemote.asStateFlow()
    val remoteSearched: StateFlow<Boolean> = _remoteSearched.asStateFlow()
    val remoteError: StateFlow<String?> = _remoteError.asStateFlow()

    fun onQueryChange(newQuery: String) {
        _query.value = newQuery
        if (newQuery.isBlank()) {
            remoteSearchJob?.cancel()
            remoteSearchJob = null
            _isSearchingRemote.value = false
            _remoteResults.value = emptyList()
            _remoteSearched.value = false
            _remoteError.value = null
        }
    }

    fun searchRemote() {
        val currentQuery = _query.value.trim()
        if (currentQuery.isEmpty()) return

        remoteSearchJob?.cancel()
        _isSearchingRemote.value = true
        _remoteError.value = null

        var launchedJob: Job? = null
        launchedJob = viewModelScope.launch {
            try {
                val results = withContext(ioDispatcher) {
                    bookRepository.searchRemoteBooks(currentQuery)
                }
                _remoteResults.value = results
                _remoteSearched.value = true
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _remoteError.value = "Erreur réseau : ${e.message ?: "impossible de rechercher"}"
                _remoteSearched.value = true
            } finally {
                if (remoteSearchJob === launchedJob) {
                    _isSearchingRemote.value = false
                }
            }
        }
        remoteSearchJob = launchedJob
    }
}
