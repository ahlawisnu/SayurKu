package com.sayurku.app.domain.model

import com.sayurku.app.data.dao.OrderWithItems

enum class ReceiptImageFormat(val extension: String, val mimeType: String, val label: String) {
    PNG("png", "image/png", "PNG"),
    JPG("jpg", "image/jpeg", "JPG")
}

enum class ReceiptPaperSize(val widthPx: Int, val label: String) {
    MM_58(576, "Struk 58mm"),
    MM_80(832, "Struk 80mm"),
    FULL_HD(1080, "Resolusi Tinggi (1080px)")
}

data class StoreProfileSnapshot(
    val storeName: String = "SAYURKU",
    val tagline: String = "TOKO SAYUR SEGAR",
    val address: String = "",
    val whatsapp: String = "",
    val logoUri: String? = null,
    val thankYouMessage: String = "Terima kasih telah berbelanja!",
    val dateFormatPattern: String = "dd/MM/yyyy HH:mm"
)

data class ReceiptItemLine(
    val name: String,
    val quantityText: String,
    val priceText: String,
    val subtotalText: String
)

data class ReceiptData(
    val orderId: String,
    val orderNumber: String,
    val dateText: String,
    val customerName: String,
    val customerWhatsapp: String,
    val storeProfile: StoreProfileSnapshot,
    val items: List<ReceiptItemLine>,
    val subtotal: Long,
    val discountAmount: Long,
    val totalAmount: Long,
    val paidAmount: Long,
    val remainingAmount: Long,
    val paymentStatusLabel: String,
    val orderStatusLabel: String,
    val notes: String
) {
    companion object {
        fun fromOrderWithItems(
            orderWithItems: OrderWithItems,
            storeProfile: StoreProfileSnapshot,
            formatter: (Long) -> String,
            dateFormatter: (Long) -> String
        ): ReceiptData {
            val order = orderWithItems.order
            val lines = orderWithItems.items.map { item ->
                val qtyLabel = when (item.pricingMode) {
                    PricingMode.BUNDLE -> "${item.quantity} paket (${item.baseUnitQuantity} ${item.unit})"
                    PricingMode.UNIT, PricingMode.CUSTOM -> "${item.quantity} ${item.unit}"
                }
                val unitLabel = when (item.pricingMode) {
                    PricingMode.BUNDLE -> "${formatter(item.appliedPrice)}/paket"
                    PricingMode.UNIT -> "${formatter(item.appliedPrice)}/${item.unit}"
                    PricingMode.CUSTOM -> "${formatter(item.appliedPrice)} (khusus)"
                }
                ReceiptItemLine(
                    name = item.itemNameSnapshot,
                    quantityText = qtyLabel,
                    priceText = unitLabel,
                    subtotalText = formatter(item.subtotal)
                )
            }

            return ReceiptData(
                orderId = order.id,
                orderNumber = order.orderNumber,
                dateText = dateFormatter(order.orderDateMillis),
                customerName = order.customerName,
                customerWhatsapp = order.customerWhatsapp,
                storeProfile = storeProfile,
                items = lines,
                subtotal = order.subtotal,
                discountAmount = order.discountAmount,
                totalAmount = order.totalAmount,
                paidAmount = order.paidAmount,
                remainingAmount = order.remainingAmount,
                paymentStatusLabel = order.paymentStatus.label,
                orderStatusLabel = order.orderStatus.label,
                notes = order.notes
            )
        }
    }
}
