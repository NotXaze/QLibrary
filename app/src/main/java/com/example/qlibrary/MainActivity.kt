package com.example.qlibrary

import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.qlibrary.data.local.entity.ReadingStatus
import com.example.qlibrary.data.preferences.ThemeMode
import com.example.qlibrary.data.preferences.UserPreferences
import com.example.qlibrary.ui.navigation.QLibraryApp
import com.example.qlibrary.ui.theme.QLibraryTheme

class MainActivity : ComponentActivity() {

    private val appContainer by lazy { (application as QLibraryApplication).appContainer }
    private var pendingBookId by mutableStateOf<Long?>(null)
    private var pendingShelfId by mutableStateOf<Long?>(null)
    private var pendingStatusFilter by mutableStateOf<ReadingStatus?>(null)
    private var pendingOpenScanner by mutableStateOf(false)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        if (savedInstanceState == null) {
            handleLaunchIntent(intent)
        }
        setContent {
            val prefs by appContainer.userPreferencesRepository.userPreferences
                .collectAsStateWithLifecycle(initialValue = UserPreferences())

            val darkTheme = when (prefs.themeMode) {
                ThemeMode.SYSTEM -> isSystemInDarkTheme()
                ThemeMode.LIGHT -> false
                ThemeMode.DARK -> true
            }

            DisposableEffect(darkTheme) {
                enableEdgeToEdge(
                    statusBarStyle = SystemBarStyle.auto(
                        lightScrim = Color.TRANSPARENT,
                        darkScrim = Color.TRANSPARENT
                    ) { darkTheme },
                    navigationBarStyle = SystemBarStyle.auto(
                        lightScrim = LIGHT_NAV_SCRIM,
                        darkScrim = DARK_NAV_SCRIM
                    ) { darkTheme }
                )
                onDispose {}
            }

            QLibraryTheme(
                darkTheme = darkTheme,
                dynamicColor = prefs.dynamicColor
            ) {
                QLibraryApp(
                    appContainer = appContainer,
                    initialBookId = pendingBookId,
                    onInitialBookHandled = { pendingBookId = null },
                    initialShelfId = pendingShelfId,
                    onInitialShelfHandled = { pendingShelfId = null },
                    initialStatusFilter = pendingStatusFilter,
                    onInitialStatusFilterHandled = { pendingStatusFilter = null },
                    initialOpenScanner = pendingOpenScanner,
                    onInitialOpenScannerHandled = { pendingOpenScanner = false }
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleLaunchIntent(intent)
    }

    override fun onDestroy() {
        if (!isChangingConfigurations) {
            appContainer.stopActiveServices()
        }
        super.onDestroy()
    }

    private fun handleLaunchIntent(intent: Intent?) {
        if (intent == null) return
        extractBookId(intent)?.let { pendingBookId = it }
        extractShelfId(intent)?.let { pendingShelfId = it }
        extractStatusFilter(intent)?.let { pendingStatusFilter = it }
        if (intent.getBooleanExtra(EXTRA_OPEN_SCANNER, false)) {
            pendingOpenScanner = true
        }
    }

    private fun extractBookId(intent: Intent?): Long? {
        val id = intent?.getLongExtra(EXTRA_BOOK_ID, NO_ID) ?: NO_ID
        return if (id != NO_ID && id > 0L) id else null
    }

    private fun extractShelfId(intent: Intent?): Long? {
        val id = intent?.getLongExtra(EXTRA_SHELF_ID, NO_ID) ?: NO_ID
        return if (id != NO_ID && id > 0L) id else null
    }

    private fun extractStatusFilter(intent: Intent?): ReadingStatus? {
        val raw = intent?.getStringExtra(EXTRA_STATUS_FILTER) ?: return null
        return runCatching { ReadingStatus.valueOf(raw) }.getOrNull()
    }

    companion object {
        const val EXTRA_BOOK_ID = "extra_book_id"
        const val EXTRA_SHELF_ID = "extra_shelf_id"
        const val EXTRA_STATUS_FILTER = "extra_status_filter"
        const val EXTRA_OPEN_SCANNER = "extra_open_scanner"
        private const val NO_ID = -1L
        private val LIGHT_NAV_SCRIM = Color.argb(0xe6, 0xFF, 0xFF, 0xFF)
        private val DARK_NAV_SCRIM = Color.argb(0x80, 0x1b, 0x1b, 0x1b)
    }
}
