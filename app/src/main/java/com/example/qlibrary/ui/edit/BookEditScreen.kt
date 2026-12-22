package com.example.qlibrary.ui.edit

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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AutoStories
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.qlibrary.data.local.entity.ReadingStatus
import com.example.qlibrary.ui.components.BookCoverImage
import com.example.qlibrary.ui.components.BookSpinePreview
import com.example.qlibrary.ui.components.SpineColorEditorDialog
import com.example.qlibrary.ui.components.StarRatingBar
import com.example.qlibrary.ui.components.displayLabel
import com.example.qlibrary.ui.components.rememberCoverImagePicker
import com.example.qlibrary.util.SpineStyle

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun BookEditScreen(
    viewModel: BookEditViewModel,
    onNavigateBack: () -> Unit,
    onBookSaved: (Long) -> Unit,
    modifier: Modifier = Modifier
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val allShelves by viewModel.allShelves.collectAsStateWithLifecycle()
    val allCollections by viewModel.allCollections.collectAsStateWithLifecycle()
    val scrollBehavior = TopAppBarDefaults.pinnedScrollBehavior()
    val isEditing = state.id > 0L
    var showSpineDialog by remember { mutableStateOf(false) }
    val coverPicker = rememberCoverImagePicker { savedUrl ->
        viewModel.updateField { it.copy(coverUrl = savedUrl) }
    }

    Scaffold(
        modifier = modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        contentWindowInsets = WindowInsets.safeDrawing,
        topBar = {
            TopAppBar(
                scrollBehavior = scrollBehavior,
                title = {
                    Text(if (isEditing) "Modifier le livre" else "Ajouter un livre")
                },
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
                    IconButton(
                        onClick = {
                            viewModel.saveBook { savedId ->
                                onBookSaved(savedId)
                            }
                        },
                        enabled = !state.isSaving
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Check,
                            contentDescription = "Enregistrer"
                        )
                    }
                }
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                shape = MaterialTheme.shapes.large,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .width(88.dp)
                            .height(132.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(MaterialTheme.colorScheme.surfaceContainerHigh),
                        contentAlignment = Alignment.Center
                    ) {
                        if (state.coverUrl.isNotBlank()) {
                            BookCoverImage(
                                coverUrl = state.coverUrl,
                                contentDescription = state.title.ifBlank { "Couverture du livre" },
                                modifier = Modifier.fillMaxSize(),
                                cornerRadius = 10.dp
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Rounded.AutoStories,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(32.dp)
                            )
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
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "Couverture",
                            style = MaterialTheme.typography.titleSmall
                        )
                        FilledTonalButton(
                            onClick = coverPicker.takePhoto,
                            enabled = !coverPicker.isProcessing,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.PhotoCamera,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Prendre en photo")
                        }
                        OutlinedButton(
                            onClick = coverPicker.pickFromGallery,
                            enabled = !coverPicker.isProcessing,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.PhotoLibrary,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Importer")
                        }
                        if (state.coverUrl.isNotBlank()) {
                            TextButton(
                                onClick = { viewModel.updateField { it.copy(coverUrl = "") } },
                                enabled = !coverPicker.isProcessing,
                                modifier = Modifier.align(Alignment.End)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.DeleteOutline,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.error,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = "Retirer",
                                    color = MaterialTheme.colorScheme.error
                                )
                            }
                        }
                    }
                }
            }

            OutlinedTextField(
                value = state.title,
                onValueChange = { v -> viewModel.updateField { it.copy(title = v, titleError = null) } },
                label = { Text("Titre *") },
                isError = state.titleError != null,
                supportingText = state.titleError?.let { { Text(it) } },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            OutlinedTextField(
                value = state.subtitle,
                onValueChange = { v -> viewModel.updateField { it.copy(subtitle = v) } },
                label = { Text("Sous-titre") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            OutlinedTextField(
                value = state.authorsText,
                onValueChange = { v -> viewModel.updateField { it.copy(authorsText = v) } },
                label = { Text("Auteur(s)") },
                placeholder = { Text("Séparés par des virgules") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            // Unified Collection / Série + Tome
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Collection / Série",
                    style = MaterialTheme.typography.titleSmall
                )
                if (allCollections.isNotEmpty()) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        val isNone = state.collectionId == null
                        FilterChip(
                            selected = isNone,
                            onClick = { viewModel.updateField { it.copy(collectionId = null, seriesName = "") } },
                            leadingIcon = if (isNone) {
                                {
                                    Icon(
                                        imageVector = Icons.Rounded.Check,
                                        contentDescription = null,
                                        modifier = Modifier.size(FilterChipDefaults.IconSize)
                                    )
                                }
                            } else null,
                            label = { Text("Aucune") }
                        )
                        allCollections.forEach { col ->
                            val isSelected = state.collectionId == col.collectionId
                            FilterChip(
                                selected = isSelected,
                                onClick = {
                                    viewModel.updateField {
                                        it.copy(collectionId = col.collectionId, seriesName = col.name)
                                    }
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
                                label = { Text(col.name) }
                            )
                        }
                    }
                }
                OutlinedTextField(
                    value = state.seriesVolumeText,
                    onValueChange = { v ->
                        val digits = v.filter { it.isDigit() }
                        viewModel.updateField { it.copy(seriesVolumeText = digits) }
                    },
                    label = { Text("Numéro de tome (optionnel)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth()
                )
            }

            // Reading status
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "Statut de lecture",
                    style = MaterialTheme.typography.titleSmall
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    ReadingStatus.entries.forEach { status ->
                        val isSelected = state.readingStatus == status
                        FilterChip(
                            selected = isSelected,
                            onClick = { viewModel.updateField { it.copy(readingStatus = status) } },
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

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                OutlinedTextField(
                    value = state.currentPageText,
                    onValueChange = { v ->
                        val digits = v.filter { it.isDigit() }
                        viewModel.updateField { it.copy(currentPageText = digits) }
                    },
                    label = { Text("Page actuelle") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = state.pageCountText,
                    onValueChange = { v ->
                        val digits = v.filter { it.isDigit() }
                        viewModel.updateField { it.copy(pageCountText = digits) }
                    },
                    label = { Text("Total pages") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.weight(1f)
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Note",
                    style = MaterialTheme.typography.titleSmall
                )
                StarRatingBar(
                    rating = state.userRating,
                    starSize = 28.dp,
                    onRatingChanged = { r -> viewModel.updateField { it.copy(userRating = r) } }
                )
            }

            if (allShelves.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "Étagères",
                        style = MaterialTheme.typography.titleSmall
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        allShelves.forEach { shelf ->
                            val isSelected = shelf.shelfId in state.selectedShelfIds
                            FilterChip(
                                selected = isSelected,
                                onClick = { viewModel.toggleShelf(shelf.shelfId) },
                                leadingIcon = if (isSelected) {
                                    {
                                        Icon(
                                            imageVector = Icons.Rounded.Check,
                                            contentDescription = null,
                                            modifier = Modifier.size(FilterChipDefaults.IconSize)
                                        )
                                    }
                                } else null,
                                label = { Text(shelf.name) }
                            )
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                OutlinedTextField(
                    value = state.publisher,
                    onValueChange = { v -> viewModel.updateField { it.copy(publisher = v) } },
                    label = { Text("Éditeur") },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = state.publishedDate,
                    onValueChange = { v -> viewModel.updateField { it.copy(publishedDate = v) } },
                    label = { Text("Date publ.") },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                OutlinedTextField(
                    value = state.isbn13,
                    onValueChange = { v -> viewModel.updateField { it.copy(isbn13 = v) } },
                    label = { Text("ISBN-13") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = state.isbn10,
                    onValueChange = { v -> viewModel.updateField { it.copy(isbn10 = v) } },
                    label = { Text("ISBN-10") },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
            }

            OutlinedTextField(
                value = state.coverUrl,
                onValueChange = { v -> viewModel.updateField { it.copy(coverUrl = v) } },
                label = { Text("URL de la couverture") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            Surface(
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                shape = MaterialTheme.shapes.medium,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(MaterialTheme.shapes.medium)
                    .clickable { showSpineDialog = true }
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    BookSpinePreview(
                        title = state.title,
                        primaryHex = state.spinePrimaryColor,
                        secondaryHex = state.spineSecondaryColor,
                        spineStyle = SpineStyle.fromName(state.spineStyle),
                        spineWidth = 30.dp,
                        spineHeight = 96.dp,
                        volumeNumber = state.seriesVolumeText.toIntOrNull()
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Apparence de la tranche",
                            style = MaterialTheme.typography.titleSmall
                        )
                        Text(
                            text = "Style : ${SpineStyle.fromName(state.spineStyle).label}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    OutlinedButton(onClick = { showSpineDialog = true }) {
                        Text("Modifier")
                    }
                }
            }

            OutlinedTextField(
                value = state.description,
                onValueChange = { v -> viewModel.updateField { it.copy(description = v) } },
                label = { Text("Résumé") },
                minLines = 3,
                maxLines = 6,
                modifier = Modifier.fillMaxWidth()
            )

            OutlinedTextField(
                value = state.userNotes,
                onValueChange = { v -> viewModel.updateField { it.copy(userNotes = v) } },
                label = { Text("Notes personnelles") },
                minLines = 2,
                maxLines = 5,
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(modifier = Modifier.height(6.dp))

            Button(
                onClick = {
                    viewModel.saveBook { savedId ->
                        onBookSaved(savedId)
                    }
                },
                enabled = !state.isSaving,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
            ) {
                Text(if (isEditing) "Enregistrer les modifications" else "Ajouter à ma bibliothèque")
            }

            Spacer(modifier = Modifier.height(20.dp))
        }
    }

    if (showSpineDialog) {
        SpineColorEditorDialog(
            bookTitle = state.title,
            coverUrl = state.coverUrl.ifBlank { null },
            initialPrimaryHex = state.spinePrimaryColor,
            initialSecondaryHex = state.spineSecondaryColor,
            initialStyle = SpineStyle.fromName(state.spineStyle),
            volumeNumber = state.seriesVolumeText.toIntOrNull(),
            onDismiss = { showSpineDialog = false },
            onConfirm = { primaryHex, secondaryHex, style ->
                showSpineDialog = false
                viewModel.updateField {
                    it.copy(
                        spinePrimaryColor = primaryHex,
                        spineSecondaryColor = secondaryHex,
                        spineStyle = style.name
                    )
                }
            }
        )
    }
}
