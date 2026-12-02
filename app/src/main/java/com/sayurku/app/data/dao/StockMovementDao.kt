package com.sayurku.app.data.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.sayurku.app.data.entity.StockMovementEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface StockMovementDao {
    @Query("SELECT * FROM stock_movements ORDER BY createdAt DESC")
    fun observeAllMovements(): Flow<List<StockMovementEntity>>

    @Query("SELECT * FROM stock_movements ORDER BY createdAt DESC")
    suspend fun getAllMovementsOnce(): List<StockMovementEntity>

    @Query("SELECT * FROM stock_movements WHERE itemId = :itemId ORDER BY createdAt DESC")
    fun observeMovementsByItem(itemId: String): Flow<List<StockMovementEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMovement(movement: StockMovementEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAllMovements(movements: List<StockMovementEntity>)

    @Query("SELECT * FROM stock_movements WHERE referenceOrderId = :orderId ORDER BY createdAt ASC")
    suspend fun getMovementsByOrder(orderId: String): List<StockMovementEntity>

    @Query("DELETE FROM stock_movements WHERE referenceOrderId = :orderId")
    suspend fun deleteMovementsByOrder(orderId: String)

    @Query("DELETE FROM stock_movements")
    suspend fun clearAllMovements()
}
