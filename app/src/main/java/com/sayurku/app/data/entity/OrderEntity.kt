package com.sayurku.app.data.entity

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.sayurku.app.domain.model.DiscountType
import com.sayurku.app.domain.model.OrderStatus
import com.sayurku.app.domain.model.PaymentStatus

@Entity(tableName = "orders")
data class OrderEntity(
    @PrimaryKey
    val id: String,
    val orderNumber: String,
    val customerName: String,
    val customerWhatsapp: String = "",
    val orderDateMillis: Long,
    val subtotal: Long,
    val discountType: DiscountType = DiscountType.NONE,
    val discountInputValue: Long = 0L,
    val discountAmount: Long = 0L,
    val totalAmount: Long,
    val paidAmount: Long = 0L,
    val remainingAmount: Long = 0L,
    val paymentStatus: PaymentStatus = PaymentStatus.UNPAID,
    val orderStatus: OrderStatus = OrderStatus.DRAFT,
    val stockAllocated: Boolean = false,
    val notes: String = "",
    val createdAt: Long,
    val updatedAt: Long
)
