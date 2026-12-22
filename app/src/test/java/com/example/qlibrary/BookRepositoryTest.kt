package com.example.qlibrary

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.preferencesOf
import androidx.datastore.preferences.core.stringPreferencesKey
import com.example.qlibrary.data.local.AppDatabase
import com.example.qlibrary.data.local.entity.Book
import com.example.qlibrary.data.preferences.ThemeMode
import com.example.qlibrary.data.preferences.UserPreferences
import com.example.qlibrary.data.preferences.UserPreferencesRepository
import com.example.qlibrary.data.remote.NetworkClient
import com.example.qlibrary.data.remote.mapper.BnfXmlParser
import com.example.qlibrary.data.remote.mapper.toBook
import com.example.qlibrary.data.remote.mapper.toHttpsUrl
import com.example.qlibrary.data.remote.model.GoogleBookItem
import com.example.qlibrary.data.remote.model.GoogleIndustryIdentifier
import com.example.qlibrary.data.remote.model.GoogleVolumeInfo
import com.example.qlibrary.data.remote.model.OpenLibraryAuthor
import com.example.qlibrary.data.remote.model.OpenLibraryBookData
import com.example.qlibrary.data.remote.model.OpenLibraryDoc
import com.example.qlibrary.data.remote.model.OpenLibraryIdentifiers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import okhttp3.logging.HttpLoggingInterceptor
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException

class BookRepositoryTest {

    @Test
    fun testProgressPercentageCalculation() {
        val bookZero = Book(title = "Test", pageCount = 0, currentPage = 0)
        assertEquals(0, bookZero.progressPercentage)

        val bookHalf = Book(title = "Test", pageCount = 200, currentPage = 100)
        assertEquals(50, bookHalf.progressPercentage)

        val bookFull = Book(title = "Test", pageCount = 300, currentPage = 300)
        assertEquals(100, bookFull.progressPercentage)

        val bookOverflow = Book(title = "Test", pageCount = 100, currentPage = 150)
        assertEquals(100, bookOverflow.progressPercentage)

        val bookNegativePageCount = Book(title = "Test", pageCount = -10, currentPage = 5)
        assertEquals(0, bookNegativePageCount.progressPercentage)
    }

    @Test
    fun testToHttpsUrlConversion() {
        assertEquals("https://books.google.com/test.jpg", "http://books.google.com/test.jpg".toHttpsUrl())
        assertEquals("https://books.google.com/upper.jpg", "HTTP://books.google.com/upper.jpg".toHttpsUrl())
        assertEquals("https://covers.openlibrary.org/1.jpg", "https://covers.openlibrary.org/1.jpg".toHttpsUrl())
        assertEquals("https://covers.openlibrary.org/2.jpg", "//covers.openlibrary.org/2.jpg".toHttpsUrl())
        assertNull("   ".toHttpsUrl())
        assertNull((null as String?).toHttpsUrl())
    }

    @Test
    fun testGoogleBookMapperIgnoresNonIsbnIdentifiersAndNormalizesFields() {
        val item = GoogleBookItem(
            id = "g-1",
            volumeInfo = GoogleVolumeInfo(
                title = "  Dune  ",
                subtitle = "   ",
                authors = listOf(" Frank Herbert ", ""),
                pageCount = -15,
                industryIdentifiers = listOf(
                    GoogleIndustryIdentifier(type = "OTHER", identifier = "1234567890"),
                    GoogleIndustryIdentifier(type = "ISBN_13", identifier = "978-2-266-32054-2")
                )
            )
        )

        val book = item.toBook()
        assertEquals("Dune", book.title)
        assertNull(book.subtitle)
        assertEquals(listOf("Frank Herbert"), book.authors)
        assertEquals(0, book.pageCount)
        assertEquals("9782266320542", book.isbn13)
        assertNull(book.isbn10)
    }

    @Test
    fun testOpenLibraryBookDataFallsBackToDefaultIsbnWhenIdentifierBlank() {
        val data = OpenLibraryBookData(
            title = "Fondation",
            authors = listOf(OpenLibraryAuthor(name = "Isaac Asimov"), OpenLibraryAuthor(name = "  ")),
            numberOfPages = -5,
            identifiers = OpenLibraryIdentifiers(
                isbn13 = listOf("---"),
                isbn10 = emptyList()
            )
        )

        val book = data.toBook(defaultIsbn = "978-2-07-036053-6")
        assertEquals("9782070360536", book.isbn13)
        assertNull(book.isbn10)
        assertEquals(listOf("Isaac Asimov"), book.authors)
        assertEquals(0, book.pageCount)
    }

    @Test
    fun testOpenLibraryDocIgnoresNonPositiveCoverId() {
        val doc = OpenLibraryDoc(
            title = "1984",
            coverI = 0L,
            numberOfPagesMedian = 328
        )

        val book = doc.toBook()
        assertNull(book.coverUrl)
        assertEquals(328, book.pageCount)
    }

    @Test
    fun testBnfXmlParserPageCountAndBlankXml() {
        assertNull(BnfXmlParser.parseDublinCoreToBook("   ", "9782070360024"))
        assertEquals(320, BnfXmlParser.extractPageCount("320 p."))
        assertEquals(412, BnfXmlParser.extractPageCount("1 vol. (412 p.) ; 21 cm"))
        assertEquals(256, BnfXmlParser.extractPageCount("256 pages"))
        assertEquals(0, BnfXmlParser.extractPageCount("1 vol. ; 18 cm"))
    }

    @Test
    fun testUserPreferencesRepositoryRecoversFromIOException() = runTest {
        val failingDataStore = object : DataStore<Preferences> {
            override val data: Flow<Preferences> = flow {
                throw IOException("Simulated disk read error")
            }

            override suspend fun updateData(transform: suspend (t: Preferences) -> Preferences): Preferences =
                emptyPreferences()
        }

        val repo = UserPreferencesRepository(failingDataStore)
        val prefs = repo.userPreferences.first()
        assertEquals(UserPreferences(themeMode = ThemeMode.SYSTEM, dynamicColor = true), prefs)
    }

    @Test
    fun testUserPreferencesRepositoryRethrowsNonIOException() = runTest {
        val crashingDataStore = object : DataStore<Preferences> {
            override val data: Flow<Preferences> = flow {
                throw IllegalStateException("Unexpected failure")
            }

            override suspend fun updateData(transform: suspend (t: Preferences) -> Preferences): Preferences =
                emptyPreferences()
        }

        val repo = UserPreferencesRepository(crashingDataStore)
        var caught = false
        try {
            repo.userPreferences.first()
        } catch (_: IllegalStateException) {
            caught = true
        }
        assertTrue(caught)
    }

    @Test
    fun testUserPreferencesRepositoryHandlesUnknownThemeValue() = runTest {
        val dataStore = object : DataStore<Preferences> {
            override val data: Flow<Preferences> = flowOf(
                preferencesOf(stringPreferencesKey("theme_mode") to "UNKNOWN_MODE")
            )

            override suspend fun updateData(transform: suspend (t: Preferences) -> Preferences): Preferences =
                emptyPreferences()
        }

        val repo = UserPreferencesRepository(dataStore)
        val prefs = repo.userPreferences.first()
        assertEquals(ThemeMode.SYSTEM, prefs.themeMode)
        assertTrue(prefs.dynamicColor)
    }

    @Test
    fun testNetworkClientSecurityAndTimeouts() {
        assertEquals(HttpLoggingInterceptor.Level.NONE, NetworkClient.loggingInterceptor.level)
        val client = NetworkClient.okHttpClient
        assertEquals(NetworkClient.CONNECT_TIMEOUT_SECONDS * 1000L, client.connectTimeoutMillis.toLong())
        assertEquals(NetworkClient.READ_TIMEOUT_SECONDS * 1000L, client.readTimeoutMillis.toLong())
        assertEquals(NetworkClient.WRITE_TIMEOUT_SECONDS * 1000L, client.writeTimeoutMillis.toLong())
        assertEquals(NetworkClient.CALL_TIMEOUT_SECONDS * 1000L, client.callTimeoutMillis.toLong())
        assertTrue(client.retryOnConnectionFailure)
    }

    @Test
    fun testAppDatabaseMigrationChainIsContinuousUpToVersion7() {
        val migrations = AppDatabase.ALL_MIGRATIONS.toList()
        assertEquals(6, migrations.size)
        assertEquals(1, migrations.first().startVersion)
        assertEquals(7, migrations.last().endVersion)
        assertEquals(6, AppDatabase.MIGRATION_6_7.startVersion)
        assertEquals(7, AppDatabase.MIGRATION_6_7.endVersion)
        migrations.zipWithNext().forEach { (prev, next) ->
            assertEquals(prev.endVersion, next.startVersion)
        }
    }
}
