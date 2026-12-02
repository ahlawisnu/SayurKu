package com.sayurku.app.domain.usecase

import com.sayurku.app.data.entity.VegetableItemEntity
import com.sayurku.app.domain.model.DiscountType
import com.sayurku.app.domain.model.PricingMode

data class DraftOrderItemInput(
    val draftId: String,
    val item: VegetableItemEntity,
    val pricingMode: PricingMode,
    val quantity: Long,
    val customPrice: Long? = null
)

data class CalculatedOrderLine(
    val draftId: String,
    val itemId: String,
    val itemName: String,
    val photoUri: String?,
    val pricingMode: PricingMode,
    val quantity: Long,
    val unit: String,
    val bundleSize: Long,
    val baseUnitQuantity: Long,
    val unitPriceSnapshot: Long,
    val bundlePriceSnapshot: Long,
    val appliedPrice: Long,
    val subtotal: Long,
    val exceedsAvailableStock: Boolean,
    val availableStock: Long
)

data class OrderCalculationSummary(
    val lines: List<CalculatedOrderLine>,
    val subtotal: Long,
    val discountType: DiscountType,
    val discountInputValue: Long,
    val discountAmount: Long,
    val totalAmount: Long,
    val hasStockWarning: Boolean,
    val validationError: String?
)

class OrderCalculationUseCase {

    fun resolveBaseUnitQuantity(
        pricingMode: PricingMode,
        quantity: Long,
        bundleSize: Long
    ): Long {
        if (quantity <= 0L) return 0L
        return when (pricingMode) {
            PricingMode.BUNDLE -> {
                val safeBundleSize = if (bundleSize < 1L) 1L else bundleSize
                quantity * safeBundleSize
            }
            PricingMode.UNIT, PricingMode.CUSTOM -> quantity
        }
    }

    fun resolveAppliedPrice(
        item: VegetableItemEntity,
        pricingMode: PricingMode,
        customPrice: Long?
    ): Long {
        return when (pricingMode) {
            PricingMode.UNIT -> item.unitPrice.coerceAtLeast(0L)
            PricingMode.BUNDLE -> {
                if (item.bundlePrice > 0L) item.bundlePrice else item.unitPrice.coerceAtLeast(0L)
            }
            PricingMode.CUSTOM -> (customPrice ?: item.unitPrice).coerceAtLeast(0L)
        }
    }

    fun calculate(
        inputs: List<DraftOrderItemInput>,
        discountType: DiscountType,
        discountInputValue: Long
    ): OrderCalculationSummary {
        if (inputs.isEmpty()) {
            return OrderCalculationSummary(
                lines = emptyList(),
                subtotal = 0L,
                discountType = discountType,
                discountInputValue = discountInputValue.coerceAtLeast(0L),
                discountAmount = 0L,
                totalAmount = 0L,
                hasStockWarning = false,
                validationError = "Tambahkan minimal 1 barang ke pesanan."
            )
        }

        var runningSubtotal = 0L
        var anyStockWarning = false
        var errorMsg: String? = null

        val lines = inputs.map { input ->
            if (input.quantity <= 0L && errorMsg == null) {
                errorMsg = "Jumlah barang \"${input.item.name}\" harus lebih dari 0."
            }
            if (input.pricingMode == PricingMode.CUSTOM && (input.customPrice == null || input.customPrice < 0L) && errorMsg == null) {
                errorMsg = "Harga khusus untuk \"${input.item.name}\" tidak boleh negatif."
            }

            val safeQty = input.quantity.coerceAtLeast(0L)
            val safeBundleSize = input.item.bundleSize.coerceAtLeast(1L)
            val baseQty = resolveBaseUnitQuantity(
                pricingMode = input.pricingMode,
                quantity = safeQty,
                bundleSize = safeBundleSize
            )
            val appliedPrice = resolveAppliedPrice(
                item = input.item,
                pricingMode = input.pricingMode,
                customPrice = input.customPrice
            )
            val lineSubtotal = safeQty * appliedPrice
            runningSubtotal += lineSubtotal

            val exceedsStock = baseQty > input.item.availableStock
            if (exceedsStock) {
                anyStockWarning = true
            }

            CalculatedOrderLine(
                draftId = input.draftId,
                itemId = input.item.id,
                itemName = input.item.name,
                photoUri = input.item.photoUri,
                pricingMode = input.pricingMode,
                quantity = safeQty,
                unit = input.item.unit,
                bundleSize = safeBundleSize,
                baseUnitQuantity = baseQty,
                unitPriceSnapshot = input.item.unitPrice,
                bundlePriceSnapshot = input.item.bundlePrice,
                appliedPrice = appliedPrice,
                subtotal = lineSubtotal,
                exceedsAvailableStock = exceedsStock,
                availableStock = input.item.availableStock
            )
        }

        val cleanInput = discountInputValue.coerceAtLeast(0L)
        if (discountType == DiscountType.PERCENTAGE && cleanInput > 100L && errorMsg == null) {
            errorMsg = "Persentase diskon tidak boleh melebihi 100%."
        }
        if (discountType == DiscountType.NOMINAL && cleanInput > runningSubtotal && errorMsg == null) {
            errorMsg = "Diskon tidak boleh melebihi subtotal pesanan."
        }

        val rawDiscount = when (discountType) {
            DiscountType.NONE -> 0L
            DiscountType.NOMINAL -> cleanInput
            DiscountType.PERCENTAGE -> {
                val cappedPercent = cleanInput.coerceAtMost(100L)
                (runningSubtotal * cappedPercent) / 100L
            }
        }

        val finalDiscount = rawDiscount.coerceIn(0L, runningSubtotal)
        val totalPayment = (runningSubtotal - finalDiscount).coerceAtLeast(0L)

        return OrderCalculationSummary(
            lines = lines,
            subtotal = runningSubtotal,
            discountType = discountType,
            discountInputValue = cleanInput,
            discountAmount = finalDiscount,
            totalAmount = totalPayment,
            hasStockWarning = anyStockWarning,
            validationError = errorMsg
        )
    }
}
