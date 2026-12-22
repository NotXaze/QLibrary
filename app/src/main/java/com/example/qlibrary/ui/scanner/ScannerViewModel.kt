package com.example.qlibrary.ui.scanner

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.qlibrary.data.local.entity.Book
import com.example.qlibrary.data.repository.BookRepository
import com.example.qlibrary.data.repository.IsbnFetchResult
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

sealed interface ScannerUiState {
    object Idle : ScannerUiState
    data class ProcessingIsbn(val isbn: String) : ScannerUiState
    data class DuplicateFound(val isbn: String, val existingBook: Book) : ScannerUiState
    data class FetchingMetadata(val isbn: String) : ScannerUiState
    data class Success(val book: Book, val source: String) : ScannerUiState
    data class ManualFallback(val book: Book, val message: String) : ScannerUiState
}

class ScannerViewModel(
    private val bookRepository: BookRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow<ScannerUiState>(ScannerUiState.Idle)
    val uiState: StateFlow<ScannerUiState> = _uiState.asStateFlow()

    private val _errorMessage = MutableStateFlow<String?>(null)
    val errorMessage: StateFlow<String?> = _errorMessage.asStateFlow()

    private var activeLookupJob: Job? = null

    fun onIsbnDetected(scannedIsbn: String) {
        val cleaned = IsbnValidator.cleanIsbn(scannedIsbn)
        if (cleaned.isEmpty()) return

        // Prevent re-processing while already processing, fetching, or transitioning
        if (_uiState.value != ScannerUiState.Idle) {
            return
        }

        _uiState.value = ScannerUiState.ProcessingIsbn(cleaned)
        activeLookupJob?.cancel()
        activeLookupJob = viewModelScope.launch {
            try {
                val localBook = bookRepository.findLocalBookByIsbn(cleaned)
                if (localBook != null) {
                    _uiState.value = ScannerUiState.DuplicateFound(cleaned, localBook)
                } else {
                    performRemoteMetadataFetch(cleaned, ignoreDuplicate = false)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.value = ScannerUiState.ManualFallback(
                    book = createFallbackBook(cleaned),
                    message = "Impossible de récupérer les informations en ligne (${e.message ?: "erreur inconnue"}). Formulaire pré-rempli."
                )
            }
        }
    }

    fun fetchMetadataForIsbn(isbn: String, ignoreDuplicate: Boolean = false) {
        val cleaned = IsbnValidator.cleanIsbn(isbn)
        if (cleaned.isEmpty()) return

        activeLookupJob?.cancel()
        activeLookupJob = viewModelScope.launch {
            try {
                performRemoteMetadataFetch(cleaned, ignoreDuplicate = ignoreDuplicate)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.value = ScannerUiState.ManualFallback(
                    book = createFallbackBook(cleaned),
                    message = "Impossible de récupérer les informations en ligne (${e.message ?: "erreur inconnue"}). Formulaire pré-rempli."
                )
            }
        }
    }

    private suspend fun performRemoteMetadataFetch(isbn: String, ignoreDuplicate: Boolean) {
        _uiState.value = ScannerUiState.FetchingMetadata(isbn)
        when (val result = bookRepository.fetchBookByIsbn(isbn)) {
            is IsbnFetchResult.Success -> {
                _uiState.value = ScannerUiState.Success(result.book, result.source)
            }
            is IsbnFetchResult.AlreadyExists -> {
                if (ignoreDuplicate) {
                    // Create a copy without primary key for new entry
                    val copyBook = result.existingBook.copy(id = 0)
                    _uiState.value = ScannerUiState.Success(copyBook, "Copie locale")
                } else {
                    _uiState.value = ScannerUiState.DuplicateFound(isbn, result.existingBook)
                }
            }
            is IsbnFetchResult.NotFound -> {
                val fallbackBook = createFallbackBook(isbn)
                _uiState.value = ScannerUiState.ManualFallback(
                    book = fallbackBook,
                    message = "Aucune donnée en ligne trouvée pour l'ISBN $isbn. Formulaire pré-rempli."
                )
            }
            is IsbnFetchResult.Error -> {
                val fallbackBook = createFallbackBook(isbn)
                _uiState.value = ScannerUiState.ManualFallback(
                    book = fallbackBook,
                    message = "Impossible de récupérer les informations en ligne (${result.message}). Formulaire pré-rempli."
                )
            }
        }
    }

    fun onManualIsbnSubmit(rawIsbn: String) {
        val cleaned = IsbnValidator.cleanIsbn(rawIsbn)
        val hasValidStructure = (cleaned.length == 13 && cleaned.all { it.isDigit() }) ||
            (cleaned.length == 10 && cleaned.substring(0, 9).all { it.isDigit() })
        if (cleaned.isBlank() || !hasValidStructure) {
            _errorMessage.value = "Veuillez saisir un ISBN valide."
            return
        }
        _errorMessage.value = null
        onIsbnDetected(cleaned)
    }

    fun clearErrorMessage() {
        _errorMessage.value = null
    }

    fun resetState() {
        activeLookupJob?.cancel()
        activeLookupJob = null
        _uiState.value = ScannerUiState.Idle
    }

    private fun createFallbackBook(isbn: String): Book {
        val clean = IsbnValidator.cleanIsbn(isbn)
        return Book(
            isbn13 = if (clean.length == 13) clean else null,
            isbn10 = if (clean.length == 10) clean else null,
            title = "",
            authors = emptyList()
        )
    }
}
