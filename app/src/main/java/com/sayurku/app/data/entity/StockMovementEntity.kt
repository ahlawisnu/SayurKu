package com.sayurku.app.data.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import com.sayurku.app.domain.model.StockMovementType

@Entity(
    tableName = "stock_movements",
    indices = [
        Index(value = ["itemId"]),
        Index(value = ["referenceOrderId"]),
        Index(value = ["createdAt"])
    ]
)
data class StockMovementEntity(
    @PrimaryKey
    val id: String,
    val itemId: String,
    val itemNameSnapshot: String,
    val unitSnapshot: String,
    val movementType: StockMovementType,
    val deltaBaseUnit: Long,
    val resultingAvailableStock: Long,
    val referenceOrderId: String? = null,
    val note: String = "",
    val createdAt: Long
)
