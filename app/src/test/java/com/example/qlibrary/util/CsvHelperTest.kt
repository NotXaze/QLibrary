package com.example.qlibrary.util

import com.example.qlibrary.data.local.entity.Book
import com.example.qlibrary.data.local.entity.ReadingStatus
import com.example.qlibrary.data.local.entity.Shelf
import com.example.qlibrary.data.local.relation.BookWithShelves
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CsvHelperTest {

    @Test
    fun exportAndParse_roundTripPreservesAllFields() {
        val book = Book(
            id = 42L,
            isbn13 = "9782070360024",
            isbn10 = "2070360024",
            title = "L'Étranger, \"édition spéciale\"",
            subtitle = "Roman",
            authors = listOf("Albert Camus", "Jean-Paul Sartre"),
            publisher = "Gallimard",
            publishedDate = "1942",
            description = "Première ligne\nDeuxième ligne avec, virgule",
            coverUrl = "https://example.com/cover.jpg",
            pageCount = 186,
            currentPage = 120,
            readingStatus = ReadingStatus.READING,
            seriesName = "Classiques",
            seriesVolume = 1,
            userRating = 5,
            userNotes = "Chef-d'œuvre!",
            startDate = 1700000000000L,
            finishDate = null,
            addedAt = 1699000000000L,
            spinePrimaryColor = "#112233",
            spineSecondaryColor = "#AABBCC",
            spineStyle = "CLASSIC",
            collectionId = 7L
        )
        val shelves = listOf(
            Shelf(shelfId = 1L, name = "Salon"),
            Shelf(shelfId = 2L, name = "Favoris")
        )

        val csv = CsvHelper.exportToCsv(
            books = listOf(BookWithShelves(book = book, shelves = shelves)),
            collectionNamesById = mapOf(7L to "Folio")
        )

        assertTrue(csv.startsWith("\uFEFF"))

        val parsed = CsvHelper.parseCsv(csv)
        assertEquals(0, parsed.invalidRowCount)
        assertEquals(1, parsed.rows.size)

        val row = parsed.rows.single()
        assertEquals(book.isbn13, row.book.isbn13)
        assertEquals(book.isbn10, row.book.isbn10)
        assertEquals(book.title, row.book.title)
        assertEquals(book.subtitle, row.book.subtitle)
        assertEquals(book.authors, row.book.authors)
        assertEquals(book.publisher, row.book.publisher)
        assertEquals(book.publishedDate, row.book.publishedDate)
        assertEquals(book.description, row.book.description)
        assertEquals(book.coverUrl, row.book.coverUrl)
        assertEquals(book.pageCount, row.book.pageCount)
        assertEquals(book.currentPage, row.book.currentPage)
        assertEquals(book.readingStatus, row.book.readingStatus)
        assertEquals(book.seriesName, row.book.seriesName)
        assertEquals(book.seriesVolume, row.book.seriesVolume)
        assertEquals(book.userRating, row.book.userRating)
        assertEquals(book.userNotes, row.book.userNotes)
        assertEquals(book.startDate, row.book.startDate)
        assertNull(row.book.finishDate)
        assertEquals(book.addedAt, row.book.addedAt)
        assertEquals(book.spinePrimaryColor, row.book.spinePrimaryColor)
        assertEquals(book.spineSecondaryColor, row.book.spineSecondaryColor)
        assertEquals(book.spineStyle, row.book.spineStyle)
        assertEquals("Folio", row.collectionName)
        assertEquals(listOf("Salon", "Favoris"), row.shelfNames)
    }

    @Test
    fun parseCsv_supportsSemicolonDelimiterAndFrenchHeaders() {
        val csv = """
            Titre;Auteurs;ISBN;Pages;Statut;Étagères;Note
            Le Petit Prince;Antoine de Saint-Exupéry;978-2-07-061275-8;96;Lu;Classiques|Favoris;5
            Dune;Frank Herbert;2266320548;704;En cours;SF;4
            ;Auteur Inconnu;;100;À lire;;0
        """.trimIndent()

        val result = CsvHelper.parseCsv(csv)
        assertEquals(1, result.invalidRowCount)
        assertEquals(2, result.rows.size)

        val first = result.rows[0]
        assertEquals("Le Petit Prince", first.book.title)
        assertEquals(listOf("Antoine de Saint-Exupéry"), first.book.authors)
        assertEquals("9782070612758", first.book.isbn13)
        assertEquals(96, first.book.pageCount)
        assertEquals(ReadingStatus.READ, first.book.readingStatus)
        assertEquals(listOf("Classiques", "Favoris"), first.shelfNames)
        assertEquals(5, first.book.userRating)

        val second = result.rows[1]
        assertEquals("Dune", second.book.title)
        assertEquals("2266320548", second.book.isbn10)
        assertEquals(ReadingStatus.READING, second.book.readingStatus)
        assertEquals(listOf("SF"), second.shelfNames)
    }

    @Test
    fun parseCsv_emptyContentReturnsEmptyResult() {
        val result = CsvHelper.parseCsv("")
        assertEquals(0, result.rows.size)
        assertEquals(0, result.invalidRowCount)
    }

    @Test
    fun parseCsv_detectsDelimiterWithEscapedQuotesInHeader() {
        val csv = listOf(
            "\"Title\";\"Author \"\"Main, Co, Jr, Ed\"\"\";isbn_13;isbn_10;sous_titre;tome",
            "\"Le Nom de la Rose\";\"Umberto Eco\";978-2-253-03313-4;2253033138;Roman historique;0"
        ).joinToString("\n")

        val result = CsvHelper.parseCsv(csv)
        assertEquals(0, result.invalidRowCount)
        assertEquals(1, result.rows.size)
        val row = result.rows.single()
        assertEquals("Le Nom de la Rose", row.book.title)
        assertEquals("9782253033134", row.book.isbn13)
        assertEquals("2253033138", row.book.isbn10)
        assertEquals("Roman historique", row.book.subtitle)
        assertEquals(0, row.book.seriesVolume)
    }

    @Test
    fun parseCsv_midFieldUnquotedQuotesDoNotCorruptSubsequentRows() {
        val csv = """
            Titre;Auteurs;Tome
            Le 12" Vinyle;Auteur Un;-3
            Fondation;Isaac Asimov;1
        """.trimIndent()

        val result = CsvHelper.parseCsv(csv)
        assertEquals(0, result.invalidRowCount)
        assertEquals(2, result.rows.size)
        assertEquals("Le 12\" Vinyle", result.rows[0].book.title)
        assertNull(result.rows[0].book.seriesVolume)
        assertEquals("Fondation", result.rows[1].book.title)
        assertEquals(1, result.rows[1].book.seriesVolume)
    }
}
