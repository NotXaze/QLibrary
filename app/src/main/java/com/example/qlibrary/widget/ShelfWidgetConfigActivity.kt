package com.example.qlibrary.widget

import android.appwidget.AppWidgetManager
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import com.example.qlibrary.QLibraryApplication
import com.example.qlibrary.data.local.entity.Book
import com.example.qlibrary.data.local.entity.ReadingStatus
import com.example.qlibrary.data.preferences.ThemeMode
import com.example.qlibrary.data.preferences.UserPreferences
import com.example.qlibrary.ui.components.BookSpinePreview
import com.example.qlibrary.ui.components.parseShelfColor
import com.example.qlibrary.ui.theme.QLibraryTheme
import com.example.qlibrary.util.SpineColorExtractor
import com.example.qlibrary.util.SpineStyle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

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
                val shelvesWithBooks by repository
                    .getAllShelvesWithBooks()
                    .collectAsStateWithLifecycle(initialValue = emptyList())
                val allBooks by repository
                    .getAllBooks()
                    .collectAsStateWithLifecycle(initialValue = emptyList())
                val toReadBooks = remember(allBooks) {
                    allBooks
                        .filter { it.readingStatus == ReadingStatus.TO_READ }
                        .sortedByDescending { it.addedAt }
                }

                var selectedShelfId by remember { mutableStateOf(initialConfig.shelfId) }
                var selectedWood by remember { mutableStateOf(initialConfig.woodFinish) }
                var selectedBackdrop by remember { mutableStateOf(initialConfig.backdrop) }
                var showHeader by remember { mutableStateOf(initialConfig.showHeader) }
                var isSaving by remember { mutableStateOf(false) }

                // Default to the first available shelf or "Pile à lire" on initial setup
                LaunchedEffect(shelvesWithBooks) {
                    if (selectedShelfId == ShelfWidgetPreferences.NO_SHELF) {
                        selectedShelfId = shelvesWithBooks.firstOrNull()?.shelf?.shelfId
                            ?: ShelfWidgetPreferences.TO_READ_SHELF_ID
                    }
                }

                val previewShelfName: String
                val previewShelfColorHex: String?
                val previewBooks: List<Book>
                if (selectedShelfId == ShelfWidgetPreferences.TO_READ_SHELF_ID) {
                    previewShelfName = ShelfWidgetPreferences.TO_READ_SHELF_NAME
                    previewShelfColorHex = ShelfWidgetPreferences.TO_READ_SHELF_COLOR_HEX
                    previewBooks = toReadBooks
                } else {
                    val match = shelvesWithBooks.firstOrNull { it.shelf.shelfId == selectedShelfId }
                    previewShelfName = match?.shelf?.name ?: ShelfWidgetPreferences.TO_READ_SHELF_NAME
                    previewShelfColorHex = match?.shelf?.colorHex
                    previewBooks = match?.books.orEmpty()
                }

                Scaffold(
                    containerColor = MaterialTheme.colorScheme.surface,
                    topBar = {
                        CenterAlignedTopAppBar(
                            title = {
                                Text(
                                    text = "Widget Étagère",
                                    fontWeight = FontWeight.Bold
                                )
                            },
                            navigationIcon = {
                                IconButton(onClick = { finish() }) {
                                    Icon(
                                        imageVector = Icons.Rounded.Close,
                                        contentDescription = "Annuler"
                                    )
                                }
                            },
                            colors = TopAppBarDefaults.centerAlignedTopAppBarColors(
                                containerColor = MaterialTheme.colorScheme.surface
                            )
                        )
                    },
                    bottomBar = {
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceContainer,
                            tonalElevation = 2.dp
                        ) {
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
                                        saveAndFinish(
                                            ShelfWidgetConfig(
                                                shelfId = finalShelfId,
                                                woodFinish = selectedWood,
                                                backdrop = selectedBackdrop,
                                                showHeader = showHeader
                                            )
                                        )
                                    },
                                    enabled = !isSaving,
                                    shape = RoundedCornerShape(28.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(52.dp)
                                ) {
                                    if (isSaving) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(20.dp),
                                            strokeWidth = 2.dp,
                                            color = MaterialTheme.colorScheme.onPrimary
                                        )
                                        Spacer(modifier = Modifier.width(10.dp))
                                    }
                                    Text(
                                        text = "Enregistrer le widget",
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold)
                                    )
                                }
                            }
                        }
                    }
                ) { innerPadding ->
                    LazyColumn(
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp),
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(innerPadding)
                    ) {
                        // Live widget preview
                        item(key = "live_preview") {
                            LiveShelfWidgetPreview(
                                shelfName = previewShelfName,
                                shelfColorHex = previewShelfColorHex,
                                books = previewBooks,
                                woodFinish = selectedWood,
                                backdrop = selectedBackdrop,
                                showHeader = showHeader,
                                isDarkMode = darkTheme
                            )
                        }

                        // Appearance options card (Material 3 Expressive tonal surface)
                        item(key = "appearance_options") {
                            Surface(
                                shape = RoundedCornerShape(24.dp),
                                color = MaterialTheme.colorScheme.surfaceContainerLow,
                                border = BorderStroke(
                                    1.dp,
                                    MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
                                ),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(18.dp),
                                    verticalArrangement = Arrangement.spacedBy(14.dp)
                                ) {
                                    Text(
                                        text = "Apparence & Material You",
                                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold)
                                    )

                                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Text(
                                            text = "Finition de l'étagère",
                                            style = MaterialTheme.typography.labelLarge,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        FlowRow(
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                            verticalArrangement = Arrangement.spacedBy(8.dp)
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
                                                    shape = RoundedCornerShape(14.dp),
                                                    colors = FilterChipDefaults.filterChipColors(
                                                        selectedContainerColor = MaterialTheme.colorScheme.secondaryContainer,
                                                        selectedLabelColor = MaterialTheme.colorScheme.onSecondaryContainer
                                                    ),
                                                    leadingIcon = {
                                                        if (isDynamic) {
                                                            Icon(
                                                                imageVector = Icons.Rounded.AutoAwesome,
                                                                contentDescription = null,
                                                                tint = MaterialTheme.colorScheme.primary,
                                                                modifier = Modifier.size(16.dp)
                                                            )
                                                        } else {
                                                            Box(
                                                                modifier = Modifier
                                                                    .size(14.dp)
                                                                    .clip(CircleShape)
                                                                    .background(swatchColor)
                                                                    .border(
                                                                        1.dp,
                                                                        MaterialTheme.colorScheme.outlineVariant,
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
                                            text = "Fond du widget",
                                            style = MaterialTheme.typography.labelLarge,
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

                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = "Afficher l'en-tête",
                                                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium)
                                            )
                                            Text(
                                                text = "Nom de l'étagère, compteur dynamique et réglage rapide",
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

                        // Shelf picker header
                        item(key = "shelves_header") {
                            Text(
                                text = "Étagère à afficher",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                                modifier = Modifier.padding(top = 4.dp)
                            )
                        }

                        // "Pile à lire" virtual shelf
                        item(key = "to_read_pile") {
                            ShelfOptionCard(
                                name = ShelfWidgetPreferences.TO_READ_SHELF_NAME,
                                colorHex = ShelfWidgetPreferences.TO_READ_SHELF_COLOR_HEX,
                                books = toReadBooks,
                                isSelected = selectedShelfId == ShelfWidgetPreferences.TO_READ_SHELF_ID,
                                onClick = { selectedShelfId = ShelfWidgetPreferences.TO_READ_SHELF_ID }
                            )
                        }

                        // User shelves
                        items(shelvesWithBooks, key = { it.shelf.shelfId }) { item ->
                            ShelfOptionCard(
                                name = item.shelf.name,
                                colorHex = item.shelf.colorHex,
                                books = item.books,
                                isSelected = selectedShelfId == item.shelf.shelfId,
                                onClick = { selectedShelfId = item.shelf.shelfId }
                            )
                        }

                        item(key = "bottom_spacer") {
                            Spacer(modifier = Modifier.height(8.dp))
                        }
                    }
                }
            }
        }
    }

    private fun saveAndFinish(config: ShelfWidgetConfig) {
        ShelfWidgetPreferences.saveConfig(this, appWidgetId, config)
        val manager = AppWidgetManager.getInstance(this)
        lifecycleScope.launch {
            withContext(Dispatchers.IO) {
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

@Composable
private fun LiveShelfWidgetPreview(
    shelfName: String,
    shelfColorHex: String?,
    books: List<Book>,
    woodFinish: ShelfWoodFinish,
    backdrop: ShelfWidgetBackdrop,
    showHeader: Boolean,
    isDarkMode: Boolean
) {
    val isTransparent = backdrop == ShelfWidgetBackdrop.TRANSPARENT
    var simulateLightWallpaper by remember { mutableStateOf(!isDarkMode) }
    val colorScheme = MaterialTheme.colorScheme

    val dynamicShelfColors = remember(colorScheme, isDarkMode) {
        if (isDarkMode) {
            DynamicShelfColors(
                topBevel = lerp(colorScheme.secondaryContainer, colorScheme.secondary, 0.24f).toArgb(),
                frontTop = colorScheme.secondaryContainer.toArgb(),
                frontBottom = lerp(colorScheme.secondaryContainer, colorScheme.surface, 0.45f).toArgb(),
                frameOuter = colorScheme.primaryContainer.toArgb(),
                frameInner = lerp(colorScheme.primaryContainer, colorScheme.surface, 0.48f).toArgb(),
                alcoveTop = colorScheme.surfaceContainerLow.toArgb(),
                alcoveBottom = colorScheme.surfaceContainerLowest.toArgb()
            )
        } else {
            DynamicShelfColors(
                topBevel = lerp(colorScheme.secondaryContainer, colorScheme.secondary, 0.25f).toArgb(),
                frontTop = lerp(colorScheme.secondaryContainer, colorScheme.secondary, 0.45f).toArgb(),
                frontBottom = lerp(colorScheme.secondary, colorScheme.primary, 0.32f).toArgb(),
                frameOuter = lerp(colorScheme.primaryContainer, colorScheme.primary, 0.42f).toArgb(),
                frameInner = lerp(colorScheme.primary, colorScheme.onPrimaryContainer, 0.2f).toArgb(),
                alcoveTop = colorScheme.surfaceContainerLowest.toArgb(),
                alcoveBottom = colorScheme.surfaceContainer.toArgb()
            )
        }
    }

    val backdropBitmap = remember(woodFinish, isDarkMode, isTransparent, dynamicShelfColors) {
        if (isTransparent) {
            null
        } else {
            ShelfWidgetRenderer.renderBookcaseBackdrop(
                widthPx = 560,
                heightPx = 240,
                woodFinish = woodFinish,
                isDarkMode = isDarkMode,
                dynamicColors = if (woodFinish == ShelfWoodFinish.MATERIAL_YOU) dynamicShelfColors else null
            ).asImageBitmap()
        }
    }
    val plankBitmap = remember(woodFinish, isDarkMode, dynamicShelfColors) {
        ShelfWidgetRenderer.renderShelfPlank(
            widthPx = 540,
            heightPx = 28,
            woodFinish = woodFinish,
            isDarkMode = isDarkMode,
            rowIndex = 0,
            dynamicColors = if (woodFinish == ShelfWoodFinish.MATERIAL_YOU) dynamicShelfColors else null
        ).asImageBitmap()
    }

    val dotColor = parseShelfColor(shelfColorHex, colorScheme.primary)
    val titleColor = colorScheme.onSurface
    val emptyTextColor = colorScheme.onSurfaceVariant
    val countBg = colorScheme.secondaryContainer
    val countColor = colorScheme.onSecondaryContainer
    val floatingPillBg = colorScheme.surfaceContainerLow.copy(alpha = 0.94f)
    val floatingPillBorder = colorScheme.outlineVariant

    val previewDisplayedBooks = remember(books) { books.take(10) }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "Aperçu en direct",
                style = MaterialTheme.typography.labelLarge,
                color = colorScheme.onSurfaceVariant
            )
            if (isTransparent) {
                FilterChip(
                    selected = simulateLightWallpaper,
                    onClick = { simulateLightWallpaper = !simulateLightWallpaper },
                    leadingIcon = {
                        Icon(
                            imageVector = if (simulateLightWallpaper) Icons.Rounded.LightMode else Icons.Rounded.DarkMode,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                    },
                    label = {
                        Text(
                            text = if (simulateLightWallpaper) "Fond clair" else "Fond sombre",
                            style = MaterialTheme.typography.labelSmall
                        )
                    }
                )
            }
        }

        val wallpaperBrush = if (isTransparent) {
            if (simulateLightWallpaper) {
                Brush.linearGradient(listOf(Color(0xFFE9EEF5), Color(0xFFF6ECE2), Color(0xFFE3EAE4)))
            } else {
                Brush.linearGradient(listOf(Color(0xFF1F2B3D), Color(0xFF334257), Color(0xFF232638)))
            }
        } else {
            Brush.linearGradient(
                listOf(
                    colorScheme.surfaceContainerHighest,
                    colorScheme.surfaceContainerHigh
                )
            )
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(184.dp)
                .clip(RoundedCornerShape(26.dp))
                .background(wallpaperBrush)
                .padding(8.dp)
        ) {
            Box(modifier = Modifier.fillMaxSize()) {
                backdropBitmap?.let { bmp ->
                    Image(
                        bitmap = bmp,
                        contentDescription = null,
                        contentScale = ContentScale.FillBounds,
                        modifier = Modifier.fillMaxSize()
                    )
                }

                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 12.dp, vertical = 10.dp)
                ) {
                    if (showHeader) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(bottom = 6.dp)
                                .then(
                                    if (isTransparent) {
                                        Modifier
                                            .clip(RoundedCornerShape(16.dp))
                                            .background(floatingPillBg)
                                            .border(1.dp, floatingPillBorder, RoundedCornerShape(16.dp))
                                            .padding(horizontal = 8.dp, vertical = 4.dp)
                                    } else {
                                        Modifier.padding(horizontal = 2.dp, vertical = 2.dp)
                                    }
                                ),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(10.dp)
                                    .clip(CircleShape)
                                    .background(dotColor)
                            )
                            Spacer(modifier = Modifier.width(7.dp))
                            Text(
                                text = shelfName,
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                color = titleColor,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(countBg)
                                    .padding(horizontal = 8.dp, vertical = 2.dp)
                            ) {
                                Text(
                                    text = "${books.size} livre${if (books.size > 1) "s" else ""}",
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                    color = countColor
                                )
                            }
                        }
                    }

                    // Books resting directly above the shelf plank
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                            .padding(horizontal = 4.dp),
                        contentAlignment = Alignment.BottomStart
                    ) {
                        if (previewDisplayedBooks.isEmpty()) {
                            Text(
                                text = "Ajoutez des livres à cette étagère",
                                style = MaterialTheme.typography.bodySmall,
                                color = emptyTextColor,
                                modifier = Modifier
                                    .align(Alignment.Center)
                                    .then(
                                        if (isTransparent) {
                                            Modifier
                                                .clip(RoundedCornerShape(14.dp))
                                                .background(floatingPillBg)
                                                .border(1.dp, floatingPillBorder, RoundedCornerShape(14.dp))
                                                .padding(horizontal = 12.dp, vertical = 6.dp)
                                        } else {
                                            Modifier
                                        }
                                    )
                            )
                        } else {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(2.dp),
                                verticalAlignment = Alignment.Bottom
                            ) {
                                previewDisplayedBooks.forEachIndexed { idx, book ->
                                    val wUnits = ShelfWidgetLayout.spineWeightUnits(book.pageCount)
                                    val spineW = (14 + wUnits * 4).coerceIn(18, 36).dp
                                    val heightSeed = when {
                                        book.collectionId != null -> ((book.collectionId.hashCode() * 37) and 0x7FFFFFFF) % 14
                                        !book.seriesName.isNullOrBlank() -> ((book.seriesName.trim().lowercase().hashCode() * 29) and 0x7FFFFFFF) % 14
                                        else -> ((book.title.hashCode() + idx * 31) and 0x7FFFFFFF) % 14
                                    }
                                    val spineH = (if (showHeader) 80 else 104) + heightSeed
                                    BookSpinePreview(
                                        title = book.title,
                                        primaryHex = book.spinePrimaryColor,
                                        secondaryHex = book.spineSecondaryColor,
                                        spineStyle = SpineStyle.fromName(book.spineStyle),
                                        spineWidth = spineW,
                                        spineHeight = spineH.dp,
                                        volumeNumber = book.seriesVolume
                                    )
                                }
                            }
                        }
                    }

                    Image(
                        bitmap = plankBitmap,
                        contentDescription = null,
                        contentScale = ContentScale.FillBounds,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(14.dp)
                    )
                }
            }
        }
        Text(
            text = "Astuce : la finition « Dynamique » s'adapte automatiquement aux couleurs Material You de votre fond d'écran. Redimensionnez en hauteur pour afficher 2 ou 3 étages.",
            style = MaterialTheme.typography.bodySmall,
            color = colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun ShelfOptionCard(
    name: String,
    colorHex: String?,
    books: List<Book>,
    isSelected: Boolean,
    onClick: () -> Unit
) {
    val color = parseShelfColor(colorHex, MaterialTheme.colorScheme.primary)
    val containerColor by animateColorAsState(
        targetValue = if (isSelected) {
            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
        } else {
            MaterialTheme.colorScheme.surfaceContainerLow
        },
        label = "shelfCardContainer"
    )
    val borderColor by animateColorAsState(
        targetValue = if (isSelected) {
            MaterialTheme.colorScheme.primary
        } else {
            MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)
        },
        label = "shelfCardBorder"
    )

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(20.dp),
        border = BorderStroke(if (isSelected) 2.dp else 1.dp, borderColor),
        colors = CardDefaults.cardColors(containerColor = containerColor)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(14.dp)
                        .clip(CircleShape)
                        .background(color)
                )
                Spacer(modifier = Modifier.width(10.dp))
                Text(
                    text = name,
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontWeight = FontWeight.SemiBold
                    ),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.secondaryContainer
                ) {
                    Text(
                        text = "${books.size} livre${if (books.size > 1) "s" else ""}",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
                if (isSelected) {
                    Spacer(modifier = Modifier.width(8.dp))
                    Icon(
                        imageVector = Icons.Rounded.CheckCircle,
                        contentDescription = "Sélectionnée",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }
            if (books.isNotEmpty()) {
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalAlignment = Alignment.Bottom
                ) {
                    items(books.take(12), key = { it.id }) { book ->
                        BookSpinePreview(
                            title = book.title,
                            primaryHex = book.spinePrimaryColor,
                            secondaryHex = book.spineSecondaryColor,
                            spineStyle = SpineStyle.fromName(book.spineStyle),
                            spineWidth = 22.dp,
                            spineHeight = 68.dp,
                            volumeNumber = book.seriesVolume
                        )
                    }
                }
            }
        }
    }
}
