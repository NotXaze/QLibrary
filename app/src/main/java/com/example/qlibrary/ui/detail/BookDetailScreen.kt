package com.example.qlibrary.ui.detail

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Bookmarks
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CollectionsBookmark
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.qlibrary.data.local.entity.ReadingStatus
import com.example.qlibrary.ui.components.BookCoverImage
import com.example.qlibrary.ui.components.BookProgressBar
import com.example.qlibrary.ui.components.BookSpinePreview
import com.example.qlibrary.ui.components.CoverSourceBottomSheet
import com.example.qlibrary.ui.components.ReadingProgressBottomSheet
import com.example.qlibrary.ui.components.ShelfAssignmentBottomSheet
import com.example.qlibrary.ui.components.ShelfColorPalette
import com.example.qlibrary.ui.components.ShelfEditorDialog
import com.example.qlibrary.ui.components.SpineColorEditorDialog
import com.example.qlibrary.ui.components.StarRatingBar
import com.example.qlibrary.ui.components.adaptiveAccentColor
import com.example.qlibrary.ui.components.displayLabel
import com.example.qlibrary.ui.components.parseShelfColor
import com.example.qlibrary.ui.components.rememberCoverImagePicker
import com.example.qlibrary.util.CoverImageStorage
import com.example.qlibrary.util.SpineStyle
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun BookDetailScreen(
    viewModel: BookDetailViewModel,
    onNavigateBack: () -> Unit,
    onEditClick: (Long) -> Unit,
    modifier: Modifier = Modifier
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val scrollBehavior = TopAppBarDefaults.pinnedScrollBehavior()
    var showShelfSheet by remember { mutableStateOf(false) }
    var showProgressSheet by remember { mutableStateOf(false) }
    var showDeleteDialog by remember { mutableStateOf(false) }
    var showNotesDialog by remember { mutableStateOf(false) }
    var showSpineDialog by remember { mutableStateOf(false) }
    var showCollectionDialog by remember { mutableStateOf(false) }
    var showCreateCollectionDialog by remember { mutableStateOf(false) }
    var showCoverSourceSheet by remember { mutableStateOf(false) }
    val context = LocalContext.current
    val coverPicker = rememberCoverImagePicker { newCoverUrl ->
        val previousUrl = uiState.bookWithShelves?.book?.coverUrl
        viewModel.updateCoverUrl(newCoverUrl)
        if (previousUrl != newCoverUrl) {
            CoverImageStorage.deleteIfLocalCover(context, previousUrl)
        }
    }

    val dateFormatter = remember { SimpleDateFormat("dd MMM yyyy", Locale.FRANCE) }

    Scaffold(
        modifier = modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        contentWindowInsets = WindowInsets.safeDrawing,
        topBar = {
            TopAppBar(
                scrollBehavior = scrollBehavior,
                title = { Text("Fiche du livre") },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface,
                    scrolledContainerColor = MaterialTheme.colorScheme.surfaceContainer
                ),
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Retour"
                        )
                    }
                },
                actions = {
                    val currentBook = uiState.bookWithShelves
                    if (currentBook != null) {
                        IconButton(onClick = { onEditClick(currentBook.book.id) }) {
                            Icon(
                                imageVector = Icons.Rounded.Edit,
                                contentDescription = "Modifier le livre"
                            )
                        }
                        IconButton(onClick = { showDeleteDialog = true }) {
                            Icon(
                                imageVector = Icons.Rounded.Delete,
                                contentDescription = "Supprimer le livre",
                                tint = MaterialTheme.colorScheme.error
                            )
                        }
                    }
                }
            )
        }
    ) { innerPadding ->
        val bookWithShelves = uiState.bookWithShelves
        when {
            uiState.isLoading -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator()
                }
            }
            bookWithShelves == null -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "Ce livre est introuvable.",
                        style = MaterialTheme.typography.bodyLarge
                    )
                }
            }
            else -> {
                val book = bookWithShelves.book
                val shelves = bookWithShelves.shelves

                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 20.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(20.dp)
                ) {
                    // Header: Cover + title/authors/series
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .width(116.dp)
                                .height(174.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .clickable(enabled = !coverPicker.isProcessing) {
                                    showCoverSourceSheet = true
                                }
                        ) {
                            BookCoverImage(
                                coverUrl = book.coverUrl,
                                contentDescription = "Couverture de ${book.title}",
                                modifier = Modifier.fillMaxSize(),
                                cornerRadius = 12.dp
                            )
                            Surface(
                                color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.92f),
                                contentColor = MaterialTheme.colorScheme.onSurface,
                                shape = CircleShape,
                                shadowElevation = 2.dp,
                                modifier = Modifier
                                    .align(Alignment.BottomEnd)
                                    .padding(6.dp)
                                    .size(30.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Rounded.PhotoCamera,
                                        contentDescription = "Modifier la couverture",
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                            if (coverPicker.isProcessing) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .background(MaterialTheme.colorScheme.scrim.copy(alpha = 0.5f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    CircularProgressIndicator(
                                        color = Color.White,
                                        modifier = Modifier.size(28.dp),
                                        strokeWidth = 3.dp
                                    )
                                }
                            }
                        }
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = book.title,
                                style = MaterialTheme.typography.headlineSmall
                            )
                            if (!book.subtitle.isNullOrBlank()) {
                                Text(
                                    text = book.subtitle,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            if (book.authors.isNotEmpty()) {
                                Text(
                                    text = book.authors.joinToString(", "),
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                            if (!book.seriesName.isNullOrBlank()) {
                                val volumeText = book.seriesVolume?.let { " · Tome $it" }.orEmpty()
                                Surface(
                                    color = MaterialTheme.colorScheme.primaryContainer,
                                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                    shape = MaterialTheme.shapes.small
                                ) {
                                    Text(
                                        text = "${book.seriesName}$volumeText",
                                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.height(4.dp))
                            StarRatingBar(
                                rating = book.userRating,
                                starSize = 24.dp,
                                onRatingChanged = { newRating -> viewModel.updateRating(newRating) }
                            )
                        }
                    }

                    // Reading status selector
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = "Statut de lecture",
                            style = MaterialTheme.typography.titleMedium
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            ReadingStatus.entries.forEach { status ->
                                val isSelected = book.readingStatus == status
                                FilterChip(
                                    selected = isSelected,
                                    onClick = { viewModel.updateReadingStatus(status) },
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
                    }

                    // Reading progress card
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        shape = MaterialTheme.shapes.large,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(MaterialTheme.shapes.large)
                            .clickable { showProgressSheet = true }
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Progression",
                                    style = MaterialTheme.typography.titleMedium
                                )
                                TextButton(onClick = { showProgressSheet = true }) {
                                    Text("Mettre à jour")
                                }
                            }
                            if (book.pageCount > 0) {
                                BookProgressBar(
                                    currentPage = book.currentPage,
                                    pageCount = book.pageCount
                                )
                            } else {
                                Text(
                                    text = if (book.currentPage > 0) {
                                        "Page ${book.currentPage} (total non renseigné)"
                                    } else {
                                        "Touchez pour renseigner le nombre de pages"
                                    },
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            if (book.startDate != null || book.finishDate != null) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(16.dp)
                                ) {
                                    book.startDate?.let {
                                        Text(
                                            text = "Début : ${dateFormatter.format(Date(it))}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    book.finishDate?.let {
                                        Text(
                                            text = "Fin : ${dateFormatter.format(Date(it))}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Shelves
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Étagères",
                                style = MaterialTheme.typography.titleMedium
                            )
                            TextButton(onClick = { showShelfSheet = true }) {
                                Icon(
                                    imageVector = Icons.Rounded.Bookmarks,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Gérer")
                            }
                        }
                        if (shelves.isEmpty()) {
                            OutlinedButton(onClick = { showShelfSheet = true }) {
                                Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Classer dans une étagère")
                            }
                        } else {
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                shelves.forEach { shelf ->
                                    val color = adaptiveAccentColor(
                                        parseShelfColor(shelf.colorHex, MaterialTheme.colorScheme.primary)
                                    )
                                    AssistChip(
                                        onClick = { showShelfSheet = true },
                                        label = { Text(shelf.name) },
                                        leadingIcon = {
                                            Box(
                                                modifier = Modifier
                                                    .size(10.dp)
                                                    .clip(CircleShape)
                                                    .background(color)
                                            )
                                        }
                                    )
                                }
                            }
                        }
                    }

                    // Collection / Série
                    val currentCollection = uiState.allCollections.find { it.collectionId == book.collectionId }
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Collection / Série",
                                style = MaterialTheme.typography.titleMedium
                            )
                            TextButton(onClick = { showCollectionDialog = true }) {
                                Text(if (currentCollection == null) "Choisir" else "Modifier")
                            }
                        }
                        if (currentCollection == null) {
                            OutlinedButton(onClick = { showCollectionDialog = true }) {
                                Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Associer à une collection / série")
                            }
                        } else {
                            val colColor = adaptiveAccentColor(
                                parseShelfColor(currentCollection.colorHex, MaterialTheme.colorScheme.primary)
                            )
                            val volumeSuffix = book.seriesVolume?.let { " · Tome $it" }.orEmpty()
                            AssistChip(
                                onClick = { showCollectionDialog = true },
                                label = { Text("${currentCollection.name}$volumeSuffix") },
                                leadingIcon = {
                                    Box(
                                        modifier = Modifier
                                            .size(10.dp)
                                            .clip(CircleShape)
                                            .background(colColor)
                                    )
                                }
                            )
                        }
                    }

                    // Spine preview & customization
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        shape = MaterialTheme.shapes.large,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(MaterialTheme.shapes.large)
                            .clickable { showSpineDialog = true }
                    ) {
                        Row(
                            modifier = Modifier.padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(16.dp)
                        ) {
                            BookSpinePreview(
                                title = book.title,
                                primaryHex = book.spinePrimaryColor,
                                secondaryHex = book.spineSecondaryColor,
                                spineStyle = SpineStyle.fromName(book.spineStyle),
                                spineWidth = 34.dp,
                                spineHeight = 110.dp,
                                volumeNumber = book.seriesVolume
                            )
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = "Tranche (widget)",
                                    style = MaterialTheme.typography.titleMedium
                                )
                                Text(
                                    text = "Style « ${SpineStyle.fromName(book.spineStyle).label} » utilisé sur les widgets d'écran d'accueil.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                TextButton(
                                    onClick = { showSpineDialog = true },
                                    modifier = Modifier.padding(top = 2.dp)
                                ) {
                                    Text("Personnaliser")
                                }
                            }
                        }
                    }

                    // Personal Notes
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        shape = MaterialTheme.shapes.large,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(MaterialTheme.shapes.large)
                            .clickable { showNotesDialog = true }
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Notes personnelles",
                                    style = MaterialTheme.typography.titleMedium
                                )
                                TextButton(onClick = { showNotesDialog = true }) {
                                    Text(if (book.userNotes.isNullOrBlank()) "Ajouter" else "Modifier")
                                }
                            }
                            Text(
                                text = book.userNotes?.takeIf { it.isNotBlank() }
                                    ?: "Aucun commentaire enregistré.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = if (book.userNotes.isNullOrBlank()) {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                } else {
                                    MaterialTheme.colorScheme.onSurface
                                }
                            )
                        }
                    }

                    // Synopsis
                    if (!book.description.isNullOrBlank()) {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                text = "Résumé",
                                style = MaterialTheme.typography.titleMedium
                            )
                            Text(
                                text = book.description,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    // Metadata card
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        shape = MaterialTheme.shapes.large,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = "Informations",
                                style = MaterialTheme.typography.titleMedium
                            )
                            HorizontalDivider(
                                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)
                            )
                            book.publisher?.let { MetadataRow("Éditeur", it) }
                            book.publishedDate?.let { MetadataRow("Publication", it) }
                            book.isbn13?.let { MetadataRow("ISBN-13", it) }
                            book.isbn10?.let { MetadataRow("ISBN-10", it) }
                            if (book.pageCount > 0) MetadataRow("Pages", "${book.pageCount}")
                            MetadataRow("Ajouté le", dateFormatter.format(Date(book.addedAt)))
                        }
                    }

                    Spacer(modifier = Modifier.height(20.dp))
                }

                if (showCollectionDialog) {
                    AlertDialog(
                        onDismissRequest = { showCollectionDialog = false },
                        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                        title = { Text("Choisir une collection") },
                        text = {
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                if (uiState.allCollections.isEmpty()) {
                                    Text(
                                        text = "Aucune collection créée.",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                } else {
                                    FlowRow(
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        FilterChip(
                                            selected = book.collectionId == null,
                                            onClick = {
                                                viewModel.updateCollection(null)
                                                showCollectionDialog = false
                                            },
                                            label = { Text("Aucune") }
                                        )
                                        uiState.allCollections.forEach { col ->
                                            FilterChip(
                                                selected = book.collectionId == col.collectionId,
                                                onClick = {
                                                    viewModel.updateCollection(col.collectionId)
                                                    showCollectionDialog = false
                                                },
                                                label = { Text(col.name) }
                                            )
                                        }
                                    }
                                }
                            }
                        },
                        confirmButton = {
                            TextButton(onClick = {
                                showCollectionDialog = false
                                showCreateCollectionDialog = true
                            }) {
                                Text("Nouvelle collection")
                            }
                        },
                        dismissButton = {
                            TextButton(onClick = { showCollectionDialog = false }) {
                                Text("Fermer")
                            }
                        }
                    )
                }

                if (showCreateCollectionDialog) {
                    ShelfEditorDialog(
                        initialName = "",
                        initialColorHex = ShelfColorPalette.first(),
                        title = "Nouvelle collection",
                        confirmLabel = "Créer",
                        fieldLabel = "Nom de la collection",
                        placeholder = "ex. Folio, Pléiade, Dune…",
                        icon = Icons.Rounded.CollectionsBookmark,
                        onDismiss = { showCreateCollectionDialog = false },
                        onConfirm = { name, colorHex ->
                            showCreateCollectionDialog = false
                            viewModel.createAndAssignCollection(name, colorHex)
                        }
                    )
                }

                if (showSpineDialog) {
                    SpineColorEditorDialog(
                        bookTitle = book.title,
                        coverUrl = book.coverUrl,
                        initialPrimaryHex = book.spinePrimaryColor,
                        initialSecondaryHex = book.spineSecondaryColor,
                        initialStyle = SpineStyle.fromName(book.spineStyle),
                        volumeNumber = book.seriesVolume,
                        onDismiss = { showSpineDialog = false },
                        onConfirm = { primaryHex, secondaryHex, style ->
                            showSpineDialog = false
                            viewModel.updateSpineColors(primaryHex, secondaryHex, style.name)
                        }
                    )
                }

                if (showShelfSheet) {
                    ShelfAssignmentBottomSheet(
                        allShelves = uiState.allShelves,
                        assignedShelfIds = shelves.map { it.shelfId }.toSet(),
                        onDismiss = { showShelfSheet = false },
                        onConfirmSelection = { ids ->
                            viewModel.updateShelves(ids)
                        },
                        onCreateShelf = { name, colorHex ->
                            viewModel.createAndAssignShelf(name, colorHex)
                        }
                    )
                }

                if (showProgressSheet) {
                    ReadingProgressBottomSheet(
                        currentPage = book.currentPage,
                        pageCount = book.pageCount,
                        onDismiss = { showProgressSheet = false },
                        onSave = { current, total -> viewModel.updateProgress(current, total) }
                    )
                }

                if (showNotesDialog) {
                    var notesText by remember(book.userNotes) { mutableStateOf(book.userNotes.orEmpty()) }
                    AlertDialog(
                        onDismissRequest = { showNotesDialog = false },
                        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                        title = { Text("Notes personnelles") },
                        text = {
                            OutlinedTextField(
                                value = notesText,
                                onValueChange = { notesText = it },
                                label = { Text("Votre avis ou commentaire") },
                                minLines = 4,
                                maxLines = 8,
                                modifier = Modifier.fillMaxWidth()
                            )
                        },
                        confirmButton = {
                            Button(onClick = {
                                viewModel.updateNotes(notesText)
                                showNotesDialog = false
                            }) {
                                Text("Enregistrer")
                            }
                        },
                        dismissButton = {
                            TextButton(onClick = { showNotesDialog = false }) {
                                Text("Annuler")
                            }
                        }
                    )
                }

                if (showCoverSourceSheet) {
                    CoverSourceBottomSheet(
                        hasExistingCover = !book.coverUrl.isNullOrBlank(),
                        onDismiss = { showCoverSourceSheet = false },
                        onTakePhoto = coverPicker.takePhoto,
                        onPickFromGallery = coverPicker.pickFromGallery,
                        onRemoveCover = {
                            val previousUrl = book.coverUrl
                            viewModel.updateCoverUrl(null)
                            CoverImageStorage.deleteIfLocalCover(context, previousUrl)
                        }
                    )
                }

                if (showDeleteDialog) {
                    AlertDialog(
                        onDismissRequest = { showDeleteDialog = false },
                        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                        icon = {
                            Icon(
                                imageVector = Icons.Rounded.Delete,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.error
                            )
                        },
                        title = { Text("Supprimer ce livre ?") },
                        text = {
                            Text("« ${book.title} » sera définitivement retiré de votre bibliothèque.")
                        },
                        confirmButton = {
                            Button(
                                onClick = {
                                    showDeleteDialog = false
                                    viewModel.deleteBook(onDeleted = {
                                        onNavigateBack()
                                    })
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
                            TextButton(onClick = { showDeleteDialog = false }) {
                                Text("Annuler")
                            }
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun MetadataRow(label: String, value: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}
