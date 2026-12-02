package com.sayurku.app.domain.model

import com.sayurku.app.data.entity.OrderEntity
import com.sayurku.app.data.entity.OrderItemEntity
import com.sayurku.app.data.entity.StockMovementEntity
import com.sayurku.app.data.entity.VegetableItemEntity

enum class BackupFileFormat(val extension: String, val mimeType: String, val label: String) {
    ZIP("zip", "application/zip", "ZIP (Terarsip + JSON)"),
    JSON("json", "application/json", "JSON (Teks Terstruktur)")
}

data class StoreSettingsBackup(
    val storeName: String = "SAYURKU",
    val tagline: String = "TOKO SAYUR SEGAR",
    val address: String = "",
    val whatsapp: String = "",
    val logoUri: String? = null,
    val currencyCode: String = "IDR",
    val dateFormatPattern: String = "dd/MM/yyyy HH:mm",
    val receiptPaperSize: ReceiptPaperSize = ReceiptPaperSize.FULL_HD,
    val receiptImageQuality: Int = 95,
    val darkThemeEnabled: Boolean? = null,
    val autoBackupEnabled: Boolean = false,
    val thankYouMessage: String = "Terima kasih telah berbelanja!"
)

data class SayurBackupPayload(
    val appPackage: String = "com.sayurku.app",
    val backupVersion: Int = 1,
    val databaseVersion: Int = 1,
    val exportedAtMillis: Long,
    val storeSettings: StoreSettingsBackup,
    val items: List<VegetableItemEntity>,
    val orders: List<OrderEntity>,
    val orderItems: List<OrderItemEntity>,
    val stockMovements: List<StockMovementEntity>
)

data class BackupValidationResult(
    val isValid: Boolean,
    val payload: SayurBackupPayload? = null,
    val errorMessage: String? = null,
    val summaryText: String = ""
)
