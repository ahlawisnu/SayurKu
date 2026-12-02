package com.sayurku.app.data.database

import androidx.room.TypeConverter
import com.sayurku.app.domain.model.DiscountType
import com.sayurku.app.domain.model.OrderStatus
import com.sayurku.app.domain.model.PaymentStatus
import com.sayurku.app.domain.model.PricingMode
import com.sayurku.app.domain.model.StockMovementType

class SayurConverters {
    @TypeConverter
    fun fromPricingMode(value: PricingMode): String = value.name

    @TypeConverter
    fun toPricingMode(value: String): PricingMode =
        runCatching { PricingMode.valueOf(value) }.getOrDefault(PricingMode.UNIT)

    @TypeConverter
    fun fromDiscountType(value: DiscountType): String = value.name

    @TypeConverter
    fun toDiscountType(value: String): DiscountType =
        runCatching { DiscountType.valueOf(value) }.getOrDefault(DiscountType.NONE)

    @TypeConverter
    fun fromOrderStatus(value: OrderStatus): String = value.name

    @TypeConverter
    fun toOrderStatus(value: String): OrderStatus =
        runCatching { OrderStatus.valueOf(value) }.getOrDefault(OrderStatus.DRAFT)

    @TypeConverter
    fun fromPaymentStatus(value: PaymentStatus): String = value.name

    @TypeConverter
    fun toPaymentStatus(value: String): PaymentStatus =
        runCatching { PaymentStatus.valueOf(value) }.getOrDefault(PaymentStatus.UNPAID)

    @TypeConverter
    fun fromStockMovementType(value: StockMovementType): String = value.name

    @TypeConverter
    fun toStockMovementType(value: String): StockMovementType =
        runCatching { StockMovementType.valueOf(value) }.getOrDefault(StockMovementType.STOCK_IN)
}
