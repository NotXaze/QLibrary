package com.example.qlibrary.ui.library

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.qlibrary.data.local.entity.BookCollection
import com.example.qlibrary.data.local.entity.ReadingStatus
import com.example.qlibrary.data.local.entity.Shelf
import com.example.qlibrary.data.local.relation.BookWithShelves
import com.example.qlibrary.data.repository.BookRepository
import com.example.qlibrary.data.repository.SortOrder
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class LibraryFilterState(
    val selectedStatus: ReadingStatus? = null,
    val selectedShelfId: Long? = null,
    val selectedCollectionId: Long? = null,
    val selectedSeries: String? = null,
    val sortOrder: SortOrder = SortOrder.DATE_ADDED_DESC
)

data class LibraryUiState(
    val books: List<BookWithShelves> = emptyList(),
    val shelves: List<Shelf> = emptyList(),
    val collections: List<BookCollection> = emptyList(),
    val filter: LibraryFilterState = LibraryFilterState(),
    val isGridView: Boolean = false,
    val selectedBookIds: Set<Long> = emptySet(),
    val snackbarMessage: String? = null,
    val isLoading: Boolean = true
) {
    val isSelectionMode: Boolean
        get() = selectedBookIds.isNotEmpty()
}

@OptIn(ExperimentalCoroutinesApi::class)
class LibraryViewModel(
    private val bookRepository: BookRepository
) : ViewModel() {

    private val _filter = MutableStateFlow(LibraryFilterState())
    private val _isGridView = MutableStateFlow(false)
    private val _selectedBookIds = MutableStateFlow<Set<Long>>(emptySet())
    private val _snackbarMessage = MutableStateFlow<String?>(null)

    private val filteredBooks = _filter.flatMapLatest { f ->
        bookRepository.getFilteredBooks(
            status = f.selectedStatus,
            shelfId = f.selectedShelfId,
            collectionId = f.selectedCollectionId,
            seriesName = f.selectedSeries,
            sortOrder = f.sortOrder
        )
    }

    private val viewFlags = combine(
        _filter,
        _isGridView,
        _selectedBookIds,
        _snackbarMessage
    ) { filter, isGrid, selectedIds, snackbar ->
        ViewFlags(filter, isGrid, selectedIds, snackbar)
    }

    private data class ViewFlags(
        val filter: LibraryFilterState,
        val isGridView: Boolean,
        val selectedBookIds: Set<Long>,
        val snackbarMessage: String?
    )

    val uiState: StateFlow<LibraryUiState> = combine(
        filteredBooks,
        bookRepository.getAllShelves(),
        bookRepository.getAllCollections(),
        viewFlags
    ) { books, shelves, collections, flags ->
        val visibleIds = books.mapTo(HashSet()) { it.book.id }
        val validSelection = flags.selectedBookIds.intersect(visibleIds)
        LibraryUiState(
            books = books,
            shelves = shelves,
            collections = collections,
            filter = flags.filter,
            isGridView = flags.isGridView,
            selectedBookIds = validSelection,
            snackbarMessage = flags.snackbarMessage,
            isLoading = false
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = LibraryUiState()
    )

    fun setStatusFilter(status: ReadingStatus?) {
        _filter.update { it.copy(selectedStatus = status) }
    }

    fun setShelfFilter(shelfId: Long?) {
        _filter.update { it.copy(selectedShelfId = shelfId) }
    }

    fun setCollectionFilter(collectionId: Long?) {
        _filter.update { it.copy(selectedCollectionId = collectionId) }
    }

    fun setSeriesFilter(series: String?) {
        val normalized = series?.trim()?.ifEmpty { null }
        _filter.update { it.copy(selectedSeries = normalized) }
    }

    fun setSortOrder(sortOrder: SortOrder) {
        _filter.update { it.copy(sortOrder = sortOrder) }
    }

    fun clearFilters() {
        _filter.update { LibraryFilterState(sortOrder = it.sortOrder) }
    }

    fun toggleViewMode() {
        _isGridView.update { !it }
    }

    fun deleteBook(bookId: Long) {
        if (bookId <= 0L) return
        viewModelScope.launch {
            try {
                bookRepository.deleteBookById(bookId)
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                _snackbarMessage.value = "Impossible de supprimer ce livre"
            }
        }
    }

    fun toggleBookSelection(bookId: Long) {
        val visibleIds = uiState.value.books.mapTo(HashSet()) { it.book.id }
        _selectedBookIds.update { current ->
            val valid = current.intersect(visibleIds)
            if (bookId in valid) valid - bookId else valid + bookId
        }
    }

    fun selectAllVisible() {
        val visibleIds = uiState.value.books.mapTo(HashSet()) { it.book.id }
        _selectedBookIds.update { current ->
            val valid = current.intersect(visibleIds)
            if (valid.size == visibleIds.size && visibleIds.isNotEmpty()) {
                emptySet()
            } else {
                visibleIds
            }
        }
    }

    fun clearSelection() {
        _selectedBookIds.value = emptySet()
    }

    fun clearSnackbar() {
        _snackbarMessage.value = null
    }

    fun updateSelectedBooksStatus(status: ReadingStatus, statusLabel: String) {
        val ids = uiState.value.selectedBookIds.toList()
        if (ids.isEmpty()) return
        viewModelScope.launch {
            try {
                bookRepository.updateBooksReadingStatus(ids, status)
                _selectedBookIds.value = emptySet()
                _snackbarMessage.value = "${ids.size} livre${if (ids.size > 1) "s" else ""} passé${if (ids.size > 1) "s" else ""} en « $statusLabel »"
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                _snackbarMessage.value = "Impossible de mettre à jour le statut"
            }
        }
    }

    fun addSelectedBooksToShelves(shelfIds: List<Long>) {
        val ids = uiState.value.selectedBookIds.toList()
        val distinctShelfIds = shelfIds.distinct()
        if (ids.isEmpty() || distinctShelfIds.isEmpty()) return
        viewModelScope.launch {
            try {
                bookRepository.addBooksToShelves(ids, distinctShelfIds)
                _selectedBookIds.value = emptySet()
                _snackbarMessage.value = "${ids.size} livre${if (ids.size > 1) "s" else ""} ajouté${if (ids.size > 1) "s" else ""} aux étagères"
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                _snackbarMessage.value = "Impossible d'ajouter aux étagères"
            }
        }
    }

    fun createShelf(name: String, colorHex: String?) {
        val trimmed = name.trim()
        if (trimmed.isEmpty()) return
        viewModelScope.launch {
            try {
                val existing = bookRepository.getShelfByName(trimmed)
                if (existing == null) {
                    bookRepository.insertShelf(Shelf(name = trimmed, colorHex = colorHex))
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                _snackbarMessage.value = "Impossible de créer l'étagère"
            }
        }
    }

    fun setSelectedBooksCollection(collectionId: Long?, collectionName: String?) {
        val ids = uiState.value.selectedBookIds.toList()
        if (ids.isEmpty()) return
        viewModelScope.launch {
            try {
                bookRepository.setBooksCollection(ids, collectionId)
                _selectedBookIds.value = emptySet()
                _snackbarMessage.value = if (collectionName != null) {
                    "${ids.size} livre${if (ids.size > 1) "s" else ""} ajouté${if (ids.size > 1) "s" else ""} à « $collectionName »"
                } else {
                    "Collection retirée de ${ids.size} livre${if (ids.size > 1) "s" else ""}"
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                _snackbarMessage.value = "Impossible de modifier la collection"
            }
        }
    }

    fun createAndAssignSelectedToCollection(name: String, colorHex: String?) {
        val trimmed = name.trim()
        val ids = uiState.value.selectedBookIds.toList()
        if (trimmed.isEmpty() || ids.isEmpty()) return
        viewModelScope.launch {
            try {
                val existing = bookRepository.getCollectionByName(trimmed)
                val collectionId = existing?.collectionId ?: bookRepository.insertCollection(
                    BookCollection(name = trimmed, colorHex = colorHex)
                )
                bookRepository.setBooksCollection(ids, collectionId)
                _selectedBookIds.value = emptySet()
                _snackbarMessage.value = "${ids.size} livre${if (ids.size > 1) "s" else ""} ajouté${if (ids.size > 1) "s" else ""} à « $trimmed »"
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                _snackbarMessage.value = "Impossible d'assigner la collection"
            }
        }
    }

    fun deleteSelectedBooks() {
        val ids = uiState.value.selectedBookIds.toList()
        if (ids.isEmpty()) return
        viewModelScope.launch {
            try {
                bookRepository.deleteBooksByIds(ids)
                _selectedBookIds.value = emptySet()
                _snackbarMessage.value = "${ids.size} livre${if (ids.size > 1) "s" else ""} supprimé${if (ids.size > 1) "s" else ""}"
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                _snackbarMessage.value = "Impossible de supprimer la sélection"
            }
        }
    }
}
