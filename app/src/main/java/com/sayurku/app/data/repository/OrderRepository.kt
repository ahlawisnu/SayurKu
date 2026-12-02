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
                    existingWithItems.items.filter { it.itemId != null }.groupBy { it.itemId!! }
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

    suspend fun updateOrderStatusAndPayment(
        orderId: String,
        newOrderStatus: OrderStatus,
        newPaymentStatus: PaymentStatus,
        newPaidAmountInput: Long
    ): Result<OrderEntity> = runCatching {
        database.withTransaction {
            val existingWithItems = orderDao.getOrderWithItemsById(orderId)
                ?: throw IllegalArgumentException("Pesanan tidak ditemukan.")
            val existingOrder = existingWithItems.order
            val now = System.currentTimeMillis()
            val shouldAllocateNow = newOrderStatus.allocatesStock()
            // Alokasi sebelumnya vs baru, agar stok tidak pernah dikurangi dua kali.
            val prevAllocatedByItem: Map<String, Long> =
                if (existingOrder.stockAllocated) {
                    existingWithItems.items.filter { it.itemId != null }.groupBy { it.itemId!! }
                        .mapValues { (_, list) -> list.sumOf { it.baseUnitQuantity } }
                } else {
                    emptyMap()
                }
            val nextAllocatedByItem: Map<String, Long> =
                if (shouldAllocateNow) {
                    existingWithItems.items.filter { it.itemId != null }.groupBy { it.itemId!! }
                        .mapValues { (_, list) -> list.sumOf { it.baseUnitQuantity } }
                } else {
                    emptyMap()
                }
            val affectedIds = (prevAllocatedByItem.keys + nextAllocatedByItem.keys).toSet()
            val isCancelled = newOrderStatus == OrderStatus.CANCELLED
            for (itemId in affectedIds) {
                val prevQty = prevAllocatedByItem[itemId] ?: 0L
                val nextQty = nextAllocatedByItem[itemId] ?: 0L
                val delta = nextQty - prevQty
                if (delta == 0L) continue
                val veg = vegetableDao.getItemById(itemId)
                    ?: throw IllegalArgumentException("Barang dengan ID $itemId tidak ditemukan.")
                if (delta > 0L) {
                    val newReserved = veg.stockReservedTotal + delta
                    val newAvailable = (veg.stockInTotal - newReserved + veg.stockReturnedTotal).coerceAtLeast(0L)
                    vegetableDao.updateItem(
                        veg.copy(
                            stockReservedTotal = newReserved,
                            availableStock = newAvailable,
                            updatedAt = now
                        )
                    )
                    stockMovementDao.insertMovement(
                        StockMovementEntity(
                            id = UUID.randomUUID().toString(),
                            itemId = veg.id,
                            itemNameSnapshot = veg.name,
                            unitSnapshot = veg.unit,
                            movementType = StockMovementType.ORDER_ALLOCATED,
                            deltaBaseUnit = -delta,
                            resultingAvailableStock = newAvailable,
                            referenceOrderId = existingOrder.id,
                            note = "Alokasi stok pesanan ${existingOrder.orderNumber} (${newOrderStatus.label})",
                            createdAt = now
                        )
                    )
                } else {
                    val releaseQty = -delta
                    val newReserved = (veg.stockReservedTotal - releaseQty).coerceAtLeast(0L)
                    val newReturned = if (isCancelled) veg.stockReturnedTotal + releaseQty else veg.stockReturnedTotal
                    val newAvailable = (veg.stockInTotal - newReserved + newReturned).coerceAtLeast(0L)
                    vegetableDao.updateItem(
                        veg.copy(
                            stockReservedTotal = newReserved,
                            stockReturnedTotal = newReturned,
                            availableStock = newAvailable,
                            updatedAt = now
                        )
                    )
                    stockMovementDao.insertMovement(
                        StockMovementEntity(
                            id = UUID.randomUUID().toString(),
                            itemId = veg.id,
                            itemNameSnapshot = veg.name,
                            unitSnapshot = veg.unit,
                            movementType = if (isCancelled) {
                                StockMovementType.ORDER_CANCELLED_RETURN
                            } else {
                                StockMovementType.ORDER_ADJUSTED_IN
                            },
                            deltaBaseUnit = releaseQty,
                            resultingAvailableStock = newAvailable,
                            referenceOrderId = existingOrder.id,
                            note = if (isCancelled) {
                                "Pengembalian stok pesanan dibatalkan (${existingOrder.orderNumber})"
                            } else {
                                "Pelepasan alokasi stok (${existingOrder.orderNumber})"
                            },
                            createdAt = now
                        )
                    )
                }
            }
            val safePaidAmount = when (newPaymentStatus) {
                PaymentStatus.UNPAID -> 0L
                PaymentStatus.PAID -> existingOrder.totalAmount
                PaymentStatus.PARTIALLY_PAID -> {
                    require(newPaidAmountInput >= 0L) { "Nominal pembayaran tidak boleh negatif." }
                    newPaidAmountInput.coerceAtMost(existingOrder.totalAmount)
                }
            }
            val remainingAmount = (existingOrder.totalAmount - safePaidAmount).coerceAtLeast(0L)
            val updatedOrder = existingOrder.copy(
                orderStatus = newOrderStatus,
                paymentStatus = newPaymentStatus,
                paidAmount = safePaidAmount,
                remainingAmount = remainingAmount,
                stockAllocated = shouldAllocateNow,
                updatedAt = now
            )
            orderDao.updateOrder(updatedOrder)
            updatedOrder
        }
    }

    suspend fun cancelOrder(orderId: String): Result<OrderEntity> {
        val existing = orderDao.getOrderById(orderId)
            ?: return Result.failure(IllegalArgumentException("Pesanan tidak ditemukan."))
        return updateOrderStatusAndPayment(
            orderId = orderId,
            newOrderStatus = OrderStatus.CANCELLED,
            newPaymentStatus = existing.paymentStatus,
            newPaidAmountInput = existing.paidAmount
        )
    }

    /**
     * Hard-deletes an order and removes it from history.
     *
     * Deleting history must not silently corrupt stock, so any allocation the
     * order still holds is handed back first:
     *  - reserved units go back to *available* without inflating
     *    `stockInTotal` (the goods never left the shop),
     *  - `stockReturnedTotal` may go negative, which is exactly what the
     *    available-stock formula needs to stay balanced,
     *  - the resulting `RETURN` audit entry is written *before* the movement
     *    log for this order is purged, and it survives because it carries no
     *    `referenceOrderId`.
     */
    suspend fun deleteOrder(orderId: String): Result<OrderEntity> = runCatching {
        database.withTransaction {
            val existingWithItems = orderDao.getOrderWithItemsById(orderId)
                ?: throw IllegalArgumentException("Pesanan tidak ditemukan.")
            val existingOrder = existingWithItems.order
            val shouldRelease = existingOrder.stockAllocated
                && existingOrder.orderStatus != OrderStatus.CANCELLED

            if (shouldRelease) {
                val now = System.currentTimeMillis()
                val releaseByItem: Map<String, Long> = existingWithItems.items
                    .filter { it.itemId != null }
                    .groupBy { it.itemId!! }
                    .mapValues { (_, list) -> list.sumOf { it.baseUnitQuantity } }

                for ((itemId, releaseQty) in releaseByItem) {
                    if (releaseQty <= 0L) continue
                    val veg = vegetableDao.getItemById(itemId) ?: continue
                    val newReserved = (veg.stockReservedTotal - releaseQty).coerceAtLeast(0L)
                    val newReturned = veg.stockReturnedTotal - releaseQty
                    val newAvailable =
                        (veg.stockInTotal - newReserved + newReturned).coerceAtLeast(0L)
                    vegetableDao.updateItem(
                        veg.copy(
                            stockReservedTotal = newReserved,
                            stockReturnedTotal = newReturned,
                            availableStock = newAvailable,
                            updatedAt = now
                        )
                    )
                    stockMovementDao.insertMovement(
                        StockMovementEntity(
                            id = UUID.randomUUID().toString(),
                            itemId = veg.id,
                            itemNameSnapshot = veg.name,
                            unitSnapshot = veg.unit,
                            movementType = StockMovementType.ORDER_CANCELLED_RETURN,
                            deltaBaseUnit = releaseQty,
                            resultingAvailableStock = newAvailable,
                            // Deliberately detached: the order row is about to be
                            // deleted, and this audit entry must outlive it.
                            referenceOrderId = null,
                            note = "Stok dikembalikan karena riwayat pesanan " +
                                "${existingOrder.orderNumber} dihapus",
                            createdAt = now
                        )
                    )
                }
            }

            // Purge the order together with its own audit trail. Order items are
            // removed by the ON DELETE CASCADE on order_items.
            stockMovementDao.deleteMovementsByOrder(orderId)
            orderDao.deleteOrderById(orderId)

            existingOrder
        }
    }

    /**
     * Rebuilds a [DraftOrderItemInput] list so a cancelled (or any) order can be
     * edited, or cloned into a fresh one. Vegetables that no longer exist are
     * skipped.
     */
    suspend fun buildDraftsForOrder(orderId: String): List<DraftOrderItemInput> {
        val owi = orderDao.getOrderWithItemsById(orderId) ?: return emptyList()
        return owi.items.mapNotNull { line ->
            val itemId = line.itemId ?: return@mapNotNull null
            val veg = vegetableDao.getItemById(itemId) ?: return@mapNotNull null
            DraftOrderItemInput(
                draftId = UUID.randomUUID().toString(),
                item = veg,
                pricingMode = line.pricingMode,
                quantity = line.quantity,
                customPrice = line.appliedPrice
            )
        }
    }

    private fun generateOrderNumber(millis: Long): String {
        val datePart = SimpleDateFormat("yyMMdd", Locale("id", "ID")).format(Date(millis))
        val suffix = UUID.randomUUID().toString().take(4).uppercase(Locale.ROOT)
        return "INV-$datePart-$suffix"
    }
}
