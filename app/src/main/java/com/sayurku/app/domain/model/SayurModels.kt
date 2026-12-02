package com.sayurku.app.domain.model

enum class PricingMode(val label: String) {
    UNIT("Harga Satuan"),
    BUNDLE("Harga per Paket"),
    CUSTOM("Harga Khusus")
}

enum class DiscountType(val label: String) {
    NONE("Tanpa Diskon"),
    NOMINAL("Diskon Nominal (Rp)"),
    PERCENTAGE("Diskon Persentase (%)")
}

enum class OrderStatus(val label: String) {
    DRAFT("Draft"),
    PENDING_CONFIRMATION("Menunggu Konfirmasi"),
    CONFIRMED("Dikonfirmasi"),
    PREPARING("Sedang Disiapkan"),
    READY_FOR_PICKUP("Siap Diambil"),
    COMPLETED("Selesai"),
    CANCELLED("Dibatalkan");

    fun allocatesStock(): Boolean = when (this) {
        DRAFT, PENDING_CONFIRMATION, CANCELLED -> false
        CONFIRMED, PREPARING, READY_FOR_PICKUP, COMPLETED -> true
    }
}

enum class PaymentStatus(val label: String) {
    UNPAID("Belum Dibayar"),
    PARTIALLY_PAID("Dibayar Sebagian"),
    PAID("Lunas")
}

enum class StockStatus(val label: String) {
    AVAILABLE("Tersedia"),
    LOW_STOCK("Stok Menipis"),
    OUT_OF_STOCK("Habis")
}

enum class StockMovementType(val label: String) {
    INITIAL_STOCK("Stok Awal"),
    STOCK_IN("Tambah Stok"),
    STOCK_OUT_MANUAL("Kurangi Stok"),
    ORDER_ALLOCATED("Dialokasikan Pesanan"),
    ORDER_ADJUSTED_IN("Penyesuaian Tambah (Pesanan)"),
    ORDER_ADJUSTED_OUT("Penyesuaian Kurang (Pesanan)"),
    ORDER_CANCELLED_RETURN("Dikembalikan (Pesanan Batal)"),
    RESTORE_ADJUSTMENT("Penyesuaian Restore")
}

object DefaultUnits {
    val list = listOf(
        "kg",
        "g",
        "ikat",
        "buah",
        "bungkus",
        "paket",
        "karung",
        "pcs"
    )
}

object SampleVegetables {
    data class SeedItem(
        val name: String,
        val category: String,
        val unit: String,
        val initialStock: Long,
        val unitPrice: Long,
        val bundlePrice: Long,
        val bundleSize: Long,
        val lowStockThreshold: Long = 10L
    )

    val items = listOf(
        SeedItem("Bayam", "Sayuran Daun", "ikat", 100L, 3_000L, 10_000L, 4L, 15L),
        SeedItem("Kangkung", "Sayuran Daun", "ikat", 80L, 2_500L, 9_000L, 4L, 15L),
        SeedItem("Wortel", "Umbi & Akar", "kg", 60L, 12_000L, 55_000L, 5L, 10L),
        SeedItem("Kentang", "Umbi & Akar", "kg", 75L, 14_000L, 65_000L, 5L, 10L),
        SeedItem("Tomat", "Sayuran Buah", "kg", 50L, 10_000L, 45_000L, 5L, 10L),
        SeedItem("Cabai", "Bumbu & Rempah", "kg", 30L, 35_000L, 165_000L, 5L, 5L),
        SeedItem("Bawang Merah", "Bumbu & Rempah", "kg", 45L, 32_000L, 150_000L, 5L, 8L),
        SeedItem("Bawang Putih", "Bumbu & Rempah", "kg", 40L, 38_000L, 180_000L, 5L, 8L),
        SeedItem("Sawi", "Sayuran Daun", "ikat", 70L, 3_500L, 12_000L, 4L, 12L)
    )
}
