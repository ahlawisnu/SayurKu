package com.sayurku.app.data.entity

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.sayurku.app.domain.model.StockStatus

@Entity(tableName = "vegetable_items")
data class VegetableItemEntity(
    @PrimaryKey
    val id: String,
    val name: String,
    val category: String,
    val photoUri: String? = null,
    val initialStock: Long,
    val stockInTotal: Long,
    val stockReservedTotal: Long,
    val stockReturnedTotal: Long,
    val availableStock: Long,
    val unit: String,
    val costPrice: Long? = null,
    val unitPrice: Long,
    val bundlePrice: Long = 0L,
    val bundleSize: Long = 1L,
    val lowStockThreshold: Long = 10L,
    val notes: String = "",
    val createdAt: Long,
    val updatedAt: Long
) {
    fun computeAvailableStock(): Long {
        val raw = stockInTotal - stockReservedTotal + stockReturnedTotal
        return if (raw < 0L) 0L else raw
    }

    fun stockStatus(): StockStatus = when {
        availableStock <= 0L -> StockStatus.OUT_OF_STOCK
        availableStock <= lowStockThreshold -> StockStatus.LOW_STOCK
        else -> StockStatus.AVAILABLE
    }
}
