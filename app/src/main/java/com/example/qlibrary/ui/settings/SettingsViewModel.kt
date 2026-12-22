package com.example.qlibrary.ui.settings

import android.content.ContentResolver
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.qlibrary.data.local.entity.Book
import com.example.qlibrary.data.local.entity.BookCollection
import com.example.qlibrary.data.local.entity.ReadingStatus
import com.example.qlibrary.data.local.entity.Shelf
import com.example.qlibrary.data.preferences.ThemeMode
import com.example.qlibrary.data.preferences.UserPreferences
import com.example.qlibrary.data.preferences.UserPreferencesRepository
import com.example.qlibrary.data.repository.BookRepository
import com.example.qlibrary.util.AppUpdateManager
import com.example.qlibrary.util.AppUpdateState
import com.example.qlibrary.util.DiscoveredPeer
import com.example.qlibrary.util.WifiSyncManager
import com.example.qlibrary.util.WifiSyncState
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.util.Locale
import kotlin.math.roundToInt

data class TopAuthorStat(
    val name: String,
    val bookCount: Int
)

data class LibraryStats(
    val totalBooks: Int = 0,
    val readBooks: Int = 0,
    val readingBooks: Int = 0,
    val onHoldBooks: Int = 0,
    val toReadBooks: Int = 0,
    val totalShelves: Int = 0,
    val totalCollections: Int = 0,
    val totalPagesRead: Int = 0,
    val totalPages: Int = 0,
    val averageRating: Float? = null,
    val ratedBooksCount: Int = 0,
    val readThisYear: Int = 0,
    val distinctAuthorsCount: Int = 0,
    val topAuthor: TopAuthorStat? = null
) {
    val completionRate: Float
        get() = if (totalBooks <= 0) 0f else (readBooks.toFloat() / totalBooks).coerceIn(0f, 1f)

    val completionPercent: Int
        get() = (completionRate * 100f).roundToInt()

    val pagesCompletionRate: Float
        get() = if (totalPages <= 0) 0f else (totalPagesRead.toFloat() / totalPages).coerceIn(0f, 1f)
}

internal fun computeLibraryStats(
    books: List<Book>,
    shelvesCount: Int,
    collectionsCount: Int,
    currentYear: Int = LocalDate.now().year,
    zoneId: ZoneId = ZoneId.systemDefault()
): LibraryStats {
    if (books.isEmpty()) {
        return LibraryStats(
            totalShelves = shelvesCount,
            totalCollections = collectionsCount
        )
    }

    var readBooks = 0
    var readingBooks = 0
    var onHoldBooks = 0
    var toReadBooks = 0
    var totalPagesRead = 0
    var totalPages = 0
    var ratingSum = 0
    var ratedBooksCount = 0
    var readThisYear = 0

    val authorCounts = mutableMapOf<String, Int>()
    val authorDisplayNames = mutableMapOf<String, String>()

    for (book in books) {
        when (book.readingStatus) {
            ReadingStatus.READ -> readBooks++
            ReadingStatus.READING -> readingBooks++
            ReadingStatus.ON_HOLD -> onHoldBooks++
            ReadingStatus.TO_READ -> toReadBooks++
        }

        val pageCount = book.pageCount.coerceAtLeast(0)
        totalPages += pageCount
        totalPagesRead += when {
            book.readingStatus == ReadingStatus.READ && pageCount > 0 -> pageCount
            pageCount > 0 -> book.currentPage.coerceIn(0, pageCount)
            else -> book.currentPage.coerceAtLeast(0)
        }

        if (book.userRating in 1..5) {
            ratingSum += book.userRating
            ratedBooksCount++
        }

        if (book.readingStatus == ReadingStatus.READ && book.finishDate != null) {
            val finishYear = Instant.ofEpochMilli(book.finishDate).atZone(zoneId).year
            if (finishYear == currentYear) {
                readThisYear++
            }
        }

        val uniqueBookAuthors = book.authors
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .distinctBy { it.lowercase(Locale.ROOT) }

        for (author in uniqueBookAuthors) {
            val key = author.lowercase(Locale.ROOT)
            authorCounts[key] = (authorCounts[key] ?: 0) + 1
            authorDisplayNames.putIfAbsent(key, author)
        }
    }

    val topAuthorEntry = authorCounts.entries
        .filter { it.value >= 2 }
        .sortedWith(compareByDescending<Map.Entry<String, Int>> { it.value }.thenBy { it.key })
        .firstOrNull()

    val topAuthor = topAuthorEntry?.let { entry ->
        TopAuthorStat(
            name = authorDisplayNames[entry.key] ?: entry.key,
            bookCount = entry.value
        )
    }

    return LibraryStats(
        totalBooks = books.size,
        readBooks = readBooks,
        readingBooks = readingBooks,
        onHoldBooks = onHoldBooks,
        toReadBooks = toReadBooks,
        totalShelves = shelvesCount,
        totalCollections = collectionsCount,
        totalPagesRead = totalPagesRead,
        totalPages = totalPages,
        averageRating = if (ratedBooksCount > 0) ratingSum.toFloat() / ratedBooksCount else null,
        ratedBooksCount = ratedBooksCount,
        readThisYear = readThisYear,
        distinctAuthorsCount = authorCounts.size,
        topAuthor = topAuthor
    )
}

data class SettingsUiState(
    val preferences: UserPreferences = UserPreferences(),
    val stats: LibraryStats = LibraryStats(),
    val isExporting: Boolean = false,
    val isImporting: Boolean = false,
    val csvMessage: String? = null
)

class SettingsViewModel(
    private val preferencesRepository: UserPreferencesRepository,
    private val bookRepository: BookRepository,
    private val wifiSyncManager: WifiSyncManager? = null,
    private val appUpdateManager: AppUpdateManager? = null,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO
) : ViewModel() {

    val wifiSyncState: StateFlow<WifiSyncState> =
        wifiSyncManager?.state ?: MutableStateFlow(WifiSyncState()).asStateFlow()

    val updateState: StateFlow<AppUpdateState> =
        appUpdateManager?.state ?: MutableStateFlow<AppUpdateState>(AppUpdateState.Idle).asStateFlow()

    private val isExporting = MutableStateFlow(false)
    private val isImporting = MutableStateFlow(false)
    private val csvMessage = MutableStateFlow<String?>(null)

    val uiState: StateFlow<SettingsUiState> = combine(
        preferencesRepository.userPreferences,
        bookRepository.getAllBooks(),
        bookRepository.getAllShelves(),
        bookRepository.getAllCollections(),
        isExporting,
        isImporting,
        csvMessage
    ) { values ->
        @Suppress("UNCHECKED_CAST")
        val prefs = values[0] as UserPreferences
        @Suppress("UNCHECKED_CAST")
        val books = values[1] as List<Book>
        @Suppress("UNCHECKED_CAST")
        val shelves = values[2] as List<Shelf>
        @Suppress("UNCHECKED_CAST")
        val collections = values[3] as List<BookCollection>
        val exporting = values[4] as Boolean
        val importing = values[5] as Boolean
        val message = values[6] as String?

        val stats = computeLibraryStats(
            books = books,
            shelvesCount = shelves.size,
            collectionsCount = collections.size
        )
        SettingsUiState(
            preferences = prefs,
            stats = stats,
            isExporting = exporting,
            isImporting = importing,
            csvMessage = message
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = SettingsUiState()
    )

    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch {
            preferencesRepository.setThemeMode(mode)
        }
    }

    fun setDynamicColor(enabled: Boolean) {
        viewModelScope.launch {
            preferencesRepository.setDynamicColor(enabled)
        }
    }

    fun exportCsv(contentResolver: ContentResolver, uri: Uri) {
        if (isExporting.value || isImporting.value) return
        isExporting.value = true
        viewModelScope.launch {
            try {
                val (csvContent, count) = bookRepository.exportLibraryToCsv()
                withContext(ioDispatcher) {
                    contentResolver.openOutputStream(uri)?.use { stream ->
                        stream.write(csvContent.toByteArray(Charsets.UTF_8))
                        stream.flush()
                    } ?: error("Impossible d'ouvrir le fichier de destination.")
                }
                csvMessage.value = "Export réussi : $count livre(s) exporté(s)."
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                csvMessage.value = "Erreur lors de l'export : ${e.message ?: "inconnue"}"
            } finally {
                isExporting.value = false
            }
        }
    }

    fun importCsv(contentResolver: ContentResolver, uri: Uri) {
        if (isExporting.value || isImporting.value) return
        isImporting.value = true
        viewModelScope.launch {
            try {
                val content = withContext(ioDispatcher) {
                    contentResolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)?.use {
                        it.readText()
                    } ?: error("Impossible de lire le fichier sélectionné.")
                }
                val result = bookRepository.importLibraryFromCsv(content)
                csvMessage.value = buildString {
                    append("Import terminé : ${result.importedCount} ajouté(s)")
                    if (result.skippedDuplicatesCount > 0) {
                        append(", ${result.skippedDuplicatesCount} doublon(s) ignoré(s)")
                    }
                    if (result.invalidRowsCount > 0) {
                        append(", ${result.invalidRowsCount} ligne(s) invalide(s)")
                    }
                    append(".")
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                csvMessage.value = "Erreur lors de l'import : ${e.message ?: "inconnue"}"
            } finally {
                isImporting.value = false
            }
        }
    }

    fun clearCsvMessage() {
        csvMessage.value = null
    }

    fun setWifiSyncEnabled(enabled: Boolean) {
        if (enabled) {
            wifiSyncManager?.start()
        } else {
            wifiSyncManager?.stop()
        }
    }

    fun syncWithPeer(peer: DiscoveredPeer) {
        wifiSyncManager?.syncWithPeer(peer)
    }

    fun clearWifiSyncMessages() {
        wifiSyncManager?.clearMessages()
    }

    fun checkForUpdates() {
        appUpdateManager?.checkForUpdates(manual = true)
    }

    fun openUpdateDialog() {
        appUpdateManager?.showUpdateDialog()
    }

    override fun onCleared() {
        wifiSyncManager?.stop()
        super.onCleared()
    }
}
