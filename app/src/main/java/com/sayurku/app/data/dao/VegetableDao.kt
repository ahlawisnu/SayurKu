package com.sayurku.app.data.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.sayurku.app.data.entity.VegetableItemEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface VegetableDao {
    @Query("SELECT * FROM vegetable_items ORDER BY name ASC")
    fun observeAllItems(): Flow<List<VegetableItemEntity>>

    @Query("SELECT * FROM vegetable_items ORDER BY name ASC")
    suspend fun getAllItemsOnce(): List<VegetableItemEntity>

    @Query("SELECT * FROM vegetable_items WHERE id = :id LIMIT 1")
    suspend fun getItemById(id: String): VegetableItemEntity?

    @Query("SELECT * FROM vegetable_items WHERE id = :id LIMIT 1")
    fun observeItemById(id: String): Flow<VegetableItemEntity?>

    @Query("SELECT COUNT(*) FROM vegetable_items")
    suspend fun countItems(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertItem(item: VegetableItemEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAllItems(items: List<VegetableItemEntity>)

    @Update
    suspend fun updateItem(item: VegetableItemEntity)

    @Query("DELETE FROM vegetable_items WHERE id = :id")
    suspend fun deleteItemById(id: String)

    @Query("SELECT COUNT(*) FROM order_items WHERE itemId = :itemId")
    suspend fun countOrderItemsReferencing(itemId: String): Int

    @Query("DELETE FROM vegetable_items")
    suspend fun clearAllItems()
}
