package com.example.qlibrary.di

import android.content.Context
import com.example.qlibrary.data.local.AppDatabase
import com.example.qlibrary.data.local.entity.Book
import com.example.qlibrary.data.preferences.UserPreferencesRepository
import com.example.qlibrary.data.remote.NetworkClient
import com.example.qlibrary.data.repository.BookRepository
import com.example.qlibrary.util.AppUpdateManager
import com.example.qlibrary.util.CoverImageStorage
import com.example.qlibrary.util.WifiSyncManager
import com.example.qlibrary.widget.ShelfWidgetUpdater

data class PendingBookDraft(
    val book: Book,
    val shelfIds: Set<Long> = emptySet()
)

class AppContainer(context: Context) {
    private val appContext = context.applicationContext
    private val draftLock = Any()
    private var _pendingDraft: PendingBookDraft? = null
    private var _pendingShelfIdsOnly: Set<Long> = emptySet()

    val database: AppDatabase by lazy {
        AppDatabase.getInstance(appContext)
    }

    val bookRepository: BookRepository by lazy {
        BookRepository(
            bookDao = database.bookDao(),
            shelfDao = database.shelfDao(),
            googleBooksApi = NetworkClient.googleBooksApi,
            openLibraryApi = NetworkClient.openLibraryApi,
            collectionDao = database.collectionDao(),
            bnfApi = NetworkClient.bnfApi,
            onDataChanged = {
                ShelfWidgetUpdater.updateAllWidgets(appContext)
            },
            onBookDeleted = { book ->
                CoverImageStorage.deleteIfLocalCover(appContext, book.coverUrl)
            },
            onPersistCover = { coverUrl ->
                CoverImageStorage.downloadAndSave(appContext, coverUrl) ?: coverUrl
            }
        )
    }

    val userPreferencesRepository: UserPreferencesRepository by lazy {
        UserPreferencesRepository(appContext)
    }

    private val wifiSyncManagerLazy = lazy {
        WifiSyncManager(appContext, bookRepository)
    }

    val wifiSyncManager: WifiSyncManager
        get() = wifiSyncManagerLazy.value

    private val appUpdateManagerLazy = lazy {
        AppUpdateManager(
            context = appContext,
            gitHubApi = NetworkClient.gitHubApi,
            downloadClient = NetworkClient.downloadOkHttpClient,
            preferencesRepository = userPreferencesRepository
        )
    }

    val appUpdateManager: AppUpdateManager
        get() = appUpdateManagerLazy.value

    /**
     * Temporary in-memory holder to pass a scanned or remote-fetched Book
     * object to the BookEditScreen without cramming large strings/descriptions
     * into a Navigation key.
     *
     * Prefer [stagePendingBookDraft] and [consumePendingBookDraft] for atomic
     * one-shot handoff.
     */
    var pendingBookDraft: Book?
        get() = synchronized(draftLock) { _pendingDraft?.book }
        set(value) = synchronized(draftLock) {
            _pendingDraft = value?.let {
                PendingBookDraft(it, _pendingDraft?.shelfIds ?: _pendingShelfIdsOnly)
            }
            if (value == null) {
                _pendingShelfIdsOnly = emptySet()
            }
        }

    var pendingShelfIds: Set<Long>
        get() = synchronized(draftLock) { _pendingDraft?.shelfIds ?: _pendingShelfIdsOnly }
        set(value) = synchronized(draftLock) {
            val current = _pendingDraft
            if (current != null) {
                _pendingDraft = current.copy(shelfIds = value)
            } else {
                _pendingShelfIdsOnly = value
            }
        }

    fun stagePendingBookDraft(book: Book, shelfIds: Set<Long> = emptySet()) {
        synchronized(draftLock) {
            _pendingDraft = PendingBookDraft(book = book, shelfIds = shelfIds)
            _pendingShelfIdsOnly = shelfIds
        }
    }

    fun consumePendingBookDraft(): PendingBookDraft? = synchronized(draftLock) {
        val current = _pendingDraft
        _pendingDraft = null
        _pendingShelfIdsOnly = emptySet()
        current
    }

    fun clearPendingBookDraft() {
        synchronized(draftLock) {
            _pendingDraft = null
            _pendingShelfIdsOnly = emptySet()
        }
    }

    fun deleteLocalCover(coverUrl: String?) {
        CoverImageStorage.deleteIfLocalCover(appContext, coverUrl)
    }

    fun stopActiveServices() {
        if (wifiSyncManagerLazy.isInitialized()) {
            wifiSyncManagerLazy.value.stop()
        }
        if (appUpdateManagerLazy.isInitialized()) {
            appUpdateManagerLazy.value.stop()
        }
    }
}
