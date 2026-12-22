package com.example.qlibrary.ui.detail

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.qlibrary.data.local.entity.BookCollection
import com.example.qlibrary.data.local.entity.ReadingStatus
import com.example.qlibrary.data.local.entity.Shelf
import com.example.qlibrary.data.local.relation.BookWithShelves
import com.example.qlibrary.data.repository.BookRepository
import com.example.qlibrary.util.SpineColorExtractor
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale

data class BookDetailUiState(
    val bookWithShelves: BookWithShelves? = null,
    val allShelves: List<Shelf> = emptyList(),
    val allCollections: List<BookCollection> = emptyList(),
    val isLoading: Boolean = true
)

class BookDetailViewModel(
    private val bookId: Long,
    private val bookRepository: BookRepository,
    private val onDeleteLocalCover: (String?) -> Unit = {},
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO
) : ViewModel() {

    val uiState: StateFlow<BookDetailUiState> = combine(
        bookRepository.getBookWithShelves(bookId),
        bookRepository.getAllShelves(),
        bookRepository.getAllCollections()
    ) { bookWithShelves, shelves, collections ->
        BookDetailUiState(
            bookWithShelves = bookWithShelves,
            allShelves = shelves,
            allCollections = collections,
            isLoading = false
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = BookDetailUiState()
    )

    fun updateReadingStatus(status: ReadingStatus) {
        val current = uiState.value.bookWithShelves?.book ?: return
        val now = System.currentTimeMillis()
        val updated = when (status) {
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
        viewModelScope.launch {
            bookRepository.updateBook(updated)
        }
    }

    fun updateProgress(currentPage: Int, pageCount: Int) {
        val current = uiState.value.bookWithShelves?.book ?: return
        val safeTotal = pageCount.coerceAtLeast(0)
        val safeCurrent = if (safeTotal > 0) currentPage.coerceIn(0, safeTotal) else currentPage.coerceAtLeast(0)
        val now = System.currentTimeMillis()
        val newStatus = when {
            safeTotal > 0 && safeCurrent >= safeTotal -> ReadingStatus.READ
            safeCurrent > 0 && current.readingStatus == ReadingStatus.TO_READ -> ReadingStatus.READING
            else -> current.readingStatus
        }
        val updated = current.copy(
            currentPage = safeCurrent,
            pageCount = safeTotal,
            readingStatus = newStatus,
            startDate = if (newStatus == ReadingStatus.READING || newStatus == ReadingStatus.READ) {
                current.startDate ?: now
            } else current.startDate,
            finishDate = if (newStatus == ReadingStatus.READ) current.finishDate ?: now else current.finishDate
        )
        viewModelScope.launch {
            bookRepository.updateBook(updated)
        }
    }

    fun updateRating(rating: Int) {
        val current = uiState.value.bookWithShelves?.book ?: return
        val clamped = rating.coerceIn(0, 5)
        viewModelScope.launch {
            bookRepository.updateBook(current.copy(userRating = clamped))
        }
    }

    fun updateNotes(notes: String) {
        val current = uiState.value.bookWithShelves?.book ?: return
        val normalized = notes.trim().ifEmpty { null }
        viewModelScope.launch {
            bookRepository.updateBook(current.copy(userNotes = normalized))
        }
    }

    fun updateCoverUrl(coverUrl: String?) {
        val current = uiState.value.bookWithShelves?.book ?: return
        val normalized = coverUrl?.trim()?.ifEmpty { null }
        val previousCoverUrl = current.coverUrl?.trim()?.ifEmpty { null }
        if (previousCoverUrl == normalized) return
        viewModelScope.launch {
            try {
                bookRepository.updateBook(current.copy(coverUrl = normalized))
                if (previousCoverUrl != null) {
                    withContext(ioDispatcher) {
                        onDeleteLocalCover(previousCoverUrl)
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                // Keep previous cover intact if persistence fails
            }
        }
    }

    fun updateSpineColors(
        primaryHex: String,
        secondaryHex: String,
        spineStyle: String? = null,
        onUpdated: (() -> Unit)? = null
    ) {
        if (!SpineColorExtractor.isValidHex(primaryHex) || !SpineColorExtractor.isValidHex(secondaryHex)) {
            return
        }
        val current = uiState.value.bookWithShelves?.book ?: return
        val normalizedPrimary = primaryHex.trim().uppercase(Locale.ROOT)
        val normalizedSecondary = secondaryHex.trim().uppercase(Locale.ROOT)
        viewModelScope.launch {
            bookRepository.updateBook(
                current.copy(
                    spinePrimaryColor = normalizedPrimary,
                    spineSecondaryColor = normalizedSecondary,
                    spineStyle = spineStyle ?: current.spineStyle
                )
            )
            onUpdated?.invoke()
        }
    }

    fun updateShelves(selectedShelfIds: List<Long>) {
        val distinctIds = selectedShelfIds.distinct()
        viewModelScope.launch {
            bookRepository.setBookShelves(bookId, distinctIds)
        }
    }

    fun updateCollection(collectionId: Long?) {
        val current = uiState.value.bookWithShelves?.book ?: return
        val selectedName = collectionId?.let { id ->
            uiState.value.allCollections.find { it.collectionId == id }?.name
        }
        viewModelScope.launch {
            bookRepository.updateBook(
                current.copy(
                    collectionId = collectionId,
                    seriesName = selectedName
                )
            )
        }
    }

    fun createAndAssignCollection(name: String, colorHex: String?, onAssigned: (() -> Unit)? = null) {
        val trimmed = name.trim()
        val current = uiState.value.bookWithShelves?.book ?: return
        if (trimmed.isEmpty()) return
        viewModelScope.launch {
            val existing = bookRepository.getCollectionByName(trimmed)
            val collectionId = existing?.collectionId ?: bookRepository.insertCollection(
                BookCollection(name = trimmed, colorHex = colorHex)
            )
            bookRepository.updateBook(
                current.copy(
                    collectionId = collectionId,
                    seriesName = trimmed
                )
            )
            onAssigned?.invoke()
        }
    }

    fun createAndAssignShelf(name: String, colorHex: String?) {
        val trimmed = name.trim()
        if (trimmed.isEmpty()) return
        viewModelScope.launch {
            val existing = bookRepository.getShelfByName(trimmed)
            val shelfId = existing?.shelfId ?: bookRepository.insertShelf(
                Shelf(name = trimmed, colorHex = colorHex)
            )
            bookRepository.addBookToShelf(bookId, shelfId)
        }
    }

    fun deleteBook(onDeleted: () -> Unit) {
        viewModelScope.launch {
            bookRepository.deleteBookById(bookId)
            onDeleted()
        }
    }
}
