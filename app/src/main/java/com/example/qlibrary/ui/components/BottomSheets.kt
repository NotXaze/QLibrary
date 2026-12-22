package com.example.qlibrary.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Bookmarks
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CollectionsBookmark
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.QrCodeScanner
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.qlibrary.data.local.entity.BookCollection
import com.example.qlibrary.data.local.entity.ReadingStatus
import com.example.qlibrary.data.local.entity.Shelf
import kotlin.math.roundToInt

@Composable
private fun SheetLeadingIconBadge(
    icon: ImageVector,
    containerColor: Color = MaterialTheme.colorScheme.primaryContainer,
    contentColor: Color = MaterialTheme.colorScheme.onPrimaryContainer
) {
    Surface(
        color = containerColor,
        contentColor = contentColor,
        shape = MaterialTheme.shapes.medium,
        modifier = Modifier.size(40.dp)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddBookOptionsSheet(
    onDismiss: () -> Unit,
    onScanIsbn: () -> Unit,
    onSearchOnline: () -> Unit,
    onAddManually: () -> Unit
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
                .padding(horizontal = 12.dp)
                .padding(bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = "Ajouter un livre",
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
            )
            ListItem(
                headlineContent = {
                    Text(
                        text = "Scanner un code-barres ISBN",
                        style = MaterialTheme.typography.titleSmall
                    )
                },
                supportingContent = { Text("Ajout rapide par caméra avec récupération automatique") },
                leadingContent = {
                    SheetLeadingIconBadge(
                        icon = Icons.Rounded.QrCodeScanner,
                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                        contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                },
                colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                modifier = Modifier
                    .clip(MaterialTheme.shapes.medium)
                    .clickable {
                        onDismiss()
                        onScanIsbn()
                    }
            )
            ListItem(
                headlineContent = {
                    Text(
                        text = "Rechercher en ligne",
                        style = MaterialTheme.typography.titleSmall
                    )
                },
                supportingContent = { Text("Google Books & Open Library (titre, auteur, série)") },
                leadingContent = {
                    SheetLeadingIconBadge(
                        icon = Icons.Rounded.Search,
                        containerColor = MaterialTheme.colorScheme.secondaryContainer,
                        contentColor = MaterialTheme.colorScheme.onSecondaryContainer
                    )
                },
                colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                modifier = Modifier
                    .clip(MaterialTheme.shapes.medium)
                    .clickable {
                        onDismiss()
                        onSearchOnline()
                    }
            )
            ListItem(
                headlineContent = {
                    Text(
                        text = "Saisie manuelle",
                        style = MaterialTheme.typography.titleSmall
                    )
                },
                supportingContent = { Text("Créer une fiche livre complète à la main") },
                leadingContent = {
                    SheetLeadingIconBadge(
                        icon = Icons.Rounded.Edit,
                        containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                        contentColor = MaterialTheme.colorScheme.onTertiaryContainer
                    )
                },
                colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                modifier = Modifier
                    .clip(MaterialTheme.shapes.medium)
                    .clickable {
                        onDismiss()
                        onAddManually()
                    }
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ShelfAssignmentBottomSheet(
    allShelves: List<Shelf>,
    assignedShelfIds: Set<Long>,
    onDismiss: () -> Unit,
    onConfirmSelection: (List<Long>) -> Unit,
    onCreateShelf: (String, String?) -> Unit,
    title: String = "Étagères",
    confirmLabel: String = "Enregistrer"
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val selectedIds = remember(assignedShelfIds) {
        mutableStateListOf<Long>().apply { addAll(assignedShelfIds) }
    }
    var showCreateDialog by remember { mutableStateOf(false) }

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
                .padding(bottom = 20.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold)
                )
                TextButton(onClick = { showCreateDialog = true }) {
                    Icon(
                        imageVector = Icons.Rounded.Add,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Nouvelle")
                }
            }

            if (allShelves.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "Aucune étagère créée pour l'instant.",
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
                    items(allShelves, key = { it.shelfId }) { shelf ->
                        val isSelected = shelf.shelfId in selectedIds
                        val shelfColor = adaptiveAccentColor(
                            parseShelfColor(shelf.colorHex, MaterialTheme.colorScheme.primary)
                        )
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(MaterialTheme.shapes.small)
                                .clickable {
                                    if (isSelected) selectedIds.remove(shelf.shelfId)
                                    else selectedIds.add(shelf.shelfId)
                                }
                                .padding(horizontal = 4.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Checkbox(
                                checked = isSelected,
                                onCheckedChange = { checked ->
                                    if (checked) {
                                        if (shelf.shelfId !in selectedIds) selectedIds.add(shelf.shelfId)
                                    } else {
                                        selectedIds.remove(shelf.shelfId)
                                    }
                                }
                            )
                            Box(
                                modifier = Modifier
                                    .size(14.dp)
                                    .clip(CircleShape)
                                    .background(shelfColor)
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Text(
                                text = shelf.name,
                                style = MaterialTheme.typography.bodyLarge,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Spacer(modifier = Modifier.height(12.dp))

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
                    onClick = {
                        onConfirmSelection(selectedIds.toList())
                        onDismiss()
                    },
                    modifier = Modifier.weight(1f)
                ) {
                    Text(confirmLabel)
                }
            }
        }
    }

    if (showCreateDialog) {
        ShelfEditorDialog(
            initialName = "",
            initialColorHex = ShelfColorPalette.first(),
            title = "Nouvelle étagère",
            confirmLabel = "Créer",
            onDismiss = { showCreateDialog = false },
            onConfirm = { name, colorHex ->
                showCreateDialog = false
                onCreateShelf(name, colorHex)
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReadingProgressBottomSheet(
    currentPage: Int,
    pageCount: Int,
    onDismiss: () -> Unit,
    onSave: (newCurrentPage: Int, newPageCount: Int) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var totalText by remember(pageCount) { mutableStateOf(if (pageCount > 0) pageCount.toString() else "") }
    var currentText by remember(currentPage) { mutableStateOf(currentPage.toString()) }
    val parsedTotal = totalText.toIntOrNull()?.coerceAtLeast(0) ?: 0
    val parsedCurrent = currentText.toIntOrNull()?.coerceAtLeast(0) ?: 0
    var sliderValue by remember(currentPage, pageCount) {
        mutableFloatStateOf(if (pageCount > 0) currentPage.toFloat().coerceIn(0f, pageCount.toFloat()) else 0f)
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
                .padding(horizontal = 24.dp)
                .padding(bottom = 24.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Progression de lecture",
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold)
                )
                if (parsedTotal > 0) {
                    val pct = ((parsedCurrent.toFloat() / parsedTotal) * 100).toInt().coerceIn(0, 100)
                    Surface(
                        color = MaterialTheme.colorScheme.primaryContainer,
                        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                        shape = RoundedCornerShape(999.dp)
                    ) {
                        Text(
                            text = "$pct %",
                            style = MaterialTheme.typography.labelLarge,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                }
            }
            Spacer(modifier = Modifier.height(16.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                OutlinedTextField(
                    value = currentText,
                    onValueChange = { input ->
                        val digits = input.filter { it.isDigit() }
                        currentText = digits
                        val num = digits.toIntOrNull() ?: 0
                        if (parsedTotal > 0) {
                            sliderValue = num.toFloat().coerceIn(0f, parsedTotal.toFloat())
                        }
                    },
                    label = { Text("Page actuelle") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = totalText,
                    onValueChange = { input ->
                        val digits = input.filter { it.isDigit() }
                        totalText = digits
                        val tot = digits.toIntOrNull() ?: 0
                        if (tot > 0 && sliderValue > tot) {
                            sliderValue = tot.toFloat()
                        }
                    },
                    label = { Text("Total de pages") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.weight(1f)
                )
            }

            if (parsedTotal > 0) {
                Spacer(modifier = Modifier.height(14.dp))
                Slider(
                    value = sliderValue.coerceIn(0f, parsedTotal.toFloat()),
                    onValueChange = { v ->
                        sliderValue = v
                        currentText = v.roundToInt().toString()
                    },
                    valueRange = 0f..parsedTotal.toFloat()
                )
                Spacer(modifier = Modifier.height(4.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilledTonalButton(
                        onClick = {
                            val next = (parsedCurrent + 10).coerceAtMost(parsedTotal)
                            currentText = next.toString()
                            sliderValue = next.toFloat()
                        },
                        modifier = Modifier.weight(1f)
                    ) { Text("+10") }
                    FilledTonalButton(
                        onClick = {
                            val next = (parsedCurrent + 25).coerceAtMost(parsedTotal)
                            currentText = next.toString()
                            sliderValue = next.toFloat()
                        },
                        modifier = Modifier.weight(1f)
                    ) { Text("+25") }
                    FilledTonalButton(
                        onClick = {
                            currentText = parsedTotal.toString()
                            sliderValue = parsedTotal.toFloat()
                        },
                        modifier = Modifier.weight(1f)
                    ) { Text("Fin") }
                }
            }

            Spacer(modifier = Modifier.height(20.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                OutlinedButton(
                    onClick = onDismiss,
                    modifier = Modifier.weight(1f)
                ) { Text("Annuler") }
                Button(
                    onClick = {
                        onSave(parsedCurrent, parsedTotal)
                        onDismiss()
                    },
                    modifier = Modifier.weight(1f)
                ) { Text("Valider") }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ShelfEditorDialog(
    initialName: String,
    initialColorHex: String?,
    title: String,
    confirmLabel: String,
    onDismiss: () -> Unit,
    onConfirm: (name: String, colorHex: String) -> Unit,
    fieldLabel: String = "Nom de l'étagère",
    placeholder: String = "ex. Science-Fiction, Favoris…",
    icon: ImageVector = Icons.Rounded.Bookmarks
) {
    var name by remember(initialName) { mutableStateOf(initialName) }
    var selectedColor by remember(initialColorHex) {
        mutableStateOf(initialColorHex ?: ShelfColorPalette.first())
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        icon = {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary
            )
        },
        title = { Text(title) },
        text = {
            Column {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text(fieldLabel) },
                    placeholder = { Text(placeholder) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(16.dp))
                Text(
                    text = "Couleur",
                    style = MaterialTheme.typography.labelLarge
                )
                Spacer(modifier = Modifier.height(10.dp))
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    ShelfColorPalette.forEachIndexed { index, hex ->
                        val color = parseShelfColor(hex, MaterialTheme.colorScheme.primary)
                        val isSelected = selectedColor.equals(hex, ignoreCase = true)
                        val checkTint = if (color.luminance() > 0.5f) Color.Black else Color.White
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(CircleShape)
                                .background(color)
                                .then(
                                    if (isSelected) {
                                        Modifier.border(
                                            width = 2.dp,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            shape = CircleShape
                                        )
                                    } else {
                                        Modifier.border(
                                            width = 1.dp,
                                            color = MaterialTheme.colorScheme.outlineVariant,
                                            shape = CircleShape
                                        )
                                    }
                                )
                                .semantics {
                                    contentDescription = if (isSelected) {
                                        "Couleur ${index + 1}, sélectionnée"
                                    } else {
                                        "Couleur ${index + 1}"
                                    }
                                }
                                .clickable(role = Role.RadioButton) { selectedColor = hex },
                            contentAlignment = Alignment.Center
                        ) {
                            if (isSelected) {
                                Icon(
                                    imageVector = Icons.Rounded.Check,
                                    contentDescription = null,
                                    tint = checkTint,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(name.trim(), selectedColor) },
                enabled = name.isNotBlank()
            ) {
                Text(confirmLabel)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Annuler")
            }
        }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BulkStatusBottomSheet(
    selectedCount: Int,
    onDismiss: () -> Unit,
    onSelectStatus: (ReadingStatus) -> Unit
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
                .padding(bottom = 24.dp)
        ) {
            Text(
                text = "Changer le statut",
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold)
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "Appliquer à $selectedCount livre${if (selectedCount > 1) "s" else ""}",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(12.dp))
            ReadingStatus.entries.forEach { status ->
                ListItem(
                    headlineContent = {
                        StatusBadge(status = status)
                    },
                    colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                    modifier = Modifier
                        .clip(MaterialTheme.shapes.small)
                        .clickable {
                            onSelectStatus(status)
                            onDismiss()
                        }
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BulkCollectionBottomSheet(
    allCollections: List<BookCollection>,
    selectedCount: Int,
    onDismiss: () -> Unit,
    onSelectCollection: (BookCollection?) -> Unit,
    onCreateAndAssignCollection: (String, String?) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var showCreateDialog by remember { mutableStateOf(false) }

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
                .padding(bottom = 20.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Collection",
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold)
                    )
                    Text(
                        text = "Assigner $selectedCount livre${if (selectedCount > 1) "s" else ""}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                TextButton(onClick = { showCreateDialog = true }) {
                    Icon(
                        imageVector = Icons.Rounded.Add,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Nouvelle")
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            ListItem(
                headlineContent = { Text("Aucune collection (retirer)") },
                leadingContent = {
                    Box(
                        modifier = Modifier
                            .size(14.dp)
                            .clip(CircleShape)
                            .border(1.5.dp, MaterialTheme.colorScheme.outline, CircleShape)
                    )
                },
                colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                modifier = Modifier
                    .clip(MaterialTheme.shapes.small)
                    .clickable {
                        onSelectCollection(null)
                        onDismiss()
                    }
            )

            if (allCollections.isNotEmpty()) {
                HorizontalDivider(
                    color = MaterialTheme.colorScheme.outlineVariant,
                    modifier = Modifier.padding(vertical = 4.dp)
                )
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 320.dp)
                ) {
                    items(allCollections, key = { it.collectionId }) { collection ->
                        val color = adaptiveAccentColor(
                            parseShelfColor(collection.colorHex, MaterialTheme.colorScheme.primary)
                        )
                        ListItem(
                            headlineContent = { Text(collection.name) },
                            leadingContent = {
                                Box(
                                    modifier = Modifier
                                        .size(14.dp)
                                        .clip(CircleShape)
                                        .background(color)
                                )
                            },
                            colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                            modifier = Modifier
                                .clip(MaterialTheme.shapes.small)
                                .clickable {
                                    onSelectCollection(collection)
                                    onDismiss()
                                }
                        )
                    }
                }
            }
        }
    }

    if (showCreateDialog) {
        ShelfEditorDialog(
            initialName = "",
            initialColorHex = ShelfColorPalette.first(),
            title = "Nouvelle collection",
            confirmLabel = "Créer et assigner",
            fieldLabel = "Nom de la collection",
            placeholder = "ex. Folio, Pléiade, Dune…",
            icon = Icons.Rounded.CollectionsBookmark,
            onDismiss = { showCreateDialog = false },
            onConfirm = { name, colorHex ->
                showCreateDialog = false
                onCreateAndAssignCollection(name, colorHex)
                onDismiss()
            }
        )
    }
}
