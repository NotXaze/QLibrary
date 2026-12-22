package com.example.qlibrary

import com.example.qlibrary.data.local.entity.Book
import com.example.qlibrary.data.local.entity.BookCollection
import com.example.qlibrary.data.local.entity.BookShelfCrossRef
import com.example.qlibrary.data.repository.BookRepository
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class CollectionShelfSubscriptionTest {

    private lateinit var fakeBookDao: FakeBookDao
    private lateinit var fakeShelfDao: FakeShelfDao
    private lateinit var fakeCollectionDao: FakeCollectionDao
    private lateinit var repository: BookRepository

    @Before
    fun setUp() {
        val state = FakeDatabaseState()
        fakeBookDao = FakeBookDao(state)
        fakeShelfDao = FakeShelfDao(state)
        fakeCollectionDao = FakeCollectionDao(state)
        repository = BookRepository(
            bookDao = fakeBookDao,
            shelfDao = fakeShelfDao,
            googleBooksApi = FakeGoogleBooksApiService(),
            openLibraryApi = FakeOpenLibraryApiService(),
            collectionDao = fakeCollectionDao
        )
    }

    @Test
    fun `subscribing shelf to collection adds existing and future books automatically`() = runTest {
        val collectionId = repository.insertCollection(BookCollection(name = "Folio SF"))
        val shelfId = 10L

        // Existing book already in the collection
        val existingBookId = repository.insertBook(
            Book(title = "Dune", collectionId = collectionId)
        )
        assertTrue(fakeBookDao.getShelfIdsForBook(existingBookId).isEmpty())

        // Subscribe shelf to collection -> existing book should be added to the shelf
        repository.addCollectionToShelf(collectionId = collectionId, shelfId = shelfId)

        assertEquals(listOf(collectionId), repository.getCollectionIdsForShelfFlow(shelfId).first())
        assertTrue(shelfId in fakeBookDao.getShelfIdsForBook(existingBookId))

        // Insert a new book into the collection -> automatically added to subscribed shelf
        val newBookId = repository.insertBook(
            Book(title = "Le Messie de Dune", collectionId = collectionId)
        )
        assertTrue(shelfId in fakeBookDao.getShelfIdsForBook(newBookId))

        // Assign an existing book to the collection via setBooksCollection -> automatically added
        val standaloneBookId = repository.insertBook(Book(title = "Les Enfants de Dune"))
        assertFalse(shelfId in fakeBookDao.getShelfIdsForBook(standaloneBookId))

        repository.setBooksCollection(listOf(standaloneBookId), collectionId)
        assertTrue(shelfId in fakeBookDao.getShelfIdsForBook(standaloneBookId))
    }

    @Test
    fun `unsubscribing shelf from collection stops automatic addition of future books`() = runTest {
        val collectionId = repository.insertCollection(BookCollection(name = "Pléiade"))
        val shelfId = 20L

        repository.addCollectionToShelf(collectionId = collectionId, shelfId = shelfId)
        val bookWhileSubscribed = repository.insertBook(
            Book(title = "Les Misérables", collectionId = collectionId)
        )
        assertTrue(shelfId in fakeBookDao.getShelfIdsForBook(bookWhileSubscribed))

        // Unsubscribe
        repository.removeCollectionFromShelf(collectionId = collectionId, shelfId = shelfId)
        assertTrue(repository.getCollectionIdsForShelfFlow(shelfId).first().isEmpty())

        // Future book added to collection should NOT be added to shelf
        val bookAfterUnsubscribe = repository.insertBook(
            Book(title = "Notre-Dame de Paris", collectionId = collectionId)
        )
        assertFalse(shelfId in fakeBookDao.getShelfIdsForBook(bookAfterUnsubscribe))
    }

    @Test
    fun `updating a book or managing collection books syncs to all subscribed shelves`() = runTest {
        val collectionId = repository.insertCollection(BookCollection(name = "Cosmere"))
        val shelfA = 1L
        val shelfB = 2L

        repository.addCollectionToShelf(collectionId = collectionId, shelfId = shelfA)
        repository.addCollectionToShelf(collectionId = collectionId, shelfId = shelfB)

        val bookId = repository.insertBook(Book(title = "Elantris"))
        assertTrue(fakeBookDao.getShelfIdsForBook(bookId).isEmpty())

        repository.setBooksForCollection(collectionId, setOf(bookId))
        val bookShelves = fakeBookDao.getShelfIdsForBook(bookId).toSet()
        assertEquals(setOf(shelfA, shelfB), bookShelves)
    }

    @Test
    fun `subscribing collection to shelf appends books after existing max position`() = runTest {
        val collectionId = repository.insertCollection(BookCollection(name = "Ailleurs et Demain"))
        val shelfId = 30L
        val existingOnShelfId = repository.insertBook(Book(title = "Manuel"))
        fakeBookDao.crossRefs.add(BookShelfCrossRef(bookId = existingOnShelfId, shelfId = shelfId, position = 6))

        val colBook1 = repository.insertBook(Book(title = "Hypérion", collectionId = collectionId))
        val colBook2 = repository.insertBook(Book(title = "La Chute d'Hypérion", collectionId = collectionId))

        repository.addCollectionToShelf(collectionId = collectionId, shelfId = shelfId)

        assertEquals(6, fakeBookDao.crossRefs.first { it.bookId == existingOnShelfId && it.shelfId == shelfId }.position)
        assertEquals(7, fakeBookDao.crossRefs.first { it.bookId == colBook1 && it.shelfId == shelfId }.position)
        assertEquals(8, fakeBookDao.crossRefs.first { it.bookId == colBook2 && it.shelfId == shelfId }.position)
    }
}
