package com.example.qlibrary.ui.shelves

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.Bookmarks
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CollectionsBookmark
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.LibraryAdd
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SwapVert
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.qlibrary.data.local.entity.Book
import com.example.qlibrary.data.local.entity.BookCollection
import com.example.qlibrary.data.local.entity.Shelf
import com.example.qlibrary.ui.components.BookSpinePreview
import com.example.qlibrary.ui.components.EmptyStateView
import com.example.qlibrary.ui.components.ShelfColorPalette
import com.example.qlibrary.ui.components.ShelfEditorDialog
import com.example.qlibrary.ui.components.adaptiveAccentColor
import com.example.qlibrary.ui.components.parseShelfColor
import com.example.qlibrary.util.SpineStyle
import com.example.qlibrary.widget.ShelfWidgetPreferences

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ShelvesScreen(
    viewModel: ShelvesViewModel,
    onShelfClick: (Long) -> Unit,
    onCollectionClick: (Long) -> Unit = {},
    onToReadPileClick: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val shelfItems by viewModel.shelfItems.collectAsStateWithLifecycle()
    val collectionItems by viewModel.collectionItems.collectAsStateWithLifecycle()
    val toReadBooks by viewModel.toReadBooks.collectAsStateWithLifecycle()
    val allBooks by viewModel.allBooks.collectAsStateWithLifecycle()
    val feedbackMessage by viewModel.feedbackMessage.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val scrollBehavior = TopAppBarDefaults.pinnedScrollBehavior()

    var selectedTab by remember { mutableStateOf(0) } // 0 = Étagères, 1 = Collections
    var isSearchVisible by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }

    var showCreateDialog by remember { mutableStateOf(false) }
    var shelfToEdit by remember { mutableStateOf<Shelf?>(null) }
    var shelfToDelete by remember { mutableStateOf<Shelf?>(null) }
    var shelfToReorder by remember { mutableStateOf<Shelf?>(null) }
    var reorderBooks by remember { mutableStateOf<List<Book>>(emptyList()) }
    var shelfToManageBooks by remember { mutableStateOf<ShelfUiItem?>(null) }
    var shelfToSubscribeCollections by remember { mutableStateOf<Shelf?>(null) }

    var collectionToEdit by remember { mutableStateOf<BookCollection?>(null) }
    var collectionToDelete by remember { mutableStateOf<BookCollection?>(null) }
    var collectionToLinkShelves by remember { mutableStateOf<BookCollection?>(null) }
    var collectionToManageBooks by remember { mutableStateOf<CollectionUiItem?>(null) }
    var collectionToStyleSpines by remember { mutableStateOf<CollectionUiItem?>(null) }

    val filteredShelves = remember(shelfItems, searchQuery) {
        val q = searchQuery.trim()
        if (q.isEmpty()) shelfItems
        else shelfItems.filter { it.shelf.name.contains(q, ignoreCase = true) }
    }
    val filteredCollections = remember(collectionItems, searchQuery) {
        val q = searchQuery.trim()
        if (q.isEmpty()) collectionItems
        else collectionItems.filter { it.collection.name.contains(q, ignoreCase = true) }
    }

    LaunchedEffect(shelfToReorder) {
        val target = shelfToReorder
        reorderBooks = if (target != null) {
            viewModel.getBooksForShelfOrdered(target.shelfId)
        } else {
            emptyList()
        }
    }

    LaunchedEffect(feedbackMessage) {
        feedbackMessage?.let { msg ->
            snackbarHostState.showSnackbar(msg)
            viewModel.clearFeedback()
        }
    }

    Scaffold(
        modifier = modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        contentWindowInsets = WindowInsets.safeDrawing.only(
            WindowInsetsSides.Top + WindowInsetsSides.Horizontal
        ),
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                scrollBehavior = scrollBehavior,
                title = {
                    Text(
                        text = if (selectedTab == 0) "Étagères" else "Collections",
                        fontWeight = FontWeight.Bold
                    )
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface,
                    scrolledContainerColor = MaterialTheme.colorScheme.surfaceContainer
                ),
                actions = {
                    IconButton(
                        onClick = {
                            isSearchVisible = !isSearchVisible
                            if (!isSearchVisible) searchQuery = ""
                        }
                    ) {
                        Icon(
                            imageVector = if (isSearchVisible) Icons.Rounded.Close else Icons.Rounded.Search,
                            contentDescription = if (isSearchVisible) "Fermer la recherche" else "Rechercher"
                        )
                    }
                }
            )
        },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = { showCreateDialog = true },
                icon = { Icon(Icons.Rounded.Add, contentDescription = null) },
                text = { Text(if (selectedTab == 0) "Étagère" else "Collection") }
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            SingleChoiceSegmentedButtonRow(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 6.dp)
            ) {
                SegmentedButton(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2)
                ) {
                    Text("Étagères (${shelfItems.size})")
                }
                SegmentedButton(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2)
                ) {
                    Text("Collections (${collectionItems.size})")
                }
            }

            AnimatedVisibility(visible = isSearchVisible) {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = {
                        Text(
                            if (selectedTab == 0) "Filtrer les étagères…" else "Filtrer les collections…"
                        )
                    },
                    leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                    trailingIcon = {
                        if (searchQuery.isNotEmpty()) {
                            IconButton(onClick = { searchQuery = "" }) {
                                Icon(Icons.Rounded.Close, contentDescription = "Effacer")
                            }
                        }
                    },
                    singleLine = true,
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 6.dp)
                )
            }

            if (selectedTab == 0) {
                LazyColumn(
                    contentPadding = PaddingValues(
                        start = 16.dp,
                        end = 16.dp,
                        top = 8.dp,
                        bottom = 96.dp
                    ),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    if (searchQuery.isBlank() ||
                        ShelfWidgetPreferences.TO_READ_SHELF_NAME.contains(searchQuery.trim(), ignoreCase = true)
                    ) {
                        item(key = "to_read_pile") {
                            ToReadPileCard(
                                books = toReadBooks,
                                onClick = onToReadPileClick
                            )
                        }
                    }

                    if (shelfItems.isEmpty()) {
                        item(key = "empty_shelves_hint") {
                            EmptyStateView(
                                icon = Icons.Rounded.Bookmarks,
                                title = "Aucune étagère personnalisée",
                                subtitle = "Organisez vos livres par genre, pièce ou envie, puis affichez-les sur le widget d'écran d'accueil.",
                                action = {
                                    Button(onClick = { showCreateDialog = true }) {
                                        Icon(Icons.Rounded.Add, contentDescription = null)
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("Créer une étagère")
                                    }
                                }
                            )
                        }
                    } else if (filteredShelves.isEmpty()) {
                        item(key = "no_shelf_matches") {
                            EmptyStateView(
                                icon = Icons.Rounded.Search,
                                title = "Aucune étagère trouvée",
                                subtitle = "Essayez un autre mot-clé."
                            )
                        }
                    } else {
                        items(filteredShelves, key = { it.shelf.shelfId }) { item ->
                            ShelfVisualCard(
                                item = item,
                                onClick = { onShelfClick(item.shelf.shelfId) },
                                onManageBooks = { shelfToManageBooks = item },
                                onSubscribeCollections = { shelfToSubscribeCollections = item.shelf },
                                onReorder = { shelfToReorder = item.shelf },
                                onEdit = { shelfToEdit = item.shelf },
                                onDelete = { shelfToDelete = item.shelf }
                            )
                        }
                    }
                }
            } else {
                if (collectionItems.isEmpty()) {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center
                    ) {
                        EmptyStateView(
                            icon = Icons.Rounded.CollectionsBookmark,
                            title = "Aucune collection",
                            subtitle = "Regroupez vos livres par éditeur ou saga : ils partagent la même hauteur, peuvent adopter un style de tranche uniforme et rejoindre vos étagères automatiquement.",
                            action = {
                                Button(onClick = { showCreateDialog = true }) {
                                    Icon(Icons.Rounded.Add, contentDescription = null)
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Créer une collection")
                                }
                            }
                        )
                    }
                } else {
                    LazyColumn(
                        contentPadding = PaddingValues(
                            start = 16.dp,
                            end = 16.dp,
                            top = 8.dp,
                            bottom = 96.dp
                        ),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        if (filteredCollections.isEmpty()) {
                            item(key = "no_collection_matches") {
                                EmptyStateView(
                                    icon = Icons.Rounded.Search,
                                    title = "Aucune collection trouvée",
                                    subtitle = "Essayez un autre mot-clé."
                                )
                            }
                        } else {
                            items(filteredCollections, key = { it.collection.collectionId }) { item ->
                                CollectionVisualCard(
                                    item = item,
                                    onClick = { onCollectionClick(item.collection.collectionId) },
                                    onManageBooks = { collectionToManageBooks = item },
                                    onLinkShelves = { collectionToLinkShelves = item.collection },
                                    onUniformStyle = { collectionToStyleSpines = item },
                                    onEdit = { collectionToEdit = item.collection },
                                    onDelete = { collectionToDelete = item.collection }
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    // --- Dialogs & Bottom Sheets ---

    if (showCreateDialog) {
        val isCollection = selectedTab == 1
        ShelfEditorDialog(
            initialName = "",
            initialColorHex = ShelfColorPalette.first(),
            title = if (isCollection) "Nouvelle collection" else "Nouvelle étagère",
            confirmLabel = "Créer",
            fieldLabel = if (isCollection) "Nom de la collection" else "Nom de l'étagère",
            placeholder = if (isCollection) "ex. Folio, Pléiade, Dune…" else "ex. Science-Fiction, Favoris…",
            icon = if (isCollection) Icons.Rounded.CollectionsBookmark else Icons.Rounded.Bookmarks,
            onDismiss = { showCreateDialog = false },
            onConfirm = { name, colorHex ->
                showCreateDialog = false
                if (isCollection) {
                    viewModel.createCollection(name, colorHex)
                } else {
                    viewModel.createShelf(name, colorHex)
                }
            }
        )
    }

    shelfToEdit?.let { shelf ->
        ShelfEditorDialog(
            initialName = shelf.name,
            initialColorHex = shelf.colorHex,
            title = "Modifier l'étagère",
            confirmLabel = "Enregistrer",
            onDismiss = { shelfToEdit = null },
            onConfirm = { name, colorHex ->
                shelfToEdit = null
                viewModel.updateShelf(shelf, name, colorHex)
            }
        )
    }

    shelfToDelete?.let { shelf ->
        AlertDialog(
            onDismissRequest = { shelfToDelete = null },
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            icon = {
                Icon(
                    imageVector = Icons.Rounded.Delete,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.error
                )
            },
            title = { Text("Supprimer l'étagère ?") },
            text = {
                Text("L'étagère « ${shelf.name} » sera supprimée. Vos livres resteront dans votre bibliothèque.")
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.deleteShelf(shelf)
                        shelfToDelete = null
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError
                    )
                ) {
                    Text("Supprimer")
                }
            },
            dismissButton = {
                TextButton(onClick = { shelfToDelete = null }) {
                    Text("Annuler")
                }
            }
        )
    }

    shelfToManageBooks?.let { item ->
        ManageBooksBottomSheet(
            title = "Livres de « ${item.shelf.name} »",
            subtitle = "Cochez les livres à afficher sur cette étagère.",
            allBooks = allBooks,
            initialSelectedIds = item.books.map { it.id }.toSet(),
            onDismiss = { shelfToManageBooks = null },
            onSave = { selectedIds ->
                val target = item.shelf
                shelfToManageBooks = null
                viewModel.setBooksForShelf(target, selectedIds)
            }
        )
    }

    shelfToReorder?.let { shelf ->
        ShelfReorderBottomSheet(
            shelfName = shelf.name,
            books = reorderBooks,
            onDismiss = { shelfToReorder = null },
            onSaveOrder = { orderedIds ->
                shelfToReorder = null
                viewModel.saveShelfBooksOrder(shelf.shelfId, orderedIds) {}
            }
        )
    }

    shelfToSubscribeCollections?.let { shelf ->
        val subscribedCollectionIds by remember(shelf.shelfId) {
            viewModel.getCollectionIdsForShelfFlow(shelf.shelfId)
        }.collectAsStateWithLifecycle(initialValue = emptyList())

        ShelfCollectionsBottomSheet(
            shelf = shelf,
            collectionItems = collectionItems,
            subscribedCollectionIds = subscribedCollectionIds.toSet(),
            onToggleCollection = { collectionId, subscribe ->
                viewModel.toggleCollectionOnShelf(
                    collectionId = collectionId,
                    shelfId = shelf.shelfId,
                    attach = subscribe
                )
            },
            onDismiss = { shelfToSubscribeCollections = null }
        )
    }

    collectionToEdit?.let { col ->
        ShelfEditorDialog(
            initialName = col.name,
            initialColorHex = col.colorHex,
            title = "Modifier la collection",
            confirmLabel = "Enregistrer",
            fieldLabel = "Nom de la collection",
            placeholder = "ex. Folio, Pléiade, Dune…",
            icon = Icons.Rounded.CollectionsBookmark,
            onDismiss = { collectionToEdit = null },
            onConfirm = { name, colorHex ->
                collectionToEdit = null
                viewModel.updateCollection(col, name, colorHex)
            }
        )
    }

    collectionToDelete?.let { col ->
        AlertDialog(
            onDismissRequest = { collectionToDelete = null },
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            icon = {
                Icon(
                    imageVector = Icons.Rounded.Delete,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.error
                )
            },
            title = { Text("Supprimer la collection ?") },
            text = {
                Text("La collection « ${col.name} » sera supprimée. Vos livres resteront dans votre bibliothèque.")
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.deleteCollection(col)
                        collectionToDelete = null
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError
                    )
                ) {
                    Text("Supprimer")
                }
            },
            dismissButton = {
                TextButton(onClick = { collectionToDelete = null }) {
                    Text("Annuler")
                }
            }
        )
    }

    collectionToManageBooks?.let { item ->
        ManageBooksBottomSheet(
            title = "Livres de « ${item.collection.name} »",
            subtitle = "Les livres cochés rejoindront aussi les étagères associées à cette collection.",
            allBooks = allBooks,
            initialSelectedIds = item.books.map { it.id }.toSet(),
            onDismiss = { collectionToManageBooks = null },
            onSave = { selectedIds ->
                val target = item.collection
                collectionToManageBooks = null
                viewModel.setBooksForCollection(target, selectedIds)
            }
        )
    }

    collectionToLinkShelves?.let { collection ->
        val linkedShelfIds by remember(collection.collectionId) {
            viewModel.getShelfIdsForCollectionFlow(collection.collectionId)
        }.collectAsStateWithLifecycle(initialValue = emptyList())

        CollectionShelvesBottomSheet(
            collection = collection,
            shelfItems = shelfItems,
            linkedShelfIds = linkedShelfIds.toSet(),
            onToggleShelf = { shelfId, attach ->
                viewModel.toggleCollectionOnShelf(
                    collectionId = collection.collectionId,
                    shelfId = shelfId,
                    attach = attach
                )
            },
            onDismiss = { collectionToLinkShelves = null }
        )
    }

    collectionToStyleSpines?.let { item ->
        CollectionSpineStyleDialog(
            item = item,
            onDismiss = { collectionToStyleSpines = null },
            onApply = { style ->
                val target = item.collection
                collectionToStyleSpines = null
                viewModel.applySpineStyleToCollection(target, style)
            }
        )
    }
}

@Composable
private fun ToReadPileCard(
    books: List<Book>,
    onClick: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.large)
            .clickable(onClick = onClick),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow
        ),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Surface(
                    shape = MaterialTheme.shapes.small,
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                    modifier = Modifier.size(40.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.Bookmarks,
                            contentDescription = null,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = ShelfWidgetPreferences.TO_READ_SHELF_NAME,
                        style = MaterialTheme.typography.titleMedium
                    )
                    Text(
                        text = "${books.size} livre${if (books.size > 1) "s" else ""} en attente de lecture",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    contentColor = MaterialTheme.colorScheme.onSecondaryContainer
                ) {
                    Text(
                        text = "Auto",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp)
                    )
                }
            }

            if (books.isNotEmpty()) {
                MiniBookshelfPreview(
                    books = books,
                    uniformHeight = false
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ShelfVisualCard(
    item: ShelfUiItem,
    onClick: () -> Unit,
    onManageBooks: () -> Unit,
    onSubscribeCollections: () -> Unit,
    onReorder: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val shelf = item.shelf
    val count = item.books.size
    val color = adaptiveAccentColor(
        parseShelfColor(shelf.colorHex, MaterialTheme.colorScheme.primary)
    )
    var menuExpanded by remember { mutableStateOf(false) }

    val statsText = buildString {
        append("$count livre${if (count > 1) "s" else ""}")
        if (item.readCount > 0) append(" · ${item.readCount} lu${if (item.readCount > 1) "s" else ""}")
        if (item.readingCount > 0) append(" · ${item.readingCount} en cours")
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.large)
            .clickable(onClick = onClick),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow
        )
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(MaterialTheme.shapes.small)
                        .background(color.copy(alpha = 0.16f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Bookmarks,
                        contentDescription = null,
                        tint = color,
                        modifier = Modifier.size(22.dp)
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = shelf.name,
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = statsText,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Box {
                    IconButton(onClick = { menuExpanded = true }) {
                        Icon(
                            imageVector = Icons.Rounded.MoreVert,
                            contentDescription = "Options de l'étagère ${shelf.name}"
                        )
                    }
                    DropdownMenu(
                        expanded = menuExpanded,
                        onDismissRequest = { menuExpanded = false },
                        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh
                    ) {
                        DropdownMenuItem(
                            text = { Text("Gérer les livres") },
                            leadingIcon = { Icon(Icons.Rounded.LibraryAdd, contentDescription = null) },
                            onClick = {
                                menuExpanded = false
                                onManageBooks()
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("Collections abonnées") },
                            leadingIcon = { Icon(Icons.Rounded.CollectionsBookmark, contentDescription = null) },
                            onClick = {
                                menuExpanded = false
                                onSubscribeCollections()
                            }
                        )
                        if (count > 1) {
                            DropdownMenuItem(
                                text = { Text("Ordre dans le widget") },
                                leadingIcon = { Icon(Icons.Rounded.SwapVert, contentDescription = null) },
                                onClick = {
                                    menuExpanded = false
                                    onReorder()
                                }
                            )
                        }
                        DropdownMenuItem(
                            text = { Text("Modifier") },
                            leadingIcon = { Icon(Icons.Rounded.Edit, contentDescription = null) },
                            onClick = {
                                menuExpanded = false
                                onEdit()
                            }
                        )
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        DropdownMenuItem(
                            text = { Text("Supprimer", color = MaterialTheme.colorScheme.error) },
                            leadingIcon = {
                                Icon(
                                    Icons.Rounded.Delete,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.error
                                )
                            },
                            onClick = {
                                menuExpanded = false
                                onDelete()
                            }
                        )
                    }
                }
            }

            if (item.books.isNotEmpty()) {
                MiniBookshelfPreview(
                    books = item.books,
                    uniformHeight = false
                )
            } else {
                OutlinedButton(
                    onClick = onManageBooks,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.LibraryAdd,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Ajouter des livres")
                }
            }

            // Subscribed collections row (tappable to manage auto-sync)
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                if (item.linkedCollections.isEmpty()) {
                    AssistChip(
                        onClick = onSubscribeCollections,
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Rounded.CollectionsBookmark,
                                contentDescription = null,
                                modifier = Modifier.size(15.dp)
                            )
                        },
                        label = { Text("Abonner à une collection") }
                    )
                } else {
                    item.linkedCollections.forEach { col ->
                        val colColor = adaptiveAccentColor(
                            parseShelfColor(col.colorHex, MaterialTheme.colorScheme.secondary)
                        )
                        Surface(
                            shape = MaterialTheme.shapes.extraSmall,
                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                            modifier = Modifier
                                .clip(MaterialTheme.shapes.extraSmall)
                                .clickable(onClick = onSubscribeCollections)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.CollectionsBookmark,
                                    contentDescription = null,
                                    tint = colColor,
                                    modifier = Modifier.size(12.dp)
                                )
                                Text(
                                    text = col.name,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                    Surface(
                        shape = MaterialTheme.shapes.extraSmall,
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        modifier = Modifier
                            .clip(MaterialTheme.shapes.extraSmall)
                            .clickable(onClick = onSubscribeCollections)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Add,
                                contentDescription = "Gérer les abonnements",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(13.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CollectionVisualCard(
    item: CollectionUiItem,
    onClick: () -> Unit,
    onManageBooks: () -> Unit,
    onLinkShelves: () -> Unit,
    onUniformStyle: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val col = item.collection
    val count = item.books.size
    val color = adaptiveAccentColor(
        parseShelfColor(col.colorHex, MaterialTheme.colorScheme.primary)
    )
    var menuExpanded by remember { mutableStateOf(false) }

    val statsText = buildString {
        append("$count livre${if (count > 1) "s" else ""}")
        if (item.readCount > 0) append(" · ${item.readCount} lu${if (item.readCount > 1) "s" else ""}")
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.large)
            .clickable(onClick = onClick),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow
        )
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(MaterialTheme.shapes.small)
                        .background(color.copy(alpha = 0.16f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.CollectionsBookmark,
                        contentDescription = null,
                        tint = color,
                        modifier = Modifier.size(22.dp)
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = col.name,
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = statsText,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Box {
                    IconButton(onClick = { menuExpanded = true }) {
                        Icon(
                            imageVector = Icons.Rounded.MoreVert,
                            contentDescription = "Options de la collection ${col.name}"
                        )
                    }
                    DropdownMenu(
                        expanded = menuExpanded,
                        onDismissRequest = { menuExpanded = false },
                        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh
                    ) {
                        DropdownMenuItem(
                            text = { Text("Gérer les livres") },
                            leadingIcon = { Icon(Icons.Rounded.LibraryAdd, contentDescription = null) },
                            onClick = {
                                menuExpanded = false
                                onManageBooks()
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("Étagères associées") },
                            leadingIcon = { Icon(Icons.Rounded.Bookmarks, contentDescription = null) },
                            onClick = {
                                menuExpanded = false
                                onLinkShelves()
                            }
                        )
                        if (count > 0) {
                            DropdownMenuItem(
                                text = { Text("Style de tranche uniforme") },
                                leadingIcon = { Icon(Icons.Rounded.Palette, contentDescription = null) },
                                onClick = {
                                    menuExpanded = false
                                    onUniformStyle()
                                }
                            )
                        }
                        DropdownMenuItem(
                            text = { Text("Modifier") },
                            leadingIcon = { Icon(Icons.Rounded.Edit, contentDescription = null) },
                            onClick = {
                                menuExpanded = false
                                onEdit()
                            }
                        )
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        DropdownMenuItem(
                            text = { Text("Supprimer", color = MaterialTheme.colorScheme.error) },
                            leadingIcon = {
                                Icon(
                                    Icons.Rounded.Delete,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.error
                                )
                            },
                            onClick = {
                                menuExpanded = false
                                onDelete()
                            }
                        )
                    }
                }
            }

            if (item.books.isNotEmpty()) {
                MiniBookshelfPreview(
                    books = item.books,
                    uniformHeight = true
                )
            } else {
                OutlinedButton(
                    onClick = onManageBooks,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.LibraryAdd,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Ajouter des livres")
                }
            }

            // Linked shelves row (tappable to manage auto-sync)
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                if (item.linkedShelves.isEmpty()) {
                    AssistChip(
                        onClick = onLinkShelves,
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Rounded.Bookmarks,
                                contentDescription = null,
                                modifier = Modifier.size(15.dp)
                            )
                        },
                        label = { Text("Associer à une étagère") }
                    )
                } else {
                    item.linkedShelves.forEach { shelf ->
                        val shelfColor = adaptiveAccentColor(
                            parseShelfColor(shelf.colorHex, MaterialTheme.colorScheme.primary)
                        )
                        Surface(
                            shape = MaterialTheme.shapes.extraSmall,
                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                            modifier = Modifier
                                .clip(MaterialTheme.shapes.extraSmall)
                                .clickable(onClick = onLinkShelves)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(8.dp)
                                        .clip(CircleShape)
                                        .background(shelfColor)
                                )
                                Text(
                                    text = shelf.name,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MiniBookshelfPreview(
    books: List<Book>,
    uniformHeight: Boolean
) {
    val displayed = remember(books) { books.take(16) }
    val remaining = (books.size - displayed.size).coerceAtLeast(0)

    Column(modifier = Modifier.fillMaxWidth()) {
        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(3.dp),
            verticalAlignment = Alignment.Bottom,
            contentPadding = PaddingValues(horizontal = 4.dp)
        ) {
            items(displayed, key = { it.id }) { book ->
                val spineHeight = if (uniformHeight) {
                    68.dp
                } else {
                    val seed = when {
                        book.collectionId != null -> ((book.collectionId.hashCode() * 37) and 0x7FFFFFFF) % 12
                        !book.seriesName.isNullOrBlank() -> ((book.seriesName.trim().lowercase().hashCode() * 29) and 0x7FFFFFFF) % 12
                        else -> (book.title.hashCode() and 0x7FFFFFFF) % 12
                    }
                    (60 + seed).dp
                }
                BookSpinePreview(
                    title = book.title,
                    primaryHex = book.spinePrimaryColor,
                    secondaryHex = book.spineSecondaryColor,
                    spineStyle = SpineStyle.fromName(book.spineStyle),
                    spineWidth = 22.dp,
                    spineHeight = spineHeight,
                    volumeNumber = book.seriesVolume
                )
            }
            if (remaining > 0) {
                item(key = "more_indicator") {
                    Surface(
                        shape = MaterialTheme.shapes.extraSmall,
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        modifier = Modifier
                            .height(52.dp)
                            .padding(start = 2.dp)
                    ) {
                        Box(
                            modifier = Modifier.padding(horizontal = 8.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "+$remaining",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
        // Subtle tonal shelf ledge harmonized with Material You surfaces
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(6.dp)
                .clip(RoundedCornerShape(3.dp))
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            MaterialTheme.colorScheme.outlineVariant,
                            MaterialTheme.colorScheme.outline.copy(alpha = 0.65f)
                        )
                    )
                )
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ManageBooksBottomSheet(
    title: String,
    subtitle: String,
    allBooks: List<Book>,
    initialSelectedIds: Set<Long>,
    onDismiss: () -> Unit,
    onSave: (Set<Long>) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val selectedIds = remember(initialSelectedIds) {
        mutableStateListOf<Long>().apply { addAll(initialSelectedIds) }
    }
    var query by remember { mutableStateOf("") }
    var onlySelected by remember { mutableStateOf(false) }

    val filteredBooks = remember(allBooks, query, onlySelected, selectedIds.toList()) {
        val q = query.trim()
        allBooks
            .filter { book ->
                val matchesQuery = q.isEmpty() ||
                    book.title.contains(q, ignoreCase = true) ||
                    book.authors.any { it.contains(q, ignoreCase = true) } ||
                    book.seriesName?.contains(q, ignoreCase = true) == true
                val matchesSelection = !onlySelected || book.id in selectedIds
                matchesQuery && matchesSelection
            }
            .sortedWith(
                compareByDescending<Book> { it.id in initialSelectedIds }
                    .thenBy { it.title.lowercase() }
            )
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        contentColor = MaterialTheme.colorScheme.onSurface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = MaterialTheme.colorScheme.primaryContainer,
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                ) {
                    Text(
                        text = "${selectedIds.size}",
                        style = MaterialTheme.typography.labelLarge,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }

            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                placeholder = { Text("Rechercher un livre ou un auteur…") },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                trailingIcon = {
                    if (query.isNotEmpty()) {
                        IconButton(onClick = { query = "" }) {
                            Icon(Icons.Rounded.Close, contentDescription = "Effacer")
                        }
                    }
                },
                singleLine = true,
                shape = MaterialTheme.shapes.small,
                modifier = Modifier.fillMaxWidth()
            )

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = !onlySelected,
                    onClick = { onlySelected = false },
                    label = { Text("Tous (${allBooks.size})") }
                )
                FilterChip(
                    selected = onlySelected,
                    onClick = { onlySelected = true },
                    label = { Text("Sélectionnés (${selectedIds.size})") }
                )
            }

            if (filteredBooks.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(140.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = if (allBooks.isEmpty()) "Aucun livre dans votre bibliothèque." else "Aucun livre correspondant.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 360.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    items(filteredBooks, key = { it.id }) { book ->
                        val isChecked = book.id in selectedIds
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(MaterialTheme.shapes.small)
                                .clickable {
                                    if (isChecked) selectedIds.remove(book.id) else selectedIds.add(book.id)
                                }
                                .padding(horizontal = 4.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Checkbox(
                                checked = isChecked,
                                onCheckedChange = { checked ->
                                    if (checked) {
                                        if (book.id !in selectedIds) selectedIds.add(book.id)
                                    } else {
                                        selectedIds.remove(book.id)
                                    }
                                }
                            )
                            BookSpinePreview(
                                title = book.title,
                                primaryHex = book.spinePrimaryColor,
                                secondaryHex = book.spineSecondaryColor,
                                spineStyle = SpineStyle.fromName(book.spineStyle),
                                spineWidth = 18.dp,
                                spineHeight = 46.dp,
                                volumeNumber = book.seriesVolume
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = book.title,
                                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                val meta = buildList {
                                    if (book.authors.isNotEmpty()) add(book.authors.joinToString(", "))
                                    if (!book.seriesName.isNullOrBlank()) {
                                        val vol = book.seriesVolume?.let { " #$it" }.orEmpty()
                                        add("${book.seriesName}$vol")
                                    }
                                }.joinToString(" · ")
                                if (meta.isNotEmpty()) {
                                    Text(
                                        text = meta,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                OutlinedButton(
                    onClick = onDismiss,
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Annuler")
                }
                Button(
                    onClick = { onSave(selectedIds.toSet()) },
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Enregistrer")
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ShelfReorderBottomSheet(
    shelfName: String,
    books: List<Book>,
    onDismiss: () -> Unit,
    onSaveOrder: (List<Long>) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val mutableBooks = remember(books) {
        mutableStateListOf<Book>().apply { addAll(books) }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        contentColor = MaterialTheme.colorScheme.onSurface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = "Ordre dans le widget",
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold)
            )
            Text(
                text = "Étagère « $shelfName » — triez rapidement ou ajustez livre par livre.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            // Quick sort presets
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                item {
                    AssistChip(
                        onClick = {
                            val sorted = mutableBooks.sortedBy { it.title.lowercase() }
                            mutableBooks.clear()
                            mutableBooks.addAll(sorted)
                        },
                        label = { Text("Titre A–Z") }
                    )
                }
                item {
                    AssistChip(
                        onClick = {
                            val sorted = mutableBooks.sortedWith(
                                compareBy<Book>(
                                    { it.seriesName.isNullOrBlank() },
                                    { it.seriesName?.lowercase().orEmpty() },
                                    { it.seriesVolume ?: Int.MAX_VALUE },
                                    { it.title.lowercase() }
                                )
                            )
                            mutableBooks.clear()
                            mutableBooks.addAll(sorted)
                        },
                        label = { Text("Série & tome") }
                    )
                }
                item {
                    AssistChip(
                        onClick = {
                            val sorted = mutableBooks.sortedBy {
                                it.authors.firstOrNull()?.lowercase().orEmpty()
                            }
                            mutableBooks.clear()
                            mutableBooks.addAll(sorted)
                        },
                        label = { Text("Auteur") }
                    )
                }
            }

            if (mutableBooks.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(100.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text("Chargement…")
                }
            } else {
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 360.dp)
                ) {
                    items(mutableBooks.size, key = { mutableBooks[it].id }) { index ->
                        val book = mutableBooks[index]
                        Surface(
                            shape = MaterialTheme.shapes.small,
                            color = MaterialTheme.colorScheme.surfaceContainer
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "${index + 1}",
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.width(22.dp)
                                )
                                BookSpinePreview(
                                    title = book.title,
                                    primaryHex = book.spinePrimaryColor,
                                    secondaryHex = book.spineSecondaryColor,
                                    spineStyle = SpineStyle.fromName(book.spineStyle),
                                    spineWidth = 16.dp,
                                    spineHeight = 42.dp,
                                    volumeNumber = book.seriesVolume
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = book.title,
                                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    val sub = book.authors.firstOrNull()
                                    if (!sub.isNullOrBlank()) {
                                        Text(
                                            text = sub,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                                IconButton(
                                    onClick = {
                                        val moved = mutableBooks.removeAt(index)
                                        mutableBooks.add(index - 1, moved)
                                    },
                                    enabled = index > 0
                                ) {
                                    Icon(Icons.Rounded.ArrowUpward, contentDescription = "Monter ${book.title}")
                                }
                                IconButton(
                                    onClick = {
                                        val moved = mutableBooks.removeAt(index)
                                        mutableBooks.add(index + 1, moved)
                                    },
                                    enabled = index < mutableBooks.lastIndex
                                ) {
                                    Icon(Icons.Rounded.ArrowDownward, contentDescription = "Descendre ${book.title}")
                                }
                            }
                        }
                    }
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                OutlinedButton(
                    onClick = onDismiss,
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Annuler")
                }
                Button(
                    onClick = { onSaveOrder(mutableBooks.map { it.id }) },
                    enabled = mutableBooks.isNotEmpty(),
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Enregistrer")
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ShelfCollectionsBottomSheet(
    shelf: Shelf,
    collectionItems: List<CollectionUiItem>,
    subscribedCollectionIds: Set<Long>,
    onToggleCollection: (collectionId: Long, subscribe: Boolean) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        contentColor = MaterialTheme.colorScheme.onSurface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = "Abonnements de « ${shelf.name} »",
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold)
            )
            Text(
                text = "Abonnez cette étagère aux collections souhaitées : leurs livres actuels et futurs y seront ajoutés automatiquement.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            if (collectionItems.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "Aucune collection disponible. Créez-en une d'abord dans l'onglet Collections.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 320.dp)
                ) {
                    items(collectionItems, key = { it.collection.collectionId }) { colItem ->
                        val col = colItem.collection
                        val isSubscribed = col.collectionId in subscribedCollectionIds
                        val colColor = adaptiveAccentColor(
                            parseShelfColor(col.colorHex, MaterialTheme.colorScheme.secondary)
                        )
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(MaterialTheme.shapes.small)
                                .clickable { onToggleCollection(col.collectionId, !isSubscribed) }
                                .padding(horizontal = 4.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Checkbox(
                                checked = isSubscribed,
                                onCheckedChange = { checked -> onToggleCollection(col.collectionId, checked) }
                            )
                            Box(
                                modifier = Modifier
                                    .size(12.dp)
                                    .clip(CircleShape)
                                    .background(colColor)
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Text(
                                text = col.name,
                                style = MaterialTheme.typography.bodyLarge,
                                modifier = Modifier.weight(1f)
                            )
                            Text(
                                text = "${colItem.books.size} livre${if (colItem.books.size > 1) "s" else ""}",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            Button(
                onClick = onDismiss,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Terminé")
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CollectionShelvesBottomSheet(
    collection: BookCollection,
    shelfItems: List<ShelfUiItem>,
    linkedShelfIds: Set<Long>,
    onToggleShelf: (shelfId: Long, attach: Boolean) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        contentColor = MaterialTheme.colorScheme.onSurface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = "Étagères de « ${collection.name} »",
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold)
            )
            Text(
                text = "Les livres actuels et futurs de cette collection rejoindront automatiquement les étagères cochées.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            if (shelfItems.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "Aucune étagère disponible. Créez-en une d'abord.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 320.dp)
                ) {
                    items(shelfItems, key = { it.shelf.shelfId }) { shelfItem ->
                        val shelf = shelfItem.shelf
                        val isLinked = shelf.shelfId in linkedShelfIds
                        val shelfColor = adaptiveAccentColor(
                            parseShelfColor(shelf.colorHex, MaterialTheme.colorScheme.primary)
                        )
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(MaterialTheme.shapes.small)
                                .clickable { onToggleShelf(shelf.shelfId, !isLinked) }
                                .padding(horizontal = 4.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Checkbox(
                                checked = isLinked,
                                onCheckedChange = { checked -> onToggleShelf(shelf.shelfId, checked) }
                            )
                            Box(
                                modifier = Modifier
                                    .size(12.dp)
                                    .clip(CircleShape)
                                    .background(shelfColor)
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Text(
                                text = shelf.name,
                                style = MaterialTheme.typography.bodyLarge,
                                modifier = Modifier.weight(1f)
                            )
                            Text(
                                text = "${shelfItem.books.size}",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            Button(
                onClick = onDismiss,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Terminé")
            }
        }
    }
}

@Composable
private fun CollectionSpineStyleDialog(
    item: CollectionUiItem,
    onDismiss: () -> Unit,
    onApply: (SpineStyle) -> Unit
) {
    val sampleBook = item.books.firstOrNull()
    var selectedStyle by remember(sampleBook?.spineStyle) {
        mutableStateOf(SpineStyle.fromName(sampleBook?.spineStyle))
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        title = { Text("Style de tranche uniforme") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = "Appliquez un même style de tranche aux ${item.books.size} livre${if (item.books.size > 1) "s" else ""} de « ${item.collection.name} » tout en conservant leurs couleurs propres.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    contentPadding = PaddingValues(horizontal = 2.dp)
                ) {
                    items(SpineStyle.entries, key = { it.name }) { style ->
                        val isSelected = selectedStyle == style
                        val containerColor by animateColorAsState(
                            targetValue = if (isSelected) {
                                MaterialTheme.colorScheme.primaryContainer
                            } else {
                                MaterialTheme.colorScheme.surfaceContainer
                            },
                            label = "col_spine_bg"
                        )
                        val borderColor by animateColorAsState(
                            targetValue = if (isSelected) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.outlineVariant
                            },
                            label = "col_spine_border"
                        )
                        Surface(
                            shape = MaterialTheme.shapes.medium,
                            color = containerColor,
                            border = BorderStroke(
                                width = if (isSelected) 2.dp else 1.dp,
                                color = borderColor
                            ),
                            modifier = Modifier
                                .width(76.dp)
                                .clip(MaterialTheme.shapes.medium)
                                .clickable(role = Role.RadioButton) { selectedStyle = style }
                        ) {
                            Column(
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 8.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                BookSpinePreview(
                                    title = sampleBook?.title ?: item.collection.name,
                                    primaryHex = sampleBook?.spinePrimaryColor ?: item.collection.colorHex,
                                    secondaryHex = sampleBook?.spineSecondaryColor,
                                    spineStyle = style,
                                    spineWidth = 28.dp,
                                    spineHeight = 82.dp,
                                    volumeNumber = sampleBook?.seriesVolume
                                )
                                Text(
                                    text = style.label,
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                                    ),
                                    color = if (isSelected) {
                                        MaterialTheme.colorScheme.onPrimaryContainer
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    },
                                    textAlign = TextAlign.Center,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(onClick = { onApply(selectedStyle) }) {
                Text("Appliquer")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Annuler")
            }
        }
    )
}
