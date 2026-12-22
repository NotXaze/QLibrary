package com.example.qlibrary.ui.shelves

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.qlibrary.data.local.entity.Book
import com.example.qlibrary.data.local.entity.BookCollection
import com.example.qlibrary.data.local.entity.ReadingStatus
import com.example.qlibrary.data.local.entity.Shelf
import com.example.qlibrary.data.local.relation.ShelfWithBooks
import com.example.qlibrary.data.repository.BookRepository
import com.example.qlibrary.util.SpineStyle
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.shareIn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class ShelfUiItem(
    val shelf: Shelf,
    val books: List<Book>,
    val readCount: Int,
    val readingCount: Int,
    val linkedCollections: List<BookCollection>
)

data class CollectionUiItem(
    val collection: BookCollection,
    val books: List<Book>,
    val readCount: Int,
    val linkedShelves: List<Shelf>
)

class ShelvesViewModel(
    private val bookRepository: BookRepository
) : ViewModel() {

    val allBooks: StateFlow<List<Book>> =
        bookRepository.getAllBooks().stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = emptyList()
        )

    val shelvesWithBooks: StateFlow<List<ShelfWithBooks>> =
        bookRepository.getAllShelvesWithBooks().stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = emptyList()
        )

    val collections: StateFlow<List<BookCollection>> =
        bookRepository.getAllCollections().stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = emptyList()
        )

    private val allCrossRefs = bookRepository.getAllCollectionShelfCrossRefs()
        .shareIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            replay = 1
        )

    val shelfItems: StateFlow<List<ShelfUiItem>> = combine(
        shelvesWithBooks,
        collections,
        allCrossRefs
    ) { shelves, allCols, crossRefs ->
        val colsById = allCols.associateBy { it.collectionId }
        val colIdsByShelf = crossRefs.groupBy({ it.shelfId }, { it.collectionId })
        shelves.map { item ->
            val linkedCols = colIdsByShelf[item.shelf.shelfId]
                .orEmpty()
                .mapNotNull { colsById[it] }
                .sortedBy { it.name.lowercase() }
            ShelfUiItem(
                shelf = item.shelf,
                books = item.books,
                readCount = item.books.count { it.readingStatus == ReadingStatus.READ },
                readingCount = item.books.count { it.readingStatus == ReadingStatus.READING },
                linkedCollections = linkedCols
            )
        }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = emptyList()
    )

    val collectionItems: StateFlow<List<CollectionUiItem>> = combine(
        collections,
        allBooks,
        shelvesWithBooks,
        allCrossRefs
    ) { allCols, books, shelves, crossRefs ->
        val booksByCollection = books.groupBy { it.collectionId }
        val shelvesById = shelves.associateBy({ it.shelf.shelfId }, { it.shelf })
        val shelfIdsByCollection = crossRefs.groupBy({ it.collectionId }, { it.shelfId })

        allCols.map { col ->
            val colBooks = booksByCollection[col.collectionId]
                .orEmpty()
                .sortedWith(
                    compareBy<Book>(
                        { it.seriesName?.lowercase().orEmpty() },
                        { it.seriesVolume ?: Int.MAX_VALUE },
                        { it.title.lowercase() }
                    )
                )
            val linkedShelves = shelfIdsByCollection[col.collectionId]
                .orEmpty()
                .mapNotNull { shelvesById[it] }
                .sortedBy { it.name.lowercase() }
            CollectionUiItem(
                collection = col,
                books = colBooks,
                readCount = colBooks.count { it.readingStatus == ReadingStatus.READ },
                linkedShelves = linkedShelves
            )
        }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = emptyList()
    )

    val toReadBooks: StateFlow<List<Book>> =
        allBooks
            .map { books ->
                books.filter { it.readingStatus == ReadingStatus.TO_READ }
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5_000),
                initialValue = emptyList()
            )

    val toReadCount: StateFlow<Int> =
        toReadBooks
            .map { it.size }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5_000),
                initialValue = 0
            )

    private val _feedbackMessage = MutableStateFlow<String?>(null)
    val feedbackMessage: StateFlow<String?> = _feedbackMessage.asStateFlow()

    fun createShelf(name: String, colorHex: String?) {
        val trimmed = name.trim()
        if (trimmed.isEmpty()) {
            _feedbackMessage.value = "Le nom de l'étagère ne peut pas être vide"
            return
        }
        viewModelScope.launch {
            try {
                val existing = bookRepository.getShelfByName(trimmed)
                if (existing != null) {
                    _feedbackMessage.value = "Une étagère nommée « $trimmed » existe déjà"
                } else {
                    bookRepository.insertShelf(Shelf(name = trimmed, colorHex = colorHex))
                    _feedbackMessage.value = "Étagère « $trimmed » créée"
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                _feedbackMessage.value = "Impossible de créer l'étagère"
            }
        }
    }

    fun updateShelf(shelf: Shelf, newName: String, newColorHex: String?) {
        val trimmed = newName.trim()
        if (trimmed.isEmpty()) {
            _feedbackMessage.value = "Le nom de l'étagère ne peut pas être vide"
            return
        }
        viewModelScope.launch {
            try {
                val existing = bookRepository.getShelfByName(trimmed)
                if (existing != null && existing.shelfId != shelf.shelfId) {
                    _feedbackMessage.value = "Une étagère nommée « $trimmed » existe déjà"
                } else {
                    bookRepository.updateShelf(shelf.copy(name = trimmed, colorHex = newColorHex))
                    _feedbackMessage.value = "Étagère « $trimmed » mise à jour"
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                _feedbackMessage.value = "Impossible de mettre à jour l'étagère"
            }
        }
    }

    fun deleteShelf(shelf: Shelf) {
        viewModelScope.launch {
            try {
                bookRepository.deleteShelf(shelf)
                _feedbackMessage.value = "Étagère « ${shelf.name} » supprimée"
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                _feedbackMessage.value = "Impossible de supprimer l'étagère"
            }
        }
    }

    fun createCollection(name: String, colorHex: String?) {
        val trimmed = name.trim()
        if (trimmed.isEmpty()) {
            _feedbackMessage.value = "Le nom de la collection ne peut pas être vide"
            return
        }
        viewModelScope.launch {
            try {
                val existing = bookRepository.getCollectionByName(trimmed)
                if (existing != null) {
                    _feedbackMessage.value = "Une collection nommée « $trimmed » existe déjà"
                } else {
                    bookRepository.insertCollection(BookCollection(name = trimmed, colorHex = colorHex))
                    _feedbackMessage.value = "Collection « $trimmed » créée"
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                _feedbackMessage.value = "Impossible de créer la collection"
            }
        }
    }

    fun updateCollection(collection: BookCollection, newName: String, newColorHex: String?) {
        val trimmed = newName.trim()
        if (trimmed.isEmpty()) {
            _feedbackMessage.value = "Le nom de la collection ne peut pas être vide"
            return
        }
        viewModelScope.launch {
            try {
                val existing = bookRepository.getCollectionByName(trimmed)
                if (existing != null && existing.collectionId != collection.collectionId) {
                    _feedbackMessage.value = "Une collection nommée « $trimmed » existe déjà"
                } else {
                    bookRepository.updateCollection(collection.copy(name = trimmed, colorHex = newColorHex))
                    _feedbackMessage.value = "Collection « $trimmed » mise à jour"
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                _feedbackMessage.value = "Impossible de mettre à jour la collection"
            }
        }
    }

    fun deleteCollection(collection: BookCollection) {
        viewModelScope.launch {
            try {
                bookRepository.deleteCollection(collection)
                _feedbackMessage.value = "Collection « ${collection.name} » supprimée"
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                _feedbackMessage.value = "Impossible de supprimer la collection"
            }
        }
    }

    suspend fun getBooksForShelfOrdered(shelfId: Long): List<Book> =
        bookRepository.getBooksForShelfOrdered(shelfId)

    fun saveShelfBooksOrder(shelfId: Long, orderedBookIds: List<Long>, onSaved: () -> Unit) {
        val distinctIds = orderedBookIds.distinct()
        viewModelScope.launch {
            try {
                bookRepository.updateShelfBooksOrder(shelfId, distinctIds)
                _feedbackMessage.value = "Ordre de l'étagère enregistré"
                onSaved()
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                _feedbackMessage.value = "Impossible d'enregistrer l'ordre de l'étagère"
            }
        }
    }

    fun setBooksForShelf(shelf: Shelf, selectedBookIds: Set<Long>) {
        viewModelScope.launch {
            try {
                bookRepository.setBooksForShelf(shelf.shelfId, selectedBookIds)
                _feedbackMessage.value = "Livres de « ${shelf.name} » mis à jour"
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                _feedbackMessage.value = "Impossible de mettre à jour les livres de l'étagère"
            }
        }
    }

    fun setBooksForCollection(collection: BookCollection, selectedBookIds: Set<Long>) {
        viewModelScope.launch {
            try {
                bookRepository.setBooksForCollection(collection.collectionId, selectedBookIds)
                _feedbackMessage.value = "Livres de « ${collection.name} » mis à jour"
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                _feedbackMessage.value = "Impossible de mettre à jour les livres de la collection"
            }
        }
    }

    fun applySpineStyleToCollection(collection: BookCollection, style: SpineStyle) {
        viewModelScope.launch {
            try {
                val count = bookRepository.applySpineStyleToCollection(collection.collectionId, style.name)
                _feedbackMessage.value = if (count > 0) {
                    "Style « ${style.label} » appliqué à $count livre${if (count > 1) "s" else ""}"
                } else {
                    "Aucun livre dans « ${collection.name} »"
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                _feedbackMessage.value = "Impossible d'appliquer le style à la collection"
            }
        }
    }

    fun getShelfIdsForCollectionFlow(collectionId: Long) =
        bookRepository.getShelfIdsForCollectionFlow(collectionId)

    fun getCollectionIdsForShelfFlow(shelfId: Long) =
        bookRepository.getCollectionIdsForShelfFlow(shelfId)

    fun toggleCollectionOnShelf(collectionId: Long, shelfId: Long, attach: Boolean) {
        viewModelScope.launch {
            try {
                if (attach) {
                    bookRepository.addCollectionToShelf(collectionId, shelfId)
                } else {
                    bookRepository.removeCollectionFromShelf(collectionId, shelfId)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                _feedbackMessage.value = "Impossible de modifier l'association"
            }
        }
    }

    fun clearFeedback() {
        _feedbackMessage.value = null
    }
}
