package com.example.qlibrary.ui.navigation

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoStories
import androidx.compose.material.icons.outlined.Bookmarks
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoStories
import androidx.compose.material.icons.rounded.Bookmarks
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarDefaults
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextOverflow
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.runtime.rememberNavBackStack
import androidx.navigation3.ui.NavDisplay
import com.example.qlibrary.data.local.entity.ReadingStatus
import com.example.qlibrary.di.AppContainer
import com.example.qlibrary.ui.components.AddBookOptionsSheet
import com.example.qlibrary.ui.components.AppUpdateDialog
import com.example.qlibrary.ui.detail.BookDetailScreen
import com.example.qlibrary.ui.detail.BookDetailViewModel
import com.example.qlibrary.ui.edit.BookEditScreen
import com.example.qlibrary.ui.edit.BookEditViewModel
import com.example.qlibrary.ui.library.LibraryScreen
import com.example.qlibrary.ui.library.LibraryViewModel
import com.example.qlibrary.ui.scanner.CameraScanScreen
import com.example.qlibrary.ui.scanner.ScannerViewModel
import com.example.qlibrary.ui.search.SearchScreen
import com.example.qlibrary.ui.search.SearchViewModel
import com.example.qlibrary.ui.settings.SettingsScreen
import com.example.qlibrary.ui.settings.SettingsViewModel
import com.example.qlibrary.ui.shelves.ShelvesScreen
import com.example.qlibrary.ui.shelves.ShelvesViewModel

private data class BottomTab(
    val route: QLibraryRoute,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
)

private val bottomTabs = listOf(
    BottomTab(
        route = QLibraryRoute.Library,
        label = "Bibliothèque",
        selectedIcon = Icons.Rounded.AutoStories,
        unselectedIcon = Icons.Outlined.AutoStories
    ),
    BottomTab(
        route = QLibraryRoute.Shelves,
        label = "Étagères",
        selectedIcon = Icons.Rounded.Bookmarks,
        unselectedIcon = Icons.Outlined.Bookmarks
    ),
    BottomTab(
        route = QLibraryRoute.Settings,
        label = "Paramètres",
        selectedIcon = Icons.Rounded.Settings,
        unselectedIcon = Icons.Outlined.Settings
    )
)

@Composable
fun QLibraryApp(
    appContainer: AppContainer,
    initialBookId: Long? = null,
    onInitialBookHandled: () -> Unit = {},
    initialShelfId: Long? = null,
    onInitialShelfHandled: () -> Unit = {},
    initialStatusFilter: ReadingStatus? = null,
    onInitialStatusFilterHandled: () -> Unit = {},
    initialOpenScanner: Boolean = false,
    onInitialOpenScannerHandled: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val backStack = rememberNavBackStack(QLibraryRoute.Library)

    fun popToRoot() {
        while (backStack.size > 1) {
            backStack.removeAt(backStack.lastIndex)
        }
    }

    fun popBack() {
        if (backStack.size > 1) {
            backStack.removeAt(backStack.lastIndex)
        }
    }

    LaunchedEffect(initialBookId) {
        if (initialBookId != null && initialBookId > 0L) {
            val target = QLibraryRoute.BookDetail(initialBookId)
            if (backStack.lastOrNull() != target) {
                popToRoot()
                backStack.add(target)
            }
            onInitialBookHandled()
        }
    }
    LaunchedEffect(initialOpenScanner) {
        if (initialOpenScanner) {
            popToRoot()
            backStack.add(QLibraryRoute.Scanner(sessionId = System.nanoTime()))
            onInitialOpenScannerHandled()
        }
    }
    val currentRoute = backStack.lastOrNull()
    var showAddBookSheet by remember { mutableStateOf(false) }

    val libraryViewModel: LibraryViewModel = viewModel(
        factory = singleArgFactory { LibraryViewModel(appContainer.bookRepository) }
    )
    val libraryUiState by libraryViewModel.uiState.collectAsStateWithLifecycle()
    val isLibrarySelectionMode = currentRoute == QLibraryRoute.Library && libraryUiState.isSelectionMode
    val showBottomBar = (currentRoute == QLibraryRoute.Library && !isLibrarySelectionMode) ||
        currentRoute == QLibraryRoute.Shelves ||
        currentRoute == QLibraryRoute.Settings
    val showFab = currentRoute == QLibraryRoute.Library && !isLibrarySelectionMode

    LaunchedEffect(initialShelfId) {
        if (initialShelfId != null && initialShelfId > 0L) {
            libraryViewModel.clearFilters()
            libraryViewModel.setShelfFilter(initialShelfId)
            popToRoot()
            onInitialShelfHandled()
        }
    }
    LaunchedEffect(initialStatusFilter) {
        if (initialStatusFilter != null) {
            libraryViewModel.clearFilters()
            libraryViewModel.setStatusFilter(initialStatusFilter)
            popToRoot()
            onInitialStatusFilterHandled()
        }
    }

    val shelvesViewModel: ShelvesViewModel = viewModel(
        factory = singleArgFactory { ShelvesViewModel(appContainer.bookRepository) }
    )
    val settingsViewModel: SettingsViewModel = viewModel(
        factory = singleArgFactory {
            SettingsViewModel(
                appContainer.userPreferencesRepository,
                appContainer.bookRepository,
                appContainer.wifiSyncManager,
                appContainer.appUpdateManager
            )
        }
    )

    val updateState by appContainer.appUpdateManager.state.collectAsStateWithLifecycle()
    LaunchedEffect(Unit) {
        appContainer.appUpdateManager.checkForUpdates(manual = false)
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        bottomBar = {
            if (showBottomBar) {
                NavigationBar(
                    containerColor = MaterialTheme.colorScheme.surfaceContainer,
                    contentColor = MaterialTheme.colorScheme.onSurface,
                    windowInsets = NavigationBarDefaults.windowInsets
                ) {
                    bottomTabs.forEach { tab ->
                        val selected = currentRoute == tab.route
                        NavigationBarItem(
                            selected = selected,
                            onClick = {
                                if (!selected) {
                                    popToRoot()
                                    if (tab.route != QLibraryRoute.Library) {
                                        backStack.add(tab.route)
                                    }
                                }
                            },
                            icon = {
                                Icon(
                                    imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                    contentDescription = tab.label
                                )
                            },
                            label = {
                                Text(
                                    text = tab.label,
                                    maxLines = 1,
                                    softWrap = false,
                                    overflow = TextOverflow.Ellipsis
                                )
                            },
                            colors = NavigationBarItemDefaults.colors(
                                selectedIconColor = MaterialTheme.colorScheme.onSecondaryContainer,
                                selectedTextColor = MaterialTheme.colorScheme.onSurface,
                                indicatorColor = MaterialTheme.colorScheme.secondaryContainer,
                                unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        )
                    }
                }
            }
        },
        floatingActionButton = {
            if (showFab) {
                ExtendedFloatingActionButton(
                    onClick = { showAddBookSheet = true },
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    icon = { Icon(Icons.Rounded.Add, contentDescription = null) },
                    text = { Text("Ajouter") }
                )
            }
        }
    ) { innerPadding ->
        val bottomPadding = innerPadding.calculateBottomPadding()
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(bottom = bottomPadding)
                .consumeWindowInsets(PaddingValues(bottom = bottomPadding))
        ) {
            NavDisplay(
                backStack = backStack,
                onBack = { popBack() },
                entryProvider = entryProvider {
                    entry<QLibraryRoute.Library> {
                        LibraryScreen(
                            viewModel = libraryViewModel,
                            onBookClick = { bookId ->
                                backStack.add(QLibraryRoute.BookDetail(bookId))
                            },
                            onSearchClick = {
                                backStack.add(QLibraryRoute.Search(sessionId = System.nanoTime()))
                            }
                        )
                    }

                    entry<QLibraryRoute.Shelves> {
                        ShelvesScreen(
                            viewModel = shelvesViewModel,
                            onShelfClick = { shelfId ->
                                libraryViewModel.clearFilters()
                                libraryViewModel.setShelfFilter(shelfId)
                                popToRoot()
                            },
                            onCollectionClick = { collectionId ->
                                libraryViewModel.clearFilters()
                                libraryViewModel.setCollectionFilter(collectionId)
                                popToRoot()
                            },
                            onToReadPileClick = {
                                libraryViewModel.clearFilters()
                                libraryViewModel.setStatusFilter(ReadingStatus.TO_READ)
                                popToRoot()
                            }
                        )
                    }

                    entry<QLibraryRoute.Settings> {
                        SettingsScreen(viewModel = settingsViewModel)
                    }

                    entry<QLibraryRoute.Search> { route ->
                        val searchViewModel: SearchViewModel = viewModel(
                            key = "search_${route.sessionId}",
                            factory = singleArgFactory { SearchViewModel(appContainer.bookRepository) }
                        )
                        SearchScreen(
                            viewModel = searchViewModel,
                            onNavigateBack = { popBack() },
                            onLocalBookClick = { bookId ->
                                backStack.add(QLibraryRoute.BookDetail(bookId))
                            },
                            onRemoteBookSelect = { book ->
                                val activeFilter = libraryViewModel.uiState.value.filter
                                appContainer.stagePendingBookDraft(
                                    book = book.copy(
                                        collectionId = book.collectionId ?: activeFilter.selectedCollectionId
                                    ),
                                    shelfIds = setOfNotNull(activeFilter.selectedShelfId)
                                )
                                backStack.add(
                                    QLibraryRoute.BookEdit(
                                        bookId = null,
                                        useDraft = true,
                                        sessionId = System.nanoTime()
                                    )
                                )
                            }
                        )
                    }

                    entry<QLibraryRoute.Scanner> { route ->
                        val scannerViewModel: ScannerViewModel = viewModel(
                            key = "scanner_${route.sessionId}",
                            factory = singleArgFactory { ScannerViewModel(appContainer.bookRepository) }
                        )
                        CameraScanScreen(
                            viewModel = scannerViewModel,
                            onNavigateToBookEdit = { book ->
                                val activeFilter = libraryViewModel.uiState.value.filter
                                appContainer.stagePendingBookDraft(
                                    book = book.copy(
                                        collectionId = book.collectionId ?: activeFilter.selectedCollectionId
                                    ),
                                    shelfIds = setOfNotNull(activeFilter.selectedShelfId)
                                )
                                popBack()
                                backStack.add(
                                    QLibraryRoute.BookEdit(
                                        bookId = null,
                                        useDraft = true,
                                        sessionId = System.nanoTime()
                                    )
                                )
                            },
                            onNavigateToBookDetail = { bookId ->
                                popBack()
                                backStack.add(QLibraryRoute.BookDetail(bookId))
                            },
                            onNavigateBack = { popBack() }
                        )
                    }

                    entry<QLibraryRoute.BookDetail> { route ->
                        val detailViewModel: BookDetailViewModel = viewModel(
                            key = "detail_${route.bookId}",
                            factory = singleArgFactory {
                                BookDetailViewModel(
                                    bookId = route.bookId,
                                    bookRepository = appContainer.bookRepository,
                                    onDeleteLocalCover = appContainer::deleteLocalCover
                                )
                            }
                        )
                        BookDetailScreen(
                            viewModel = detailViewModel,
                            onNavigateBack = { popBack() },
                            onEditClick = { bookId ->
                                backStack.add(
                                    QLibraryRoute.BookEdit(
                                        bookId = bookId,
                                        useDraft = false,
                                        sessionId = System.nanoTime()
                                    )
                                )
                            }
                        )
                    }

                    entry<QLibraryRoute.BookEdit> { route ->
                        val editKey = "edit_${route.bookId ?: "new"}_${route.sessionId}"
                        val editViewModel: BookEditViewModel = viewModel(
                            key = editKey,
                            factory = singleArgFactory {
                                val stagedDraft = if (route.useDraft) {
                                    appContainer.consumePendingBookDraft()
                                } else {
                                    null
                                }
                                BookEditViewModel(
                                    bookRepository = appContainer.bookRepository,
                                    bookId = route.bookId,
                                    initialBook = stagedDraft?.book,
                                    initialShelfIds = stagedDraft?.shelfIds ?: emptySet(),
                                    onDeleteLocalCover = appContainer::deleteLocalCover
                                )
                            }
                        )
                        DisposableEffect(editKey) {
                            onDispose {
                                if (backStack.none { it == route }) {
                                    editViewModel.discardUnsavedChanges()
                                }
                            }
                        }
                        BookEditScreen(
                            viewModel = editViewModel,
                            onNavigateBack = {
                                appContainer.clearPendingBookDraft()
                                editViewModel.discardUnsavedChanges()
                                popBack()
                            },
                            onBookSaved = { savedId ->
                                appContainer.clearPendingBookDraft()
                                popBack()
                                if (route.bookId == null) {
                                    backStack.add(QLibraryRoute.BookDetail(savedId))
                                }
                            }
                        )
                    }
                }
            )
        }
    }

    if (showAddBookSheet) {
        AddBookOptionsSheet(
            onDismiss = { showAddBookSheet = false },
            onScanIsbn = {
                showAddBookSheet = false
                backStack.add(QLibraryRoute.Scanner(sessionId = System.nanoTime()))
            },
            onSearchOnline = {
                showAddBookSheet = false
                backStack.add(QLibraryRoute.Search(sessionId = System.nanoTime()))
            },
            onAddManually = {
                showAddBookSheet = false
                appContainer.clearPendingBookDraft()
                backStack.add(
                    QLibraryRoute.BookEdit(
                        bookId = null,
                        useDraft = false,
                        sessionId = System.nanoTime()
                    )
                )
            }
        )
    }

    AppUpdateDialog(
        updateState = updateState,
        onDownload = appContainer.appUpdateManager::downloadUpdate,
        onCancelDownload = appContainer.appUpdateManager::cancelDownload,
        onDismiss = appContainer.appUpdateManager::dismissDialog
    )
}

private inline fun <reified VM : ViewModel> singleArgFactory(
    crossinline creator: () -> VM
): ViewModelProvider.Factory = object : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        require(modelClass.isAssignableFrom(VM::class.java)) {
            "Unknown ViewModel class: ${modelClass.name}"
        }
        return creator() as T
    }
}
