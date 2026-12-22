package com.example.qlibrary.ui.library

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Sort
import androidx.compose.material.icons.rounded.AutoStories
import androidx.compose.material.icons.rounded.BookmarkAdded
import androidx.compose.material.icons.rounded.Bookmarks
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CollectionsBookmark
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SelectAll
import androidx.compose.material.icons.rounded.ViewAgenda
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.qlibrary.data.local.entity.ReadingStatus
import com.example.qlibrary.data.local.relation.BookWithShelves
import com.example.qlibrary.data.repository.SortOrder
import com.example.qlibrary.ui.components.BookCoverImage
import com.example.qlibrary.ui.components.BookProgressBar
import com.example.qlibrary.ui.components.BulkCollectionBottomSheet
import com.example.qlibrary.ui.components.BulkStatusBottomSheet
import com.example.qlibrary.ui.components.EmptyStateView
import com.example.qlibrary.ui.components.ShelfAssignmentBottomSheet
import com.example.qlibrary.ui.components.StarRatingBar
import com.example.qlibrary.ui.components.StatusBadge
import com.example.qlibrary.ui.components.displayLabel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LibraryScreen(
    viewModel: LibraryViewModel,
    onBookClick: (Long) -> Unit,
    onSearchClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val haptic = LocalHapticFeedback.current
    val snackbarHostState = remember { SnackbarHostState() }
    val scrollBehavior = TopAppBarDefaults.pinnedScrollBehavior()

    var showSortMenu by remember { mutableStateOf(false) }
    var showBulkStatusSheet by remember { mutableStateOf(false) }
    var showBulkShelfSheet by remember { mutableStateOf(false) }
    var showBulkCollectionSheet by remember { mutableStateOf(false) }
    var showBulkDeleteDialog by remember { mutableStateOf(false) }

    val isSelectionMode = uiState.isSelectionMode
    val selectedCount = uiState.selectedBookIds.size

    BackHandler(enabled = isSelectionMode) {
        viewModel.clearSelection()
    }

    LaunchedEffect(uiState.snackbarMessage) {
        uiState.snackbarMessage?.let { message ->
            snackbarHostState.showSnackbar(message)
            viewModel.clearSnackbar()
        }
    }

    val hasActiveFilter = uiState.filter.selectedStatus != null ||
        uiState.filter.selectedShelfId != null ||
        uiState.filter.selectedCollectionId != null ||
        uiState.filter.selectedSeries != null

    Scaffold(
        modifier = modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        contentWindowInsets = WindowInsets.safeDrawing.only(
            WindowInsetsSides.Top + WindowInsetsSides.Horizontal
        ),
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            if (isSelectionMode) {
                TopAppBar(
                    navigationIcon = {
                        IconButton(onClick = { viewModel.clearSelection() }) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "Annuler la sélection"
                            )
                        }
                    },
                    title = {
                        Text(
                            text = "$selectedCount sélectionné${if (selectedCount > 1) "s" else ""}",
                            fontWeight = FontWeight.Bold
                        )
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.secondaryContainer,
                        titleContentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                        navigationIconContentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                        actionIconContentColor = MaterialTheme.colorScheme.onSecondaryContainer
                    ),
                    actions = {
                        IconButton(onClick = { viewModel.selectAllVisible() }) {
                            Icon(
                                imageVector = Icons.Rounded.SelectAll,
                                contentDescription = "Tout sélectionner"
                            )
                        }
                    }
                )
            } else {
                TopAppBar(
                    scrollBehavior = scrollBehavior,
                    title = {
                        Column {
                            Text(
                                text = "Ma bibliothèque",
                                fontWeight = FontWeight.Bold
                            )
                            if (!uiState.isLoading) {
                                Text(
                                    text = "${uiState.books.size} livre${if (uiState.books.size > 1) "s" else ""}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.surface,
                        scrolledContainerColor = MaterialTheme.colorScheme.surfaceContainer
                    ),
                    actions = {
                        IconButton(onClick = onSearchClick) {
                            Icon(
                                imageVector = Icons.Rounded.Search,
                                contentDescription = "Rechercher"
                            )
                        }
                        IconButton(onClick = { viewModel.toggleViewMode() }) {
                            Icon(
                                imageVector = if (uiState.isGridView) Icons.Rounded.ViewAgenda else Icons.Rounded.GridView,
                                contentDescription = if (uiState.isGridView) "Affichage en liste" else "Affichage en grille"
                            )
                        }
                        Box {
                            IconButton(onClick = { showSortMenu = true }) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.Sort,
                                    contentDescription = "Trier"
                                )
                            }
                            DropdownMenu(
                                expanded = showSortMenu,
                                onDismissRequest = { showSortMenu = false },
                                containerColor = MaterialTheme.colorScheme.surfaceContainerHigh
                            ) {
                                SortOrder.entries.forEach { order ->
                                    val isCurrent = uiState.filter.sortOrder == order
                                    DropdownMenuItem(
                                        text = {
                                            Text(
                                                text = order.displayLabel(),
                                                fontWeight = if (isCurrent) FontWeight.SemiBold else FontWeight.Normal,
                                                color = if (isCurrent) {
                                                    MaterialTheme.colorScheme.primary
                                                } else {
                                                    MaterialTheme.colorScheme.onSurface
                                                }
                                            )
                                        },
                                        leadingIcon = if (isCurrent) {
                                            {
                                                Icon(
                                                    imageVector = Icons.Rounded.Check,
                                                    contentDescription = null,
                                                    tint = MaterialTheme.colorScheme.primary
                                                )
                                            }
                                        } else null,
                                        onClick = {
                                            viewModel.setSortOrder(order)
                                            showSortMenu = false
                                        }
                                    )
                                }
                            }
                        }
                    }
                )
            }
        },
        bottomBar = {
            AnimatedVisibility(
                visible = isSelectionMode,
                enter = slideInVertically(initialOffsetY = { it }) + fadeIn(),
                exit = slideOutVertically(targetOffsetY = { it }) + fadeOut()
            ) {
                BulkActionBar(
                    onStatusClick = { showBulkStatusSheet = true },
                    onShelvesClick = { showBulkShelfSheet = true },
                    onCollectionClick = { showBulkCollectionSheet = true },
                    onDeleteClick = { showBulkDeleteDialog = true }
                )
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            // Status filter chips
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                item {
                    val isAllSelected = uiState.filter.selectedStatus == null
                    FilterChip(
                        selected = isAllSelected,
                        onClick = { viewModel.setStatusFilter(null) },
                        leadingIcon = if (isAllSelected) {
                            {
                                Icon(
                                    imageVector = Icons.Rounded.Check,
                                    contentDescription = null,
                                    modifier = Modifier.size(FilterChipDefaults.IconSize)
                                )
                            }
                        } else null,
                        label = { Text("Tous") }
                    )
                }
                items(ReadingStatus.entries) { status ->
                    val isSelected = uiState.filter.selectedStatus == status
                    FilterChip(
                        selected = isSelected,
                        onClick = {
                            viewModel.setStatusFilter(if (isSelected) null else status)
                        },
                        leadingIcon = if (isSelected) {
                            {
                                Icon(
                                    imageVector = Icons.Rounded.Check,
                                    contentDescription = null,
                                    modifier = Modifier.size(FilterChipDefaults.IconSize)
                                )
                            }
                        } else null,
                        label = { Text(status.displayLabel()) }
                    )
                }
            }

            // Active shelf / collection / series chips
            val selectedShelf = uiState.shelves.find { it.shelfId == uiState.filter.selectedShelfId }
            val selectedCollection = uiState.collections.find { it.collectionId == uiState.filter.selectedCollectionId }
            val selectedSeries = uiState.filter.selectedSeries
            if (selectedShelf != null || selectedCollection != null || selectedSeries != null) {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 2.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (selectedShelf != null) {
                        item {
                            FilterChip(
                                selected = true,
                                onClick = { viewModel.setShelfFilter(null) },
                                label = { Text("Étagère : ${selectedShelf.name}") },
                                trailingIcon = {
                                    Icon(
                                        Icons.Rounded.Close,
                                        contentDescription = "Retirer le filtre étagère",
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            )
                        }
                    }
                    if (selectedCollection != null) {
                        item {
                            FilterChip(
                                selected = true,
                                onClick = { viewModel.setCollectionFilter(null) },
                                label = { Text("Collection : ${selectedCollection.name}") },
                                trailingIcon = {
                                    Icon(
                                        Icons.Rounded.Close,
                                        contentDescription = "Retirer le filtre collection",
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            )
                        }
                    }
                    if (selectedSeries != null) {
                        item {
                            FilterChip(
                                selected = true,
                                onClick = { viewModel.setSeriesFilter(null) },
                                label = { Text("Série : $selectedSeries") },
                                trailingIcon = {
                                    Icon(
                                        Icons.Rounded.Close,
                                        contentDescription = "Retirer le filtre série",
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            )
                        }
                    }
                }
            }

            when {
                uiState.isLoading -> {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator()
                    }
                }
                uiState.books.isEmpty() -> {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center
                    ) {
                        EmptyStateView(
                            icon = Icons.Rounded.AutoStories,
                            title = if (hasActiveFilter) "Aucun livre trouvé" else "Votre bibliothèque est vide",
                            subtitle = if (hasActiveFilter) {
                                "Essayez de modifier ou réinitialiser vos filtres."
                            } else {
                                "Appuyez sur « Ajouter » pour scanner un code-barres ISBN ou rechercher un livre."
                            },
                            action = if (hasActiveFilter) {
                                {
                                    TextButton(onClick = { viewModel.clearFilters() }) {
                                        Text("Réinitialiser les filtres")
                                    }
                                }
                            } else null
                        )
                    }
                }
                uiState.isGridView -> {
                    LazyVerticalGrid(
                        columns = GridCells.Adaptive(minSize = 140.dp),
                        contentPadding = PaddingValues(
                            start = 16.dp,
                            end = 16.dp,
                            top = 8.dp,
                            bottom = if (isSelectionMode) 24.dp else 96.dp
                        ),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        items(uiState.books, key = { it.book.id }) { item ->
                            val isSelected = item.book.id in uiState.selectedBookIds
                            BookGridCard(
                                item = item,
                                isSelected = isSelected,
                                onClick = {
                                    if (isSelectionMode) {
                                        viewModel.toggleBookSelection(item.book.id)
                                    } else {
                                        onBookClick(item.book.id)
                                    }
                                },
                                onLongClick = {
                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                    viewModel.toggleBookSelection(item.book.id)
                                }
                            )
                        }
                    }
                }
                else -> {
                    LazyColumn(
                        contentPadding = PaddingValues(
                            start = 16.dp,
                            end = 16.dp,
                            top = 8.dp,
                            bottom = if (isSelectionMode) 24.dp else 96.dp
                        ),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        items(uiState.books, key = { it.book.id }) { item ->
                            val isSelected = item.book.id in uiState.selectedBookIds
                            BookListCard(
                                item = item,
                                isSelected = isSelected,
                                onClick = {
                                    if (isSelectionMode) {
                                        viewModel.toggleBookSelection(item.book.id)
                                    } else {
                                        onBookClick(item.book.id)
                                    }
                                },
                                onLongClick = {
                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                    viewModel.toggleBookSelection(item.book.id)
                                }
                            )
                        }
                    }
                }
            }
        }
    }

    if (showBulkStatusSheet && isSelectionMode) {
        BulkStatusBottomSheet(
            selectedCount = selectedCount,
            onDismiss = { showBulkStatusSheet = false },
            onSelectStatus = { status ->
                viewModel.updateSelectedBooksStatus(status, status.displayLabel())
            }
        )
    }

    if (showBulkShelfSheet && isSelectionMode) {
        ShelfAssignmentBottomSheet(
            allShelves = uiState.shelves,
            assignedShelfIds = emptySet(),
            title = "Ajouter aux étagères",
            confirmLabel = "Ajouter",
            onDismiss = { showBulkShelfSheet = false },
            onConfirmSelection = { shelfIds ->
                if (shelfIds.isNotEmpty()) {
                    viewModel.addSelectedBooksToShelves(shelfIds)
                }
            },
            onCreateShelf = { name, colorHex ->
                viewModel.createShelf(name, colorHex)
            }
        )
    }

    if (showBulkCollectionSheet && isSelectionMode) {
        BulkCollectionBottomSheet(
            allCollections = uiState.collections,
            selectedCount = selectedCount,
            onDismiss = { showBulkCollectionSheet = false },
            onSelectCollection = { collection ->
                viewModel.setSelectedBooksCollection(collection?.collectionId, collection?.name)
            },
            onCreateAndAssignCollection = { name, colorHex ->
                viewModel.createAndAssignSelectedToCollection(name, colorHex)
            }
        )
    }

    if (showBulkDeleteDialog && isSelectionMode) {
        AlertDialog(
            onDismissRequest = { showBulkDeleteDialog = false },
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            icon = {
                Icon(
                    imageVector = Icons.Rounded.Delete,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.error
                )
            },
            title = {
                Text(
                    text = if (selectedCount > 1) {
                        "Supprimer $selectedCount livres ?"
                    } else {
                        "Supprimer ce livre ?"
                    }
                )
            },
            text = {
                Text("Cette action est définitive et supprimera les livres sélectionnés de votre bibliothèque.")
            },
            confirmButton = {
                Button(
                    onClick = {
                        showBulkDeleteDialog = false
                        viewModel.deleteSelectedBooks()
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
                TextButton(onClick = { showBulkDeleteDialog = false }) {
                    Text("Annuler")
                }
            }
        )
    }
}

@Composable
private fun BulkActionBar(
    onStatusClick: () -> Unit,
    onShelvesClick: () -> Unit,
    onCollectionClick: () -> Unit,
    onDeleteClick: () -> Unit
) {
    Surface(
        tonalElevation = 3.dp,
        shadowElevation = 6.dp,
        color = MaterialTheme.colorScheme.surfaceContainerHigh
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 8.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically
        ) {
            BulkActionItem(
                icon = Icons.Rounded.BookmarkAdded,
                label = "Statut",
                onClick = onStatusClick,
                modifier = Modifier.weight(1f)
            )
            BulkActionItem(
                icon = Icons.Rounded.Bookmarks,
                label = "Étagères",
                onClick = onShelvesClick,
                modifier = Modifier.weight(1f)
            )
            BulkActionItem(
                icon = Icons.Rounded.CollectionsBookmark,
                label = "Collection",
                onClick = onCollectionClick,
                modifier = Modifier.weight(1f)
            )
            BulkActionItem(
                icon = Icons.Rounded.Delete,
                label = "Supprimer",
                onClick = onDeleteClick,
                isDestructive = true,
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun BulkActionItem(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    isDestructive: Boolean = false
) {
    val tint = if (isDestructive) {
        MaterialTheme.colorScheme.error
    } else {
        MaterialTheme.colorScheme.onSurface
    }
    Column(
        modifier = modifier
            .clip(MaterialTheme.shapes.medium)
            .clickable(onClick = onClick)
            .padding(vertical = 8.dp, horizontal = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = tint,
            modifier = Modifier.size(22.dp)
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = tint,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun SelectionCheckBadge(modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .size(24.dp)
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.primary),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = Icons.Rounded.Check,
            contentDescription = "Sélectionné",
            tint = MaterialTheme.colorScheme.onPrimary,
            modifier = Modifier.size(16.dp)
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun BookListCard(
    item: BookWithShelves,
    isSelected: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit
) {
    val book = item.book
    val containerColor by animateColorAsState(
        targetValue = if (isSelected) {
            MaterialTheme.colorScheme.secondaryContainer
        } else {
            MaterialTheme.colorScheme.surfaceContainerLow
        },
        label = "book_list_card_bg"
    )
    val borderColor by animateColorAsState(
        targetValue = if (isSelected) {
            MaterialTheme.colorScheme.primary
        } else {
            Color.Transparent
        },
        label = "book_list_card_border"
    )

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.medium)
            .combinedClickable(
                onClick = onClick,
                onLongClick = onLongClick
            ),
        shape = MaterialTheme.shapes.medium,
        border = if (isSelected) BorderStroke(2.dp, borderColor) else null,
        colors = CardDefaults.cardColors(containerColor = containerColor)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.Top
        ) {
            Box {
                BookCoverImage(
                    coverUrl = book.coverUrl,
                    contentDescription = "Couverture de ${book.title}",
                    modifier = Modifier
                        .width(68.dp)
                        .height(102.dp)
                )
                if (isSelected) {
                    SelectionCheckBadge(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(4.dp)
                    )
                }
            }
            Spacer(modifier = Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = book.title,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                if (book.authors.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = book.authors.joinToString(", "),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                if (!book.seriesName.isNullOrBlank()) {
                    Spacer(modifier = Modifier.height(2.dp))
                    val volumeSuffix = book.seriesVolume?.let { " · T.$it" }.orEmpty()
                    Text(
                        text = "${book.seriesName}$volumeSuffix",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    StatusBadge(status = book.readingStatus)
                    if (book.userRating > 0) {
                        StarRatingBar(rating = book.userRating, starSize = 15.dp)
                    }
                }
                if (book.readingStatus == ReadingStatus.READING && book.pageCount > 0) {
                    Spacer(modifier = Modifier.height(8.dp))
                    BookProgressBar(
                        currentPage = book.currentPage,
                        pageCount = book.pageCount
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun BookGridCard(
    item: BookWithShelves,
    isSelected: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit
) {
    val book = item.book
    val containerColor by animateColorAsState(
        targetValue = if (isSelected) {
            MaterialTheme.colorScheme.secondaryContainer
        } else {
            MaterialTheme.colorScheme.surfaceContainerLow
        },
        label = "book_grid_card_bg"
    )
    val borderColor by animateColorAsState(
        targetValue = if (isSelected) {
            MaterialTheme.colorScheme.primary
        } else {
            Color.Transparent
        },
        label = "book_grid_card_border"
    )

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.medium)
            .combinedClickable(
                onClick = onClick,
                onLongClick = onLongClick
            ),
        shape = MaterialTheme.shapes.medium,
        border = if (isSelected) BorderStroke(2.dp, borderColor) else null,
        colors = CardDefaults.cardColors(containerColor = containerColor)
    ) {
        Column(modifier = Modifier.padding(10.dp)) {
            Box {
                BookCoverImage(
                    coverUrl = book.coverUrl,
                    contentDescription = "Couverture de ${book.title}",
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(2f / 3f)
                )
                if (isSelected) {
                    SelectionCheckBadge(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(6.dp)
                    )
                }
            }
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = book.title,
                style = MaterialTheme.typography.titleSmall,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            if (book.authors.isNotEmpty()) {
                Text(
                    text = book.authors.joinToString(", "),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(modifier = Modifier.height(6.dp))
            StatusBadge(status = book.readingStatus)
        }
    }
}
