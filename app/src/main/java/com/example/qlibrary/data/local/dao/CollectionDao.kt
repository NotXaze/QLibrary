package com.example.qlibrary.data.local.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.example.qlibrary.data.local.entity.BookCollection
import com.example.qlibrary.data.local.entity.CollectionShelfCrossRef
import kotlinx.coroutines.flow.Flow

@Dao
interface CollectionDao {
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertCollection(collection: BookCollection): Long

    @Update
    suspend fun updateCollection(collection: BookCollection)

    @Delete
    suspend fun deleteCollection(collection: BookCollection)

    @Query("DELETE FROM collections WHERE collectionId = :collectionId")
    suspend fun deleteCollectionById(collectionId: Long)

    @Query("SELECT * FROM collections WHERE collectionId = :collectionId")
    fun getCollectionById(collectionId: Long): Flow<BookCollection?>

    @Query("SELECT * FROM collections WHERE name = :name LIMIT 1")
    suspend fun getCollectionByName(name: String): BookCollection?

    @Query("SELECT * FROM collections ORDER BY name ASC")
    fun getAllCollections(): Flow<List<BookCollection>>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertCollectionShelfCrossRef(crossRef: CollectionShelfCrossRef)

    @Delete
    suspend fun deleteCollectionShelfCrossRef(crossRef: CollectionShelfCrossRef)

    @Query("SELECT shelfId FROM collection_shelf_cross_ref WHERE collectionId = :collectionId")
    suspend fun getShelfIdsForCollection(collectionId: Long): List<Long>

    @Query("SELECT shelfId FROM collection_shelf_cross_ref WHERE collectionId = :collectionId")
    fun getShelfIdsForCollectionFlow(collectionId: Long): Flow<List<Long>>

    @Query("SELECT collectionId FROM collection_shelf_cross_ref WHERE shelfId = :shelfId")
    fun getCollectionIdsForShelfFlow(shelfId: Long): Flow<List<Long>>

    @Query("SELECT * FROM collection_shelf_cross_ref")
    fun getAllCollectionShelfCrossRefs(): Flow<List<CollectionShelfCrossRef>>
}
