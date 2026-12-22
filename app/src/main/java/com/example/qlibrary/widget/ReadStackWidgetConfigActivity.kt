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
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bookmarks
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.CalendarToday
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
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import com.example.qlibrary.QLibraryApplication
import com.example.qlibrary.data.local.entity.Book
import com.example.qlibrary.data.preferences.ThemeMode
import com.example.qlibrary.data.preferences.UserPreferences
import com.example.qlibrary.ui.theme.QLibraryTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Calendar
import java.util.Locale

class ReadStackWidgetConfigActivity : ComponentActivity() {

    private var appWidgetId = AppWidgetManager.INVALID_APPWIDGET_ID

    @OptIn(ExperimentalMaterial3Api::class)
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

        val appContainer = (application as QLibraryApplication).appContainer
        val repository = appContainer.bookRepository
        val initialConfig = ReadStackWidgetPreferences.getConfig(this, appWidgetId)

        setContent {
            val prefs by appContainer.userPreferencesRepository.userPreferences
                .collectAsStateWithLifecycle(initialValue = UserPreferences())
            val darkTheme = when (prefs.themeMode) {
                ThemeMode.SYSTEM -> isSystemInDarkTheme()
                ThemeMode.LIGHT -> false
                ThemeMode.DARK -> true
            }

            QLibraryTheme(darkTheme = darkTheme, dynamicColor = prefs.dynamicColor) {
                val allBooks by repository
                    .getAllBooks()
                    .collectAsStateWithLifecycle(initialValue = emptyList())

                val now = remember { Calendar.getInstance() }
                val currentYear = remember(now) { now.get(Calendar.YEAR) }
                val currentMonth = remember(now) { now.get(Calendar.MONTH) }
                val shortMonthLabel = remember(now) {
                    now.getDisplayName(Calendar.MONTH, Calendar.SHORT, Locale.FRANCE)
                        ?.replaceFirstChar { it.uppercase() }
                        ?: "Mois"
                }

                val yearBooks = remember(allBooks, currentYear, currentMonth) {
                    ReadStackWidgetLayout.filterBooksForPeriod(allBooks, ReadStackPeriod.YEAR, currentYear, currentMonth)
                }
                val monthBooks = remember(allBooks, currentYear, currentMonth) {
                    ReadStackWidgetLayout.filterBooksForPeriod(allBooks, ReadStackPeriod.MONTH, currentYear, currentMonth)
                }
                val toReadBooks = remember(allBooks, currentYear, currentMonth) {
                    ReadStackWidgetLayout.filterBooksForPeriod(allBooks, ReadStackPeriod.TO_READ, currentYear, currentMonth)
                }

                var selectedPeriod by remember { mutableStateOf(initialConfig.period) }
                var selectedBackdrop by remember { mutableStateOf(initialConfig.backdrop) }
                var isSaving by remember { mutableStateOf(false) }

                val activeBooks = when (selectedPeriod) {
                    ReadStackPeriod.YEAR -> yearBooks
                    ReadStackPeriod.MONTH -> monthBooks
                    ReadStackPeriod.TO_READ -> toReadBooks
                }
                val activePeriodLabel = when (selectedPeriod) {
                    ReadStackPeriod.YEAR -> currentYear.toString()
                    ReadStackPeriod.MONTH -> shortMonthLabel
                    ReadStackPeriod.TO_READ -> "À lire"
                }

                Scaffold(
                    containerColor = MaterialTheme.colorScheme.surface,
                    topBar = {
                        CenterAlignedTopAppBar(
                            title = {
                                Text(
                                    text = "Widget Pile de lectures",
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
                                    .padding(horizontal = 16.dp, vertical = 12.dp)
                            ) {
                                Button(
                                    onClick = {
                                        if (isSaving) return@Button
                                        isSaving = true
                                        saveAndFinish(
                                            ReadStackWidgetConfig(
                                                period = selectedPeriod,
                                                backdrop = selectedBackdrop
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
                        item(key = "live_preview") {
                            LiveReadStackWidgetPreview(
                                books = activeBooks,
                                period = selectedPeriod,
                                periodLabel = activePeriodLabel,
                                backdrop = selectedBackdrop,
                                isDarkMode = darkTheme
                            )
                        }

                        item(key = "appearance_card") {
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
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Text(
                                        text = "Style Material You",
                                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold)
                                    )
                                    Text(
                                        text = "L'en-tête s'adapte automatiquement au thème clair/sombre et aux couleurs dynamiques du système.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    SingleChoiceSegmentedButtonRow(
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        val options = ReadStackBackdrop.entries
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
                            }
                        }

                        item(key = "period_header") {
                            Text(
                                text = "Contenu de la pile",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                                modifier = Modifier.padding(top = 4.dp)
                            )
                        }

                        item(key = "period_year") {
                            PeriodOptionCard(
                                title = "Cette année ($currentYear)",
                                subtitle = "Empile tous les livres terminés cette année",
                                count = yearBooks.size,
                                icon = Icons.Rounded.CalendarToday,
                                selected = selectedPeriod == ReadStackPeriod.YEAR,
                                onClick = { selectedPeriod = ReadStackPeriod.YEAR }
                            )
                        }

                        item(key = "period_month") {
                            PeriodOptionCard(
                                title = "Ce mois-ci ($shortMonthLabel)",
                                subtitle = "Empile uniquement les livres terminés ce mois-ci",
                                count = monthBooks.size,
                                icon = Icons.Rounded.CalendarMonth,
                                selected = selectedPeriod == ReadStackPeriod.MONTH,
                                onClick = { selectedPeriod = ReadStackPeriod.MONTH }
                            )
                        }

                        item(key = "period_to_read") {
                            PeriodOptionCard(
                                title = "À lire",
                                subtitle = "Empile tous les livres dans votre pile à lire",
                                count = toReadBooks.size,
                                icon = Icons.Rounded.Bookmarks,
                                selected = selectedPeriod == ReadStackPeriod.TO_READ,
                                onClick = { selectedPeriod = ReadStackPeriod.TO_READ }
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

    private fun saveAndFinish(config: ReadStackWidgetConfig) {
        ReadStackWidgetPreferences.saveConfig(this, appWidgetId, config)
        val manager = AppWidgetManager.getInstance(this)
        lifecycleScope.launch {
            withContext(Dispatchers.IO) {
                ReadStackWidgetProvider.updateSingleWidget(
                    this@ReadStackWidgetConfigActivity,
                    manager,
                    appWidgetId
                )
            }
            val resultValue = Intent().putExtra(
                AppWidgetManager.EXTRA_APPWIDGET_ID,
                appWidgetId
            )
            setResult(RESULT_OK, resultValue)
            finish()
        }
    }
}

@Composable
private fun LiveReadStackWidgetPreview(
    books: List<Book>,
    period: ReadStackPeriod,
    periodLabel: String,
    backdrop: ReadStackBackdrop,
    isDarkMode: Boolean
) {
    val isTransparent = backdrop == ReadStackBackdrop.TRANSPARENT
    var simulateLightWallpaper by remember { mutableStateOf(!isDarkMode) }
    val colorScheme = MaterialTheme.colorScheme

    val previewBooks = remember(books) { books.take(9).reversed() }
    val totalPages = remember(books) { books.sumOf { it.pageCount.coerceAtLeast(0) } }

    val spineBitmaps = remember(previewBooks, isDarkMode) {
        previewBooks.map { book ->
            val hDp = ReadStackWidgetLayout.spineHeightDpForPages(book.pageCount)
            val bmp = ReadStackWidgetRenderer.renderHorizontalSpineBitmap(
                book = book,
                widthPx = 220,
                heightPx = (hDp * 2.5f).toInt(),
                widthRatio = ReadStackWidgetLayout.spineWidthRatioForBook(book),
                isDarkMode = isDarkMode
            ).asImageBitmap()
            Pair(book, bmp)
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "Aperçu en direct (1x6)",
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
                Brush.linearGradient(listOf(Color(0xFFE8EEF5), Color(0xFFF6ECE2), Color(0xFFE3EAE4)))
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

        Surface(
            shape = RoundedCornerShape(26.dp),
            color = Color.Transparent,
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(26.dp))
                .background(wallpaperBrush)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(256.dp)
                    .padding(16.dp),
                horizontalArrangement = Arrangement.spacedBy(16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Realistic 1x6 vertical widget column
                Column(
                    modifier = Modifier
                        .width(84.dp)
                        .fillMaxHeight()
                        .then(
                            if (isTransparent) {
                                Modifier
                            } else {
                                Modifier
                                    .clip(RoundedCornerShape(22.dp))
                                    .background(colorScheme.surfaceContainerLow)
                                    .border(1.dp, colorScheme.outlineVariant, RoundedCornerShape(22.dp))
                            }
                        )
                        .padding(6.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    // Adaptive Material You header pill
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(colorScheme.primaryContainer)
                            .padding(horizontal = 4.dp, vertical = 6.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = books.size.toString(),
                            color = colorScheme.onPrimaryContainer,
                            fontWeight = FontWeight.Bold,
                            fontSize = 16.sp,
                            lineHeight = 18.sp
                        )
                        Text(
                            text = periodLabel,
                            color = colorScheme.onPrimaryContainer,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 10.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    // Stacked horizontal book spines
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                            .padding(top = 6.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp, Alignment.Bottom),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        if (spineBitmaps.isEmpty()) {
                            Text(
                                text = if (period == ReadStackPeriod.TO_READ) "Aucun\nlivre à lire" else "Aucun\nlivre lu",
                                color = colorScheme.onSurfaceVariant,
                                style = MaterialTheme.typography.labelSmall,
                                textAlign = TextAlign.Center,
                                modifier = Modifier
                                    .then(
                                        if (isTransparent) {
                                            Modifier
                                                .clip(RoundedCornerShape(12.dp))
                                                .background(colorScheme.surfaceContainerLow.copy(alpha = 0.94f))
                                                .border(1.dp, colorScheme.outlineVariant, RoundedCornerShape(12.dp))
                                                .padding(horizontal = 6.dp, vertical = 6.dp)
                                        } else {
                                            Modifier.padding(4.dp)
                                        }
                                    )
                            )
                        } else {
                            spineBitmaps.forEach { (book, bmp) ->
                                val heightDp = (ReadStackWidgetLayout.spineHeightDpForPages(book.pageCount) * 0.72f)
                                    .toInt()
                                    .coerceIn(14, 21)
                                    .dp
                                Image(
                                    bitmap = bmp,
                                    contentDescription = book.title,
                                    contentScale = ContentScale.FillBounds,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(heightDp)
                                )
                            }
                        }
                    }
                }

                // Live contextual summary panel
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = colorScheme.surface.copy(alpha = 0.92f),
                    border = BorderStroke(1.dp, colorScheme.outlineVariant.copy(alpha = 0.5f)),
                    modifier = Modifier.weight(1f)
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = colorScheme.secondaryContainer
                        ) {
                            Text(
                                text = periodLabel,
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                color = colorScheme.onSecondaryContainer,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }

                        Text(
                            text = "${books.size} livre${if (books.size > 1) "s" else ""}",
                            style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                            color = colorScheme.onSurface
                        )

                        if (totalPages > 0) {
                            Text(
                                text = "$totalPages pages empilées",
                                style = MaterialTheme.typography.bodySmall,
                                color = colorScheme.onSurfaceVariant
                            )
                        }

                        Text(
                            text = "Chaque tranche reprend automatiquement les couleurs extraites de sa couverture.",
                            style = MaterialTheme.typography.bodySmall,
                            color = colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PeriodOptionCard(
    title: String,
    subtitle: String,
    count: Int,
    icon: ImageVector,
    selected: Boolean,
    onClick: () -> Unit
) {
    val containerColor by animateColorAsState(
        targetValue = if (selected) {
            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f)
        } else {
            MaterialTheme.colorScheme.surfaceContainerLow
        },
        label = "periodCardContainer"
    )
    val borderColor by animateColorAsState(
        targetValue = if (selected) {
            MaterialTheme.colorScheme.primary
        } else {
            MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)
        },
        label = "periodCardBorder"
    )

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(20.dp),
        border = BorderStroke(if (selected) 2.dp else 1.dp, borderColor),
        colors = CardDefaults.cardColors(containerColor = containerColor)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(
                        if (selected) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.secondaryContainer
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = if (selected) MaterialTheme.colorScheme.onPrimary
                    else MaterialTheme.colorScheme.onSecondaryContainer,
                    modifier = Modifier.size(20.dp)
                )
            }

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold)
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.secondaryContainer
            ) {
                Text(
                    text = count.toString(),
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                )
            }

            if (selected) {
                Icon(
                    imageVector = Icons.Rounded.CheckCircle,
                    contentDescription = "Sélectionné",
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(22.dp)
                )
            }
        }
    }
}
