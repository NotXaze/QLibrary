package com.example.qlibrary.widget

import android.appwidget.AppWidgetManager
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.SwapVert
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import com.example.qlibrary.QLibraryApplication
import com.example.qlibrary.data.local.AppDatabase
import com.example.qlibrary.data.local.entity.Book
import com.example.qlibrary.data.local.entity.ReadingStatus
import com.example.qlibrary.data.preferences.ThemeMode
import com.example.qlibrary.data.preferences.UserPreferences
import com.example.qlibrary.ui.theme.QLibraryTheme
import com.example.qlibrary.util.SpineColorExtractor
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private enum class ConfigTab(val label: String) {
    APPEARANCE("Apparence"),
    CONTENT("Disposition")
}

internal sealed class ConfigShelfItem {
    abstract val key: String

    data class BookRow(val book: Book) : ConfigShelfItem() {
        override val key: String get() = "book_${book.id}"
    }

    data class BookendRow(
        val uid: Long,
        val style: ShelfBookendStyle
    ) : ConfigShelfItem() {
        override val key: String get() = "bookend_$uid"
    }
}

/**
 * Reconciles live Room book updates into an existing composer list in place:
 * preserves bookend UIDs, bookend positions, and custom book order while refreshing
 * book metadata (e.g. hydrated spine colors), dropping deleted books, and appending
 * newly added books at the end.
 */
internal fun reconcileConfigItems(
    existing: List<ConfigShelfItem>,
    latestBooks: List<Book>
): List<ConfigShelfItem> {
    val latestById = latestBooks.associateBy { it.id }
    val seenBookIds = HashSet<Long>(latestBooks.size)
    val result = ArrayList<ConfigShelfItem>(existing.size + 4)
    for (item in existing) {
        when (item) {
            is ConfigShelfItem.BookRow -> {
                val updated = latestById[item.book.id]
                if (updated != null && seenBookIds.add(updated.id)) {
                    result.add(if (updated == item.book) item else item.copy(book = updated))
                }
            }
            is ConfigShelfItem.BookendRow -> result.add(item)
        }
    }
    for (book in latestBooks) {
        if (seenBookIds.add(book.id)) {
            result.add(ConfigShelfItem.BookRow(book))
        }
    }
    return result
}

class ShelfWidgetConfigActivity : ComponentActivity() {

    private var appWidgetId: Int = AppWidgetManager.INVALID_APPWIDGET_ID

    @OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        setResult(RESULT_CANCELED)
        appWidgetId = intent?.extras?.getInt(
            AppWidgetManager.EXTRA_APPWIDGET_ID,
            AppWidgetManager.INVALID_APPWIDGET_ID
        ) ?: AppWidgetManager.INVALID_APPWIDGET_ID

        if (appWidgetId == AppWidgetManager.INVALID_APPWIDGET_ID) {
            finish()
            return
        }

        val initialConfig = ShelfWidgetPreferences.getConfig(this, appWidgetId)
        val appContainer = (application as QLibraryApplication).appContainer
        val repository = appContainer.bookRepository

        setContent {
            val prefs by appContainer.userPreferencesRepository.userPreferences
                .collectAsStateWithLifecycle(initialValue = UserPreferences())
            val darkTheme = when (prefs.themeMode) {
                ThemeMode.SYSTEM -> isSystemInDarkTheme()
                ThemeMode.LIGHT -> false
                ThemeMode.DARK -> true
            }

            QLibraryTheme(darkTheme = darkTheme, dynamicColor = prefs.dynamicColor) {
                // Nullable initial value prevents falsely treating a valid shelf as deleted before Room emits
                val shelvesWithBooksOrNull by repository
                    .getAllShelvesWithBooks()
                    .collectAsStateWithLifecycle(initialValue = null)
                val shelvesWithBooks = shelvesWithBooksOrNull.orEmpty()
                val allBooks by repository
                    .getAllBooks()
                    .collectAsStateWithLifecycle(initialValue = emptyList())
                val allCollections by repository
                    .getAllCollections()
                    .collectAsStateWithLifecycle(initialValue = emptyList())
                val collectionsById = remember(allCollections) {
                    allCollections.associateBy { it.collectionId }
                }
                val toReadBooks = remember(allBooks) {
                    allBooks
                        .filter { it.readingStatus == ReadingStatus.TO_READ }
                        .sortedByDescending { it.addedAt }
                }

                var activeTab by remember { mutableStateOf(ConfigTab.APPEARANCE) }
                var selectedShelfId by remember { mutableStateOf(initialConfig.shelfId) }
                var selectedWood by remember { mutableStateOf(initialConfig.woodFinish) }
                var selectedBackdrop by remember { mutableStateOf(initialConfig.backdrop) }
                var showHeader by remember { mutableStateOf(initialConfig.showHeader) }
                var advancedMode by remember { mutableStateOf(initialConfig.advancedMode) }
                var frontFacingBookIds by remember { mutableStateOf(initialConfig.frontFacingBookIds) }
                var activeBookendStyle by remember { mutableStateOf(ShelfBookendStyle.POTTED_PLANT) }
                var expandedBookendUid by remember { mutableStateOf<Long?>(null) }
                var isSaving by remember { mutableStateOf(false) }

                var nextBookendUid by remember { mutableLongStateOf(1L) }
                var loadedShelfId by remember { mutableStateOf<Long?>(null) }
                val sessionEdits = remember { mutableStateMapOf<Long, List<ConfigShelfItem>>() }
                var naturalBooks by remember { mutableStateOf<List<Book>>(emptyList()) }
                var composerItems by remember { mutableStateOf<List<ConfigShelfItem>>(emptyList()) }

                val currentComposerItems by rememberUpdatedState(composerItems)
                val currentNaturalBooks by rememberUpdatedState(naturalBooks)

                fun toConfigItems(inputItems: List<ShelfInputItem>): List<ConfigShelfItem> =
                    inputItems.map { item ->
                        when (item) {
                            is ShelfInputItem.BookItem -> ConfigShelfItem.BookRow(item.book)
                            is ShelfInputItem.BookendItem -> {
                                val uid = nextBookendUid++
                                ConfigShelfItem.BookendRow(uid = uid, style = item.style)
                            }
                        }
                    }

                fun updateComposerItems(updated: List<ConfigShelfItem>) {
                    composerItems = updated
                    if (selectedShelfId != ShelfWidgetPreferences.NO_SHELF) {
                        sessionEdits[selectedShelfId] = updated
                    }
                }

                // Default to the first available shelf or "Pile à lire" on initial setup,
                // and fall back cleanly if a previously configured shelf was deleted.
                LaunchedEffect(shelvesWithBooksOrNull) {
                    val loaded = shelvesWithBooksOrNull ?: return@LaunchedEffect
                    val fallbackId = loaded.firstOrNull()?.shelf?.shelfId
                        ?: ShelfWidgetPreferences.TO_READ_SHELF_ID
                    val isDeletedRealShelf = selectedShelfId != ShelfWidgetPreferences.NO_SHELF &&
                        selectedShelfId != ShelfWidgetPreferences.TO_READ_SHELF_ID &&
                        loaded.none { it.shelf.shelfId == selectedShelfId }
                    if (selectedShelfId == ShelfWidgetPreferences.NO_SHELF || isDeletedRealShelf) {
                        selectedShelfId = fallbackId
                        expandedBookendUid = null
                    }
                }

                // Load ordered books + persisted bookends for the selected shelf without resetting
                // unsaved edits or bookend UIDs when Room re-emits (e.g. during spine-color hydration).
                LaunchedEffect(selectedShelfId, shelvesWithBooksOrNull, toReadBooks) {
                    val loadedShelves = shelvesWithBooksOrNull ?: return@LaunchedEffect
                    if (selectedShelfId == ShelfWidgetPreferences.NO_SHELF) return@LaunchedEffect
                    if (selectedShelfId != ShelfWidgetPreferences.TO_READ_SHELF_ID &&
                        loadedShelves.none { it.shelf.shelfId == selectedShelfId }
                    ) {
                        return@LaunchedEffect
                    }

                    val defaultBooks: List<Book> = if (selectedShelfId == ShelfWidgetPreferences.TO_READ_SHELF_ID) {
                        toReadBooks
                    } else {
                        withContext(Dispatchers.IO) {
                            repository.getBooksForShelfOrdered(selectedShelfId)
                        }
                    }
                    naturalBooks = defaultBooks

                    if (loadedShelfId == selectedShelfId) {
                        val reconciled = reconcileConfigItems(currentComposerItems, defaultBooks)
                        if (reconciled != currentComposerItems) {
                            composerItems = reconciled
                            if (sessionEdits.containsKey(selectedShelfId)) {
                                sessionEdits[selectedShelfId] = reconciled
                            }
                        }
                        return@LaunchedEffect
                    }

                    val cached = sessionEdits[selectedShelfId]
                    if (cached != null) {
                        val reconciled = reconcileConfigItems(cached, defaultBooks)
                        composerItems = reconciled
                        sessionEdits[selectedShelfId] = reconciled
                        loadedShelfId = selectedShelfId
                        return@LaunchedEffect
                    }

                    val isOriginalShelf = selectedShelfId == initialConfig.shelfId
                    val orderedBooks: List<Book> = if (selectedShelfId == ShelfWidgetPreferences.TO_READ_SHELF_ID) {
                        if (isOriginalShelf) {
                            WidgetBookendCodec.applyCustomBookOrder(defaultBooks, initialConfig.effectiveCustomBookOrder)
                        } else {
                            defaultBooks
                        }
                    } else {
                        defaultBooks
                    }

                    val placements = if (isOriginalShelf) initialConfig.effectiveBookends else emptyList()
                    val merged = WidgetBookendCodec.mergeBooksAndBookends(orderedBooks, placements)
                    composerItems = toConfigItems(merged)
                    loadedShelfId = selectedShelfId
                }

                val previewShelfName: String
                val previewShelfColorHex: String?
                if (selectedShelfId == ShelfWidgetPreferences.TO_READ_SHELF_ID) {
                    previewShelfName = ShelfWidgetPreferences.TO_READ_SHELF_NAME
                    previewShelfColorHex = ShelfWidgetPreferences.TO_READ_SHELF_COLOR_HEX
                } else {
                    val match = shelvesWithBooks.firstOrNull { it.shelf.shelfId == selectedShelfId }
                    previewShelfName = match?.shelf?.name
                        ?: if (shelvesWithBooksOrNull == null) "" else ShelfWidgetPreferences.TO_READ_SHELF_NAME
                    previewShelfColorHex = match?.shelf?.colorHex
                }

                val previewInputItems = remember(advancedMode, composerItems, naturalBooks) {
                    if (advancedMode) {
                        composerItems.map { item ->
                            when (item) {
                                is ConfigShelfItem.BookRow -> ShelfInputItem.BookItem(item.book)
                                is ConfigShelfItem.BookendRow -> ShelfInputItem.BookendItem(item.style)
                            }
                        }
                    } else {
                        naturalBooks.map { ShelfInputItem.BookItem(it) }
                    }
                }
                val previewBooks = remember(advancedMode, composerItems, naturalBooks) {
                    if (advancedMode) {
                        composerItems.filterIsInstance<ConfigShelfItem.BookRow>().map { it.book }
                    } else {
                        naturalBooks
                    }
                }
                val previewBookends = remember(advancedMode, previewInputItems) {
                    if (advancedMode) {
                        WidgetBookendCodec.extractPlacements(previewInputItems)
                    } else {
                        emptyList()
                    }
                }
                val previewCustomBookOrder = remember(advancedMode, selectedShelfId, previewBooks) {
                    if (advancedMode && selectedShelfId == ShelfWidgetPreferences.TO_READ_SHELF_ID) {
                        previewBooks.map { it.id }
                    } else {
                        emptyList()
                    }
                }
                val bookCount = previewBooks.size
                val bookendCount = remember(composerItems) {
                    composerItems.count { it is ConfigShelfItem.BookendRow }
                }

                val configuration = LocalConfiguration.current
                val widgetManager = remember(this@ShelfWidgetConfigActivity) {
                    AppWidgetManager.getInstance(this@ShelfWidgetConfigActivity)
                }
                val widgetDimensionsDp = remember(appWidgetId, configuration.orientation) {
                    ShelfWidgetProvider.resolveWidgetDimensionsDp(
                        context = applicationContext,
                        appWidgetManager = widgetManager,
                        appWidgetId = appWidgetId
                    )
                }

                // Hydrate missing cover spine colors for visible books so preview matches the live home-screen widget
                LaunchedEffect(selectedShelfId, loadedShelfId, previewBooks.size, widgetDimensionsDp, showHeader) {
                    if (selectedShelfId == ShelfWidgetPreferences.NO_SHELF ||
                        loadedShelfId != selectedShelfId ||
                        previewBooks.isEmpty()
                    ) {
                        return@LaunchedEffect
                    }
                    val rowCount = ShelfWidgetLayout.calculateRowCount(widgetDimensionsDp.heightDp, showHeader)
                    val rowWeightUnits = ShelfWidgetLayout.calculateRowWeightUnits(widgetDimensionsDp.widthDp)
                    val distribution = ShelfWidgetLayout.distributeEntriesIntoRows(
                        entries = previewInputItems,
                        rowCount = rowCount,
                        rowWeightUnits = rowWeightUnits,
                        frontFacingBookIds = if (advancedMode) frontFacingBookIds else emptySet()
                    )
                    val visibleBooks = previewBooks.take(distribution.displayedBookCount)
                    val needsHydration = visibleBooks.any {
                        (it.spinePrimaryColor.isNullOrBlank() || it.spineSecondaryColor.isNullOrBlank()) &&
                            !it.coverUrl.isNullOrBlank()
                    }
                    if (!needsHydration) return@LaunchedEffect

                    val hydrated = withContext(Dispatchers.IO) {
                        val db = AppDatabase.getInstance(applicationContext)
                        WidgetUpdateSupport.hydrateBookSpineColors(
                            context = applicationContext,
                            books = visibleBooks,
                            maxToExtract = visibleBooks.size.coerceAtMost(14),
                            persistBook = { updated -> db.bookDao().updateBook(updated) }
                        )
                    }
                    if (loadedShelfId != selectedShelfId) return@LaunchedEffect
                    val hydratedById = hydrated.associateBy { it.id }

                    val latestComposer = currentComposerItems
                    val updatedItems = latestComposer.map { item ->
                        if (item is ConfigShelfItem.BookRow) {
                            val match = hydratedById[item.book.id]
                            if (match != null && match != item.book) item.copy(book = match) else item
                        } else {
                            item
                        }
                    }
                    if (updatedItems != latestComposer) {
                        composerItems = updatedItems
                        if (sessionEdits.containsKey(selectedShelfId)) {
                            sessionEdits[selectedShelfId] = updatedItems
                        }
                    }

                    val latestNatural = currentNaturalBooks
                    val updatedNatural = latestNatural.map { book ->
                        val match = hydratedById[book.id]
                        if (match != null && match != book) match else book
                    }
                    if (updatedNatural != latestNatural) {
                        naturalBooks = updatedNatural
                    }
                }

                // Helper to sort books while keeping existing bookends anchored to their books
                fun sortBooksKeepingBookends(comparator: Comparator<Book>) {
                    val currentInputs = composerItems.map { item ->
                        when (item) {
                            is ConfigShelfItem.BookRow -> ShelfInputItem.BookItem(item.book)
                            is ConfigShelfItem.BookendRow -> ShelfInputItem.BookendItem(item.style)
                        }
                    }
                    val placements = WidgetBookendCodec.extractPlacements(currentInputs)
                    val sortedBooks = composerItems
                        .filterIsInstance<ConfigShelfItem.BookRow>()
                        .map { it.book }
                        .sortedWith(comparator)
                    val merged = WidgetBookendCodec.mergeBooksAndBookends(sortedBooks, placements)
                    expandedBookendUid = null
                    updateComposerItems(toConfigItems(merged))
                }

                Scaffold(
                    containerColor = MaterialTheme.colorScheme.surface,
                    topBar = {
                        CenterAlignedTopAppBar(
                            title = {
                                Text(
                                    text = "Widget Étagère",
                                    style = MaterialTheme.typography.titleMedium.copy(
                                        fontWeight = FontWeight.SemiBold
                                    )
                                )
                            },
                            navigationIcon = {
                                IconButton(onClick = { finish() }) {
                                    Icon(
                                        imageVector = Icons.Rounded.Close,
                                        contentDescription = "Fermer"
                                    )
                                }
                            },
                            colors = TopAppBarDefaults.centerAlignedTopAppBarColors(
                                containerColor = MaterialTheme.colorScheme.surface
                            )
                        )
                    },
                    bottomBar = {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(MaterialTheme.colorScheme.surface)
                        ) {
                            HorizontalDivider(
                                thickness = 0.5.dp,
                                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)
                            )
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .navigationBarsPadding()
                                    .padding(horizontal = 16.dp, vertical = 12.dp),
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Button(
                                    onClick = {
                                        if (isSaving) return@Button
                                        isSaving = true
                                        val finalShelfId = if (selectedShelfId == ShelfWidgetPreferences.NO_SHELF) {
                                            ShelfWidgetPreferences.TO_READ_SHELF_ID
                                        } else {
                                            selectedShelfId
                                        }
                                        val orderedBookIds = composerItems
                                            .filterIsInstance<ConfigShelfItem.BookRow>()
                                            .map { it.book.id }
                                        val placements = if (advancedMode) {
                                            WidgetBookendCodec.extractPlacements(previewInputItems)
                                        } else {
                                            emptyList()
                                        }
                                        val customOrder = if (advancedMode && finalShelfId == ShelfWidgetPreferences.TO_READ_SHELF_ID) {
                                            orderedBookIds
                                        } else {
                                            emptyList()
                                        }
                                        saveAndFinish(
                                            config = ShelfWidgetConfig(
                                                shelfId = finalShelfId,
                                                woodFinish = selectedWood,
                                                backdrop = selectedBackdrop,
                                                showHeader = showHeader,
                                                advancedMode = advancedMode,
                                                bookends = placements,
                                                customBookOrder = customOrder,
                                                frontFacingBookIds = if (advancedMode) frontFacingBookIds else emptySet()
                                            ),
                                            orderedRealShelfBookIds = if (advancedMode && finalShelfId != ShelfWidgetPreferences.TO_READ_SHELF_ID) {
                                                orderedBookIds
                                            } else {
                                                emptyList()
                                            }
                                        )
                                    },
                                    enabled = !isSaving,
                                    shape = RoundedCornerShape(16.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(50.dp)
                                ) {
                                    if (isSaving) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(18.dp),
                                            strokeWidth = 2.dp,
                                            color = MaterialTheme.colorScheme.onPrimary
                                        )
                                        Spacer(modifier = Modifier.width(10.dp))
                                    }
                                    Text(
                                        text = "Enregistrer",
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold)
                                    )
                                }
                            }
                        }
                    }
                ) { innerPadding ->
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(innerPadding)
                    ) {
                        // Pinned live preview + section switcher when advanced mode is enabled
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp)
                                .padding(top = 4.dp, bottom = 10.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            LiveShelfWidgetPreview(
                                appWidgetId = appWidgetId,
                                dimensionsDp = widgetDimensionsDp,
                                shelfId = selectedShelfId,
                                shelfName = previewShelfName,
                                shelfColorHex = previewShelfColorHex,
                                orderedBooks = previewBooks,
                                bookends = previewBookends,
                                customBookOrder = previewCustomBookOrder,
                                frontFacingBookIds = frontFacingBookIds,
                                woodFinish = selectedWood,
                                backdrop = selectedBackdrop,
                                showHeader = showHeader,
                                advancedMode = advancedMode,
                                compact = advancedMode && activeTab == ConfigTab.CONTENT
                            )

                            AnimatedVisibility(visible = advancedMode) {
                                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                                    ConfigTab.entries.forEachIndexed { index, tab ->
                                        SegmentedButton(
                                            selected = activeTab == tab,
                                            onClick = { activeTab = tab },
                                            shape = SegmentedButtonDefaults.itemShape(
                                                index = index,
                                                count = ConfigTab.entries.size
                                            ),
                                            icon = {
                                                Icon(
                                                    imageVector = if (tab == ConfigTab.APPEARANCE) {
                                                        Icons.Rounded.Tune
                                                    } else {
                                                        Icons.Rounded.SwapVert
                                                    },
                                                    contentDescription = null,
                                                    modifier = Modifier.size(16.dp)
                                                )
                                            }
                                        ) {
                                            val suffix = if (tab == ConfigTab.CONTENT && bookendCount > 0) {
                                                " ($bookendCount)"
                                            } else {
                                                ""
                                            }
                                            Text(
                                                text = "${tab.label}$suffix",
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        if (!advancedMode || activeTab == ConfigTab.APPEARANCE) {
                            LazyColumn(
                                contentPadding = PaddingValues(
                                    start = 16.dp,
                                    end = 16.dp,
                                    top = 4.dp,
                                    bottom = 20.dp
                                ),
                                verticalArrangement = Arrangement.spacedBy(14.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .weight(1f)
                            ) {
                                // Appearance options group
                                item(key = "appearance_options") {
                                    Surface(
                                        shape = RoundedCornerShape(20.dp),
                                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Column(
                                            modifier = Modifier.padding(16.dp),
                                            verticalArrangement = Arrangement.spacedBy(14.dp)
                                        ) {
                                            Text(
                                                text = "Apparence",
                                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold)
                                            )

                                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                                Text(
                                                    text = "Finition",
                                                    style = MaterialTheme.typography.labelMedium,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                                FlowRow(
                                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                                ) {
                                                    ShelfWoodFinish.entries.forEach { finish ->
                                                        val isDynamic = finish == ShelfWoodFinish.MATERIAL_YOU
                                                        val swatchColor = if (isDynamic) {
                                                            MaterialTheme.colorScheme.primary
                                                        } else {
                                                            Color(
                                                                SpineColorExtractor.parseColorSafe(
                                                                    finish.previewHex,
                                                                    0xFFB88B5E.toInt()
                                                                )
                                                            )
                                                        }
                                                        FilterChip(
                                                            selected = selectedWood == finish,
                                                            onClick = { selectedWood = finish },
                                                            shape = RoundedCornerShape(10.dp),
                                                            colors = FilterChipDefaults.filterChipColors(
                                                                selectedContainerColor = MaterialTheme.colorScheme.secondaryContainer,
                                                                selectedLabelColor = MaterialTheme.colorScheme.onSecondaryContainer
                                                            ),
                                                            leadingIcon = {
                                                                if (isDynamic) {
                                                                    Icon(
                                                                        imageVector = Icons.Rounded.Palette,
                                                                        contentDescription = null,
                                                                        tint = MaterialTheme.colorScheme.primary,
                                                                        modifier = Modifier.size(15.dp)
                                                                    )
                                                                } else {
                                                                    Box(
                                                                        modifier = Modifier
                                                                            .size(12.dp)
                                                                            .clip(CircleShape)
                                                                            .background(swatchColor)
                                                                            .border(
                                                                                0.75.dp,
                                                                                MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f),
                                                                                CircleShape
                                                                            )
                                                                    )
                                                                }
                                                            },
                                                            label = { Text(finish.label) }
                                                        )
                                                    }
                                                }
                                            }

                                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                                Text(
                                                    text = "Fond",
                                                    style = MaterialTheme.typography.labelMedium,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                                SingleChoiceSegmentedButtonRow(
                                                    modifier = Modifier.fillMaxWidth()
                                                ) {
                                                    val options = ShelfWidgetBackdrop.entries
                                                    options.forEachIndexed { index, option ->
                                                        SegmentedButton(
                                                            selected = selectedBackdrop == option,
                                                            onClick = { selectedBackdrop = option },
                                                            shape = SegmentedButtonDefaults.itemShape(
                                                                index = index,
                                                                count = options.size
                                                            )
                                                        ) {
                                                            Text(option.label)
                                                        }
                                                    }
                                                }
                                            }

                                            HorizontalDivider(
                                                thickness = 0.5.dp,
                                                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
                                            )

                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.SpaceBetween
                                            ) {
                                                Column(
                                                    modifier = Modifier.weight(1f),
                                                    verticalArrangement = Arrangement.spacedBy(2.dp)
                                                ) {
                                                    Text(
                                                        text = "En-tête",
                                                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium)
                                                    )
                                                    Text(
                                                        text = "Titre de l'étagère et nombre de livres",
                                                        style = MaterialTheme.typography.bodySmall,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                                    )
                                                }
                                                Spacer(modifier = Modifier.width(12.dp))
                                                Switch(
                                                    checked = showHeader,
                                                    onCheckedChange = { showHeader = it }
                                                )
                                            }
                                        }
                                    }
                                }

                                // Advanced mode gate (reordering & bookends)
                                item(key = "advanced_mode") {
                                    Surface(
                                        shape = RoundedCornerShape(20.dp),
                                        color = if (advancedMode) {
                                            MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.42f)
                                        } else {
                                            MaterialTheme.colorScheme.surfaceContainerLow
                                        },
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Column(
                                            modifier = Modifier.padding(16.dp),
                                            verticalArrangement = Arrangement.spacedBy(12.dp)
                                        ) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Rounded.SwapVert,
                                                    contentDescription = null,
                                                    tint = if (advancedMode) {
                                                        MaterialTheme.colorScheme.primary
                                                    } else {
                                                        MaterialTheme.colorScheme.onSurfaceVariant
                                                    },
                                                    modifier = Modifier.size(20.dp)
                                                )
                                                Spacer(modifier = Modifier.width(12.dp))
                                                Column(
                                                    modifier = Modifier.weight(1f),
                                                    verticalArrangement = Arrangement.spacedBy(2.dp)
                                                ) {
                                                    Text(
                                                        text = "Mode avancé",
                                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold)
                                                    )
                                                    Text(
                                                        text = "Réorganiser les livres et ajouter des serre-livres",
                                                        style = MaterialTheme.typography.bodySmall,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                                    )
                                                }
                                                Spacer(modifier = Modifier.width(12.dp))
                                                Switch(
                                                    checked = advancedMode,
                                                    onCheckedChange = { enabled ->
                                                        advancedMode = enabled
                                                        if (!enabled) {
                                                            activeTab = ConfigTab.APPEARANCE
                                                            expandedBookendUid = null
                                                        }
                                                    }
                                                )
                                            }
                                            AnimatedVisibility(visible = advancedMode) {
                                                FilledTonalButton(
                                                    onClick = { activeTab = ConfigTab.CONTENT },
                                                    shape = RoundedCornerShape(12.dp),
                                                    modifier = Modifier.fillMaxWidth()
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Rounded.SwapVert,
                                                        contentDescription = null,
                                                        modifier = Modifier.size(16.dp)
                                                    )
                                                    Spacer(modifier = Modifier.width(8.dp))
                                                    Text(
                                                        text = "Organiser l'étagère",
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }

                                // Shelf picker header
                                item(key = "shelves_header") {
                                    Text(
                                        text = "Étagère",
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                        modifier = Modifier.padding(start = 4.dp, top = 4.dp)
                                    )
                                }

                                // "Pile à lire" virtual shelf
                                item(key = "to_read_pile") {
                                    ShelfOptionCard(
                                        name = ShelfWidgetPreferences.TO_READ_SHELF_NAME,
                                        colorHex = ShelfWidgetPreferences.TO_READ_SHELF_COLOR_HEX,
                                        books = toReadBooks,
                                        isSelected = selectedShelfId == ShelfWidgetPreferences.TO_READ_SHELF_ID,
                                        onClick = {
                                            selectedShelfId = ShelfWidgetPreferences.TO_READ_SHELF_ID
                                            expandedBookendUid = null
                                        }
                                    )
                                }

                                // User shelves
                                items(shelvesWithBooks, key = { it.shelf.shelfId }) { item ->
                                    ShelfOptionCard(
                                        name = item.shelf.name,
                                        colorHex = item.shelf.colorHex,
                                        books = item.books,
                                        isSelected = selectedShelfId == item.shelf.shelfId,
                                        onClick = {
                                            selectedShelfId = item.shelf.shelfId
                                            expandedBookendUid = null
                                        }
                                    )
                                }

                                item(key = "bottom_spacer") {
                                    Spacer(modifier = Modifier.height(6.dp))
                                }
                            }
                        } else {
                            // Tab 2: Reorder books & insert decorative bookends
                            val bookIndices = remember(composerItems) {
                                var count = 0
                                composerItems.map { item ->
                                    if (item is ConfigShelfItem.BookRow) ++count else 0
                                }
                            }

                            LazyColumn(
                                contentPadding = PaddingValues(
                                    start = 16.dp,
                                    end = 16.dp,
                                    top = 4.dp,
                                    bottom = 20.dp
                                ),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .weight(1f)
                            ) {
                                // Bookend visual picker palette + quick actions
                                item(key = "bookend_palette") {
                                    BookendPaletteCard(
                                        activeStyle = activeBookendStyle,
                                        bookendCount = bookendCount,
                                        hasBooks = bookCount > 0,
                                        isDarkMode = darkTheme,
                                        onSelectStyle = { activeBookendStyle = it },
                                        onInsertAtEnd = {
                                            val uid = nextBookendUid++
                                            updateComposerItems(
                                                composerItems + ConfigShelfItem.BookendRow(
                                                    uid = uid,
                                                    style = activeBookendStyle
                                                )
                                            )
                                        },
                                        onAutoBetweenCollections = {
                                            val booksOnly = composerItems
                                                .filterIsInstance<ConfigShelfItem.BookRow>()
                                                .map { it.book }
                                            val autoItems = WidgetBookendCodec.autoInsertBetweenCollections(
                                                books = booksOnly,
                                                styles = listOf(activeBookendStyle)
                                            )
                                            expandedBookendUid = null
                                            updateComposerItems(toConfigItems(autoItems))
                                        },
                                        onClearBookends = {
                                            expandedBookendUid = null
                                            updateComposerItems(
                                                composerItems.filterIsInstance<ConfigShelfItem.BookRow>()
                                            )
                                        }
                                    )
                                }

                                // Quick sort presets for books
                                if (bookCount >= 2) {
                                    item(key = "quick_sort_row") {
                                        Column(
                                            modifier = Modifier.padding(top = 4.dp),
                                            verticalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Text(
                                                text = "Trier les livres",
                                                style = MaterialTheme.typography.labelMedium,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                modifier = Modifier.padding(start = 4.dp)
                                            )
                                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                                item {
                                                    AssistChip(
                                                        onClick = {
                                                            sortBooksKeepingBookends(
                                                                compareBy<Book>(
                                                                    { it.collectionId == null },
                                                                    { collectionsById[it.collectionId]?.name?.lowercase().orEmpty() },
                                                                    { it.seriesName.isNullOrBlank() },
                                                                    { it.seriesName?.lowercase().orEmpty() },
                                                                    { it.seriesVolume ?: Int.MAX_VALUE },
                                                                    { it.title.lowercase() }
                                                                )
                                                            )
                                                        },
                                                        shape = RoundedCornerShape(10.dp),
                                                        label = { Text("Collection") }
                                                    )
                                                }
                                                item {
                                                    AssistChip(
                                                        onClick = {
                                                            sortBooksKeepingBookends(
                                                                compareBy<Book>(
                                                                    { it.seriesName.isNullOrBlank() },
                                                                    { it.seriesName?.lowercase().orEmpty() },
                                                                    { it.seriesVolume ?: Int.MAX_VALUE },
                                                                    { it.title.lowercase() }
                                                                )
                                                            )
                                                        },
                                                        shape = RoundedCornerShape(10.dp),
                                                        label = { Text("Série") }
                                                    )
                                                }
                                                item {
                                                    AssistChip(
                                                        onClick = {
                                                            sortBooksKeepingBookends(
                                                                compareBy { it.title.lowercase() }
                                                            )
                                                        },
                                                        shape = RoundedCornerShape(10.dp),
                                                        label = { Text("Titre") }
                                                    )
                                                }
                                                item {
                                                    AssistChip(
                                                        onClick = {
                                                            sortBooksKeepingBookends(
                                                                compareBy<Book>(
                                                                    { it.authors.firstOrNull()?.lowercase().orEmpty() },
                                                                    { it.title.lowercase() }
                                                                )
                                                            )
                                                        },
                                                        shape = RoundedCornerShape(10.dp),
                                                        label = { Text("Auteur") }
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }

                                // List header
                                item(key = "composer_list_header") {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(start = 4.dp, end = 4.dp, top = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(
                                            text = "Ordre sur l'étagère",
                                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold)
                                        )
                                        Text(
                                            text = "$bookCount livre${if (bookCount > 1) "s" else ""}",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }

                                if (composerItems.isEmpty()) {
                                    item(key = "empty_composer") {
                                        Surface(
                                            shape = RoundedCornerShape(16.dp),
                                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Text(
                                                text = "Cette étagère ne contient aucun livre.",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                textAlign = TextAlign.Center,
                                                modifier = Modifier.padding(20.dp)
                                            )
                                        }
                                    }
                                } else {
                                    itemsIndexed(
                                        items = composerItems,
                                        key = { _, item -> item.key }
                                    ) { index, item ->
                                        when (item) {
                                            is ConfigShelfItem.BookRow -> {
                                                val collectionName = item.book.collectionId?.let {
                                                    collectionsById[it]?.name
                                                }
                                                ComposerBookRow(
                                                    positionNumber = bookIndices[index],
                                                    book = item.book,
                                                    collectionName = collectionName,
                                                    activeBookendLabel = activeBookendStyle.shortLabel,
                                                    isFrontFacing = item.book.id in frontFacingBookIds,
                                                    canMoveUp = index > 0,
                                                    canMoveDown = index < composerItems.lastIndex,
                                                    onToggleFrontFacing = {
                                                        frontFacingBookIds = if (item.book.id in frontFacingBookIds) {
                                                            frontFacingBookIds - item.book.id
                                                        } else {
                                                            frontFacingBookIds + item.book.id
                                                        }
                                                    },
                                                    onMoveUp = {
                                                        val mutable = composerItems.toMutableList()
                                                        val moved = mutable.removeAt(index)
                                                        mutable.add(index - 1, moved)
                                                        updateComposerItems(mutable)
                                                    },
                                                    onMoveDown = {
                                                        val mutable = composerItems.toMutableList()
                                                        val moved = mutable.removeAt(index)
                                                        mutable.add(index + 1, moved)
                                                        updateComposerItems(mutable)
                                                    },
                                                    onInsertBookendAfter = {
                                                        val mutable = composerItems.toMutableList()
                                                        val uid = nextBookendUid++
                                                        mutable.add(
                                                            index + 1,
                                                            ConfigShelfItem.BookendRow(
                                                                uid = uid,
                                                                style = activeBookendStyle
                                                            )
                                                        )
                                                        updateComposerItems(mutable)
                                                    }
                                                )
                                            }

                                            is ConfigShelfItem.BookendRow -> {
                                                ComposerBookendRow(
                                                    style = item.style,
                                                    isDarkMode = darkTheme,
                                                    isExpanded = expandedBookendUid == item.uid,
                                                    canMoveUp = index > 0,
                                                    canMoveDown = index < composerItems.lastIndex,
                                                    onToggleExpand = {
                                                        expandedBookendUid = if (expandedBookendUid == item.uid) {
                                                            null
                                                        } else {
                                                            item.uid
                                                        }
                                                    },
                                                    onChangeStyle = { newStyle ->
                                                        val mutable = composerItems.toMutableList()
                                                        mutable[index] = item.copy(style = newStyle)
                                                        updateComposerItems(mutable)
                                                    },
                                                    onMoveUp = {
                                                        val mutable = composerItems.toMutableList()
                                                        val moved = mutable.removeAt(index)
                                                        mutable.add(index - 1, moved)
                                                        updateComposerItems(mutable)
                                                    },
                                                    onMoveDown = {
                                                        val mutable = composerItems.toMutableList()
                                                        val moved = mutable.removeAt(index)
                                                        mutable.add(index + 1, moved)
                                                        updateComposerItems(mutable)
                                                    },
                                                    onDelete = {
                                                        val mutable = composerItems.toMutableList()
                                                        mutable.removeAt(index)
                                                        if (expandedBookendUid == item.uid) {
                                                            expandedBookendUid = null
                                                        }
                                                        updateComposerItems(mutable)
                                                    }
                                                )
                                            }
                                        }
                                    }
                                }

                                item(key = "composer_bottom_spacer") {
                                    Spacer(modifier = Modifier.height(6.dp))
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    private fun saveAndFinish(
        config: ShelfWidgetConfig,
        orderedRealShelfBookIds: List<Long>
    ) {
        val repository = (application as QLibraryApplication).appContainer.bookRepository
        ShelfWidgetPreferences.saveConfig(this, appWidgetId, config)
        val manager = AppWidgetManager.getInstance(this)
        lifecycleScope.launch {
            withContext(Dispatchers.IO) {
                if (config.shelfId != ShelfWidgetPreferences.TO_READ_SHELF_ID &&
                    config.shelfId != ShelfWidgetPreferences.NO_SHELF &&
                    orderedRealShelfBookIds.isNotEmpty()
                ) {
                    repository.updateShelfBooksOrder(config.shelfId, orderedRealShelfBookIds)
                }
                ShelfWidgetProvider.updateSingleWidget(this@ShelfWidgetConfigActivity, manager, appWidgetId)
            }
            val resultIntent = Intent().apply {
                putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
            }
            setResult(RESULT_OK, resultIntent)
            finish()
        }
    }
}
