package com.sayurku.app.data.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import com.sayurku.app.domain.model.PricingMode

@Entity(
    tableName = "order_items",
    foreignKeys = [
        ForeignKey(
            entity = OrderEntity::class,
            parentColumns = ["id"],
            childColumns = ["orderId"],
            onDelete = ForeignKey.CASCADE
        ),
        ForeignKey(
            entity = VegetableItemEntity::class,
            parentColumns = ["id"],
            childColumns = ["itemId"],
            onDelete = ForeignKey.RESTRICT
        )
    ],
    indices = [
        Index(value = ["orderId"]),
        Index(value = ["itemId"])
    ]
)
data class OrderItemEntity(
    @PrimaryKey
    val id: String,
    val orderId: String,
    val itemId: String,
    val itemNameSnapshot: String,
    val photoUriSnapshot: String? = null,
    val pricingMode: PricingMode,
    val quantity: Long,
    val unit: String,
    val bundleSizeSnapshot: Long = 1L,
    val baseUnitQuantity: Long,
    val appliedPrice: Long,
    val unitPriceSnapshot: Long,
    val bundlePriceSnapshot: Long,
    val subtotal: Long
)
