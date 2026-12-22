package com.example.qlibrary.ui.components

import android.graphics.RectF
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.qlibrary.util.SpineArtworkRenderer
import com.example.qlibrary.util.SpineColorExtractor
import com.example.qlibrary.util.SpineStyle
import kotlinx.coroutines.launch

@Composable
fun BookSpinePreview(
    title: String,
    primaryHex: String?,
    secondaryHex: String?,
    spineStyle: SpineStyle = SpineStyle.CLASSIC_BANDS,
    modifier: Modifier = Modifier,
    spineWidth: Dp = 42.dp,
    spineHeight: Dp = 152.dp,
    volumeNumber: Int? = null
) {
    val resolved = remember(title, primaryHex, secondaryHex) {
        SpineColorExtractor.resolveColors(title, primaryHex, secondaryHex)
    }
    val primaryInt = SpineColorExtractor.parseColorSafe(resolved.primaryHex, 0xFF2C3E50.toInt())
    val secondaryInt = SpineColorExtractor.parseColorSafe(resolved.secondaryHex, 0xFFF0E6D2.toInt())

    Box(
        modifier = modifier
            .width(spineWidth)
            .height(spineHeight)
    ) {
        Canvas(modifier = Modifier.matchParentSize()) {
            val rect = RectF(0f, 0f, size.width, size.height)
            val cornerRadius = (size.width * 0.11f).coerceIn(2.dp.toPx(), 6.dp.toPx())
            SpineArtworkRenderer.drawVerticalSpine(
                canvas = drawContext.canvas.nativeCanvas,
                rect = rect,
                title = title,
                primaryColor = primaryInt,
                secondaryColor = secondaryInt,
                style = spineStyle,
                cornerRadiusPx = cornerRadius,
                volumeNumber = volumeNumber,
                showVolumeBadge = true
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SpineColorEditorDialog(
    bookTitle: String,
    coverUrl: String?,
    initialPrimaryHex: String?,
    initialSecondaryHex: String?,
    initialStyle: SpineStyle = SpineStyle.CLASSIC_BANDS,
    volumeNumber: Int? = null,
    onDismiss: () -> Unit,
    onConfirm: (primaryHex: String, secondaryHex: String, style: SpineStyle) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val resolvedInit = remember(bookTitle, initialPrimaryHex, initialSecondaryHex) {
        SpineColorExtractor.resolveColors(bookTitle, initialPrimaryHex, initialSecondaryHex)
    }

    var primaryHex by remember(resolvedInit) { mutableStateOf(resolvedInit.primaryHex) }
    var secondaryHex by remember(resolvedInit) { mutableStateOf(resolvedInit.secondaryHex) }
    var selectedStyle by remember(initialStyle) { mutableStateOf(initialStyle) }
    var isExtracting by remember { mutableStateOf(false) }
    var extractionHint by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        title = { Text("Apparence de la tranche") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Live preview resting on a subtle tonal shelf plinth + quick actions
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            BookSpinePreview(
                                title = bookTitle,
                                primaryHex = primaryHex,
                                secondaryHex = secondaryHex,
                                spineStyle = selectedStyle,
                                spineWidth = 46.dp,
                                spineHeight = 152.dp,
                                volumeNumber = volumeNumber
                            )
                            Box(
                                modifier = Modifier
                                    .width(62.dp)
                                    .height(6.dp)
                                    .clip(RoundedCornerShape(3.dp))
                                    .background(MaterialTheme.colorScheme.outlineVariant)
                            )
                        }
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = "Style et couleurs affichés dans les widgets d'écran d'accueil.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            FilledTonalButton(
                                onClick = {
                                    isExtracting = true
                                    extractionHint = null
                                    scope.launch {
                                        val extracted = SpineColorExtractor.extractFromCoverUrl(context, coverUrl)
                                        isExtracting = false
                                        if (extracted != null) {
                                            primaryHex = extracted.primaryHex
                                            secondaryHex = extracted.secondaryHex
                                            extractionHint = "Couleurs extraites de la couverture."
                                        } else {
                                            extractionHint = "Couverture indisponible (palette par défaut appliquée)."
                                            val fallback = SpineColorExtractor.defaultColorsForTitle(bookTitle)
                                            primaryHex = fallback.primaryHex
                                            secondaryHex = fallback.secondaryHex
                                        }
                                    }
                                },
                                enabled = !isExtracting && !coverUrl.isNullOrBlank(),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                if (isExtracting) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(16.dp),
                                        strokeWidth = 2.dp
                                    )
                                } else {
                                    Icon(
                                        imageVector = Icons.Rounded.AutoAwesome,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Extraire")
                            }
                            OutlinedButton(
                                onClick = {
                                    val oldPrimary = primaryHex
                                    primaryHex = secondaryHex
                                    secondaryHex = oldPrimary
                                    extractionHint = null
                                },
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.SwapHoriz,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Inverser")
                            }
                            extractionHint?.let {
                                Text(
                                    text = it,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    }
                }

                // Visual style gallery with live miniature previews
                Text(
                    text = "Style de tranche",
                    style = MaterialTheme.typography.labelLarge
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
                            label = "spine_style_bg"
                        )
                        val borderColor by animateColorAsState(
                            targetValue = if (isSelected) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.outlineVariant
                            },
                            label = "spine_style_border"
                        )
                        Surface(
                            shape = MaterialTheme.shapes.medium,
                            color = containerColor,
                            border = BorderStroke(
                                width = if (isSelected) 2.dp else 1.dp,
                                color = borderColor
                            ),
                            modifier = Modifier
                                .width(78.dp)
                                .clip(MaterialTheme.shapes.medium)
                                .clickable(role = Role.RadioButton) { selectedStyle = style }
                        ) {
                            Column(
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 8.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                BookSpinePreview(
                                    title = bookTitle,
                                    primaryHex = primaryHex,
                                    secondaryHex = secondaryHex,
                                    spineStyle = style,
                                    spineWidth = 28.dp,
                                    spineHeight = 82.dp,
                                    volumeNumber = volumeNumber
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

                // Primary color picker
                Text(
                    text = "Couleur principale (fond)",
                    style = MaterialTheme.typography.labelLarge
                )
                ColorSwatchRow(
                    selectedHex = primaryHex,
                    onSelect = { primaryHex = it }
                )
                OutlinedTextField(
                    value = primaryHex,
                    onValueChange = { primaryHex = it.uppercase().take(7) },
                    label = { Text("Code hex principal") },
                    isError = !SpineColorExtractor.isValidHex(primaryHex),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                // Secondary color picker
                Text(
                    text = "Couleur secondaire (titre & ornements)",
                    style = MaterialTheme.typography.labelLarge
                )
                ColorSwatchRow(
                    selectedHex = secondaryHex,
                    onSelect = { secondaryHex = it }
                )
                OutlinedTextField(
                    value = secondaryHex,
                    onValueChange = { secondaryHex = it.uppercase().take(7) },
                    label = { Text("Code hex secondaire") },
                    isError = !SpineColorExtractor.isValidHex(secondaryHex),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val safePrimary = if (SpineColorExtractor.isValidHex(primaryHex)) primaryHex else resolvedInit.primaryHex
                    val safeSecondary = if (SpineColorExtractor.isValidHex(secondaryHex)) secondaryHex else resolvedInit.secondaryHex
                    onConfirm(safePrimary, safeSecondary, selectedStyle)
                },
                enabled = SpineColorExtractor.isValidHex(primaryHex) && SpineColorExtractor.isValidHex(secondaryHex)
            ) {
                Text("Enregistrer")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Annuler")
            }
        }
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ColorSwatchRow(
    selectedHex: String,
    onSelect: (String) -> Unit
) {
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        SpineColorExtractor.editableColorSwatches.forEach { hex ->
            val colorInt = SpineColorExtractor.parseColorSafe(hex, 0xFF2C3E50.toInt())
            val color = Color(colorInt)
            val isSelected = selectedHex.equals(hex, ignoreCase = true)
            val checkTint = if (SpineColorExtractor.relativeLuminance(
                    (colorInt shr 16) and 0xFF,
                    (colorInt shr 8) and 0xFF,
                    colorInt and 0xFF
                ) > 0.5
            ) Color.Black else Color.White
            Box(
                modifier = Modifier
                    .size(30.dp)
                    .clip(CircleShape)
                    .background(color)
                    .border(
                        width = if (isSelected) 2.dp else 1.dp,
                        color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                        shape = CircleShape
                    )
                    .semantics {
                        contentDescription = if (isSelected) {
                            "Couleur $hex, sélectionnée"
                        } else {
                            "Couleur $hex"
                        }
                    }
                    .clickable(role = Role.RadioButton) { onSelect(hex) },
                contentAlignment = Alignment.Center
            ) {
                if (isSelected) {
                    Icon(
                        imageVector = Icons.Rounded.Check,
                        contentDescription = null,
                        tint = checkTint,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        }
    }
}
