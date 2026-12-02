package com.sayurku.app.data.repository

import androidx.room.withTransaction
import com.sayurku.app.data.dao.OrderWithItems
import com.sayurku.app.data.database.SayurDatabase
import com.sayurku.app.data.entity.OrderEntity
import com.sayurku.app.data.entity.OrderItemEntity
import com.sayurku.app.data.entity.StockMovementEntity
import com.sayurku.app.domain.model.DiscountType
import com.sayurku.app.domain.model.OrderStatus
import com.sayurku.app.domain.model.PaymentStatus
import com.sayurku.app.domain.model.StockMovementType
import com.sayurku.app.domain.usecase.DraftOrderItemInput
import com.sayurku.app.domain.usecase.OrderCalculationUseCase
import kotlinx.coroutines.flow.Flow
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

class OrderRepository(
    private val database: SayurDatabase,
    private val calculationUseCase: OrderCalculationUseCase = OrderCalculationUseCase()
) {
    private val orderDao = database.orderDao()
    private val vegetableDao = database.vegetableDao()
    private val stockMovementDao = database.stockMovementDao()

    fun observeAllOrdersWithItems(): Flow<List<OrderWithItems>> =
        orderDao.observeAllOrdersWithItems()

    fun observeOrderWithItemsById(orderId: String): Flow<OrderWithItems?> =
        orderDao.observeOrderWithItemsById(orderId)

    suspend fun getOrderWithItemsById(orderId: String): OrderWithItems? =
        orderDao.getOrderWithItemsById(orderId)

    suspend fun saveOrder(
        existingOrderId: String?,
        customerName: String,
        customerWhatsapp: String,
        orderDateMillis: Long,
        inputs: List<DraftOrderItemInput>,
        discountType: DiscountType,
        discountInputValue: Long,
        orderStatus: OrderStatus,
        paymentStatus: PaymentStatus,
        paidAmountInput: Long,
        notes: String,
        allowExceedStock: Boolean = false
    ): Result<OrderEntity> = runCatching {
        val cleanCustomer = customerName.trim().ifEmpty { "Pelanggan Umum" }
        require(inputs.isNotEmpty()) { "Pesanan harus memiliki minimal 1 barang." }

        val summary = calculationUseCase.calculate(
            inputs = inputs,
            discountType = discountType,
            discountInputValue = discountInputValue
        )
        summary.validationError?.let { throw IllegalArgumentException(it) }

        val safePaidAmount = when (paymentStatus) {
            PaymentStatus.UNPAID -> 0L
            PaymentStatus.PAID -> summary.totalAmount
            PaymentStatus.PARTIALLY_PAID -> {
                require(paidAmountInput >= 0L) { "Jumlah pembayaran tidak boleh negatif." }
                paidAmountInput.coerceAtMost(summary.totalAmount)
            }
        }
        val remainingAmount = (summary.totalAmount - safePaidAmount).coerceAtLeast(0L)
        val shouldAllocateStock = orderStatus.allocatesStock()

        database.withTransaction {
            val now = System.currentTimeMillis()
            val existingWithItems = existingOrderId?.let { orderDao.getOrderWithItemsById(it) }
            val existingOrder = existingWithItems?.order

            // Hitung alokasi sebelumnya per item jika pesanan ini sebelumnya sudah mengalokasikan stok
            val previousAllocationByItem: Map<String, Long> =
                if (existingOrder?.stockAllocated == true) {
                    existingWithItems.items.groupBy { it.itemId }
                        .mapValues { (_, list) -> list.sumOf { it.baseUnitQuantity } }
                } else {
                    emptyMap()
                }

            val newAllocationByItem: Map<String, Long> =
                if (shouldAllocateStock) {
                    summary.lines.groupBy { it.itemId }
                        .mapValues { (_, list) -> list.sumOf { it.baseUnitQuantity } }
                } else {
                    emptyMap()
                }

            val allAffectedItemIds = (previousAllocationByItem.keys + newAllocationByItem.keys).toSet()

            for (itemId in allAffectedItemIds) {
                val prevQty = previousAllocationByItem[itemId] ?: 0L
                val nextQty = newAllocationByItem[itemId] ?: 0L
                val allocationDelta = nextQty - prevQty // positif = kurangi stok tersedia lagi, negatif = kembalikan stok

                if (allocationDelta == 0L) continue

                val item = vegetableDao.getItemById(itemId)
                    ?: throw IllegalArgumentException("Barang dengan ID $itemId tidak ditemukan.")

                if (allocationDelta > 0L) {
                    if (!allowExceedStock && item.availableStock < allocationDelta) {
                        throw IllegalArgumentException(
                            "Stok ${item.name} tersisa ${item.availableStock} ${item.unit}, tidak cukup untuk alokasi $allocationDelta ${item.unit}."
                        )
                    }
                    val newReserved = item.stockReservedTotal + allocationDelta
                    val newAvailable = (item.stockInTotal - newReserved + item.stockReturnedTotal).coerceAtLeast(0L)
                    vegetableDao.updateItem(
                        item.copy(
                            stockReservedTotal = newReserved,
                            availableStock = newAvailable,
                            updatedAt = now
                        )
                    )
                    stockMovementDao.insertMovement(
                        StockMovementEntity(
                            id = UUID.randomUUID().toString(),
                            itemId = item.id,
                            itemNameSnapshot = item.name,
                            unitSnapshot = item.unit,
                            movementType = if (prevQty == 0L) StockMovementType.ORDER_ALLOCATED else StockMovementType.ORDER_ADJUSTED_OUT,
                            deltaBaseUnit = -allocationDelta,
                            resultingAvailableStock = newAvailable,
                            referenceOrderId = existingOrder?.id,
                            note = "Alokasi pesanan ${existingOrder?.orderNumber ?: cleanCustomer}",
                            createdAt = now
                        )
                    )
                } else {
                    val releaseQty = -allocationDelta
                    val newReserved = (item.stockReservedTotal - releaseQty).coerceAtLeast(0L)
                    val newReturned = if (orderStatus == OrderStatus.CANCELLED) {
                        item.stockReturnedTotal + releaseQty
                    } else {
                        item.stockReturnedTotal
                    }
                    val newAvailable = (item.stockInTotal - newReserved + newReturned).coerceAtLeast(0L)
                    vegetableDao.updateItem(
                        item.copy(
                            stockReservedTotal = newReserved,
                            stockReturnedTotal = newReturned,
                            availableStock = newAvailable,
                            updatedAt = now
                        )
                    )
                    stockMovementDao.insertMovement(
                        StockMovementEntity(
                            id = UUID.randomUUID().toString(),
                            itemId = item.id,
                            itemNameSnapshot = item.name,
                            unitSnapshot = item.unit,
                            movementType = if (orderStatus == OrderStatus.CANCELLED) {
                                StockMovementType.ORDER_CANCELLED_RETURN
                            } else {
                                StockMovementType.ORDER_ADJUSTED_IN
                            },
                            deltaBaseUnit = releaseQty,
                            resultingAvailableStock = newAvailable,
                            referenceOrderId = existingOrder?.id,
                            note = if (orderStatus == OrderStatus.CANCELLED) {
                                "Pengembalian stok pesanan dibatalkan"
                            } else {
                                "Penyesuaian pengurangan jumlah pesanan"
                            },
                            createdAt = now
                        )
                    )
                }
            }

            val orderId = existingOrder?.id ?: UUID.randomUUID().toString()
            val orderNumber = existingOrder?.orderNumber ?: generateOrderNumber(now)
            val createdAt = existingOrder?.createdAt ?: now

            val orderEntity = OrderEntity(
                id = orderId,
                orderNumber = orderNumber,
                customerName = cleanCustomer,
                customerWhatsapp = customerWhatsapp.trim(),
                orderDateMillis = orderDateMillis,
                subtotal = summary.subtotal,
                discountType = discountType,
                discountInputValue = summary.discountInputValue,
                discountAmount = summary.discountAmount,
                totalAmount = summary.totalAmount,
                paidAmount = safePaidAmount,
                remainingAmount = remainingAmount,
                paymentStatus = paymentStatus,
                orderStatus = orderStatus,
                stockAllocated = shouldAllocateStock,
                notes = notes.trim(),
                createdAt = createdAt,
                updatedAt = now
            )

            val orderItemEntities = summary.lines.map { line ->
                OrderItemEntity(
                    id = UUID.randomUUID().toString(),
                    orderId = orderId,
                    itemId = line.itemId,
                    itemNameSnapshot = line.itemName,
                    photoUriSnapshot = line.photoUri,
                    pricingMode = line.pricingMode,
                    quantity = line.quantity,
                    unit = line.unit,
                    bundleSizeSnapshot = line.bundleSize,
                    baseUnitQuantity = line.baseUnitQuantity,
                    appliedPrice = line.appliedPrice,
                    unitPriceSnapshot = line.unitPriceSnapshot,
                    bundlePriceSnapshot = line.bundlePriceSnapshot,
                    subtotal = line.subtotal
                )
            }

            orderDao.upsertOrder(orderEntity)
            orderDao.deleteOrderItemsByOrderId(orderId)
            orderDao.upsertOrderItems(orderItemEntities)
            orderEntity
        }
    }

    private fun generateOrderNumber(millis: Long): String {
        val datePart = SimpleDateFormat("yyMMdd", Locale("id", "ID")).format(Date(millis))
        val suffix = UUID.randomUUID().toString().take(4).uppercase(Locale.ROOT)
        return "INV-$datePart-$suffix"
    }
}
