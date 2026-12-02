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
        // Deleting a vegetable must NOT be blocked by its order history.
        // `RESTRICT` used to raise
        //   FOREIGN KEY constraint failed (code 1811 SQLITE_CONSTRAINT_TRIGGER)
        // whenever an item that had ever been ordered was deleted.
        // Instead the link is nulled out; the order line keeps its own
        // `itemNameSnapshot` / price snapshots, so history stays readable.
        ForeignKey(
            entity = VegetableItemEntity::class,
            parentColumns = ["id"],
            childColumns = ["itemId"],
            onDelete = ForeignKey.SET_NULL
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
    /**
     * Null once the referenced vegetable has been deleted. Use
     * [itemNameSnapshot] and the price snapshots for display.
     */
    val itemId: String? = null,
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
