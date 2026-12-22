package com.example.qlibrary.ui.edit

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.qlibrary.data.local.entity.Book
import com.example.qlibrary.data.local.entity.BookCollection
import com.example.qlibrary.data.local.entity.ReadingStatus
import com.example.qlibrary.data.local.entity.Shelf
import com.example.qlibrary.data.repository.BookRepository
import com.example.qlibrary.util.SpineColorExtractor
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale

data class BookEditUiState(
    val id: Long = 0,
    val title: String = "",
    val subtitle: String = "",
    val authorsText: String = "",
    val publisher: String = "",
    val publishedDate: String = "",
    val isbn13: String = "",
    val isbn10: String = "",
    val pageCountText: String = "",
    val currentPageText: String = "",
    val readingStatus: ReadingStatus = ReadingStatus.TO_READ,
    val seriesName: String = "",
    val seriesVolumeText: String = "",
    val coverUrl: String = "",
    val description: String = "",
    val userRating: Int = 0,
    val userNotes: String = "",
    val selectedShelfIds: Set<Long> = emptySet(),
    val addedAt: Long = System.currentTimeMillis(),
    val startDate: Long? = null,
    val finishDate: Long? = null,
    val spinePrimaryColor: String? = null,
    val spineSecondaryColor: String? = null,
    val spineStyle: String? = null,
    val collectionId: Long? = null,
    val isSaving: Boolean = false,
    val titleError: String? = null
)

class BookEditViewModel(
    private val bookRepository: BookRepository,
    private val bookId: Long? = null,
    private val initialBook: Book? = null,
    initialShelfIds: Set<Long> = emptySet(),
    private val onDeleteLocalCover: (String?) -> Unit = {},
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO
) : ViewModel() {

    private var persistedCoverUrl: String? = initialBook?.coverUrl?.trim()?.ifEmpty { null }
    private val sessionCoverUrls = linkedSetOf<String>()
    private var hasSaved = false

    private val _uiState = MutableStateFlow(
        initialBook?.toEditState(shelfIds = initialShelfIds)
            ?: BookEditUiState(selectedShelfIds = initialShelfIds)
    )
    val uiState: StateFlow<BookEditUiState> = _uiState.asStateFlow()

    val allShelves: StateFlow<List<Shelf>> = bookRepository.getAllShelves()
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = emptyList()
        )

    val allCollections: StateFlow<List<BookCollection>> = bookRepository.getAllCollections()
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = emptyList()
        )

    init {
        if (bookId != null && bookId > 0L) {
            viewModelScope.launch {
                val existing = bookRepository.getBookWithShelvesDirect(bookId)
                if (existing != null) {
                    persistedCoverUrl = existing.book.coverUrl?.trim()?.ifEmpty { null }
                    _uiState.value = existing.book.toEditState(
                        shelfIds = existing.shelves.map { it.shelfId }.toSet()
                    )
                }
            }
        }
    }

    fun updateField(transform: (BookEditUiState) -> BookEditUiState) {
        var newCover: String? = null
        _uiState.update { current ->
            val transformed = transform(current)
            newCover = transformed.coverUrl.trim().ifEmpty { null }
            if (transformed.title != current.title && current.titleError != null && transformed.title.isNotBlank()) {
                transformed.copy(titleError = null)
            } else {
                transformed
            }
        }
        val candidate = newCover
        if (candidate != null && candidate != persistedCoverUrl) {
            sessionCoverUrls.add(candidate)
        }
    }

    fun toggleShelf(shelfId: Long) {
        _uiState.update { current ->
            val updated = if (shelfId in current.selectedShelfIds) {
                current.selectedShelfIds - shelfId
            } else {
                current.selectedShelfIds + shelfId
            }
            current.copy(selectedShelfIds = updated)
        }
    }

    fun saveBook(onSaved: (Long) -> Unit) {
        val s = _uiState.value
        if (s.isSaving) return
        if (s.title.isBlank()) {
            _uiState.update { it.copy(titleError = "Le titre est obligatoire") }
            return
        }

        _uiState.update { it.copy(isSaving = true, titleError = null) }

        val authors = s.authorsText
            .split(",")
            .map { it.trim() }
            .filter { it.isNotEmpty() }

        val pageCount = s.pageCountText.trim().toIntOrNull()?.coerceAtLeast(0) ?: 0
        val rawCurrent = s.currentPageText.trim().toIntOrNull()?.coerceAtLeast(0) ?: 0
        val currentPage = if (pageCount > 0) rawCurrent.coerceAtMost(pageCount) else rawCurrent
        val volume = s.seriesVolumeText.trim().toIntOrNull()?.takeIf { it >= 0 }

        val now = System.currentTimeMillis()
        val resolvedStartDate = if (s.readingStatus == ReadingStatus.READING || s.readingStatus == ReadingStatus.READ) {
            s.startDate ?: now
        } else {
            s.startDate
        }
        val resolvedFinishDate = if (s.readingStatus == ReadingStatus.READ) {
            s.finishDate ?: now
        } else {
            s.finishDate
        }

        val normalizedPrimarySpine = s.spinePrimaryColor
            ?.trim()
            ?.takeIf { SpineColorExtractor.isValidHex(it) }
            ?.uppercase(Locale.ROOT)
        val normalizedSecondarySpine = s.spineSecondaryColor
            ?.trim()
            ?.takeIf { SpineColorExtractor.isValidHex(it) }
            ?.uppercase(Locale.ROOT)

        val book = Book(
            id = s.id,
            title = s.title.trim(),
            subtitle = s.subtitle.trim().ifEmpty { null },
            authors = authors,
            publisher = s.publisher.trim().ifEmpty { null },
            publishedDate = s.publishedDate.trim().ifEmpty { null },
            isbn13 = bookRepository.cleanIsbn(s.isbn13).ifEmpty { null },
            isbn10 = bookRepository.cleanIsbn(s.isbn10).ifEmpty { null },
            pageCount = pageCount,
            currentPage = currentPage,
            readingStatus = s.readingStatus,
            seriesName = s.seriesName.trim().ifEmpty { null },
            seriesVolume = volume,
            coverUrl = s.coverUrl.trim().ifEmpty { null },
            description = s.description.trim().ifEmpty { null },
            userRating = s.userRating.coerceIn(0, 5),
            userNotes = s.userNotes.trim().ifEmpty { null },
            startDate = resolvedStartDate,
            finishDate = resolvedFinishDate,
            addedAt = s.addedAt,
            spinePrimaryColor = normalizedPrimarySpine,
            spineSecondaryColor = normalizedSecondarySpine,
            spineStyle = s.spineStyle,
            collectionId = s.collectionId
        )

        viewModelScope.launch {
            try {
                val savedId = bookRepository.saveBookWithShelves(book, s.selectedShelfIds.toList())
                val savedCover = book.coverUrl
                val previousPersisted = persistedCoverUrl
                persistedCoverUrl = savedCover
                hasSaved = true

                val orphanCovers = buildSet {
                    if (!previousPersisted.isNullOrBlank() && previousPersisted != savedCover) {
                        add(previousPersisted)
                    }
                    sessionCoverUrls.filterTo(this) { it != savedCover }
                }
                sessionCoverUrls.clear()

                if (orphanCovers.isNotEmpty()) {
                    withContext(ioDispatcher + NonCancellable) {
                        orphanCovers.forEach { onDeleteLocalCover(it) }
                    }
                }

                _uiState.update { it.copy(id = savedId, isSaving = false) }
                onSaved(savedId)
            } catch (e: CancellationException) {
                _uiState.update { it.copy(isSaving = false) }
                throw e
            } catch (_: Exception) {
                _uiState.update { it.copy(isSaving = false) }
            }
        }
    }

    fun discardUnsavedChanges() {
        if (hasSaved) return
        val orphanCovers = sessionCoverUrls.filter { it != persistedCoverUrl }
        sessionCoverUrls.clear()
        if (orphanCovers.isEmpty()) return
        viewModelScope.launch(ioDispatcher + NonCancellable) {
            orphanCovers.forEach { onDeleteLocalCover(it) }
        }
    }

    override fun onCleared() {
        if (!hasSaved && sessionCoverUrls.isNotEmpty()) {
            val orphanCovers = sessionCoverUrls.filter { it != persistedCoverUrl }
            sessionCoverUrls.clear()
            orphanCovers.forEach { onDeleteLocalCover(it) }
        }
        super.onCleared()
    }

    private fun Book.toEditState(shelfIds: Set<Long> = emptySet()): BookEditUiState = BookEditUiState(
        id = id,
        title = title,
        subtitle = subtitle.orEmpty(),
        authorsText = authors.joinToString(", "),
        publisher = publisher.orEmpty(),
        publishedDate = publishedDate.orEmpty(),
        isbn13 = isbn13.orEmpty(),
        isbn10 = isbn10.orEmpty(),
        pageCountText = if (pageCount > 0) pageCount.toString() else "",
        currentPageText = if (currentPage > 0) currentPage.toString() else "",
        readingStatus = readingStatus,
        seriesName = seriesName.orEmpty(),
        seriesVolumeText = seriesVolume?.toString().orEmpty(),
        coverUrl = coverUrl.orEmpty(),
        description = description.orEmpty(),
        userRating = userRating,
        userNotes = userNotes.orEmpty(),
        selectedShelfIds = shelfIds,
        addedAt = addedAt,
        startDate = startDate,
        finishDate = finishDate,
        spinePrimaryColor = spinePrimaryColor,
        spineSecondaryColor = spineSecondaryColor,
        spineStyle = spineStyle,
        collectionId = collectionId
    )
}
