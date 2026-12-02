package com.sayurku.app.data.backup

import android.content.Context
import android.net.Uri
import androidx.room.withTransaction
import com.sayurku.app.data.database.SayurDatabase
import com.sayurku.app.data.entity.OrderEntity
import com.sayurku.app.data.entity.OrderItemEntity
import com.sayurku.app.data.entity.StockMovementEntity
import com.sayurku.app.data.entity.VegetableItemEntity
import com.sayurku.app.domain.model.BackupFileFormat
import com.sayurku.app.domain.model.BackupValidationResult
import com.sayurku.app.domain.model.DiscountType
import com.sayurku.app.domain.model.OrderStatus
import com.sayurku.app.domain.model.PaymentStatus
import com.sayurku.app.domain.model.PricingMode
import com.sayurku.app.domain.model.ReceiptPaperSize
import com.sayurku.app.domain.model.SayurBackupPayload
import com.sayurku.app.domain.model.StockMovementType
import com.sayurku.app.domain.model.StoreSettingsBackup
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedReader
import java.io.ByteArrayOutputStream
import java.io.InputStreamReader
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

class BackupRestoreManager(
    private val context: Context,
    private val database: SayurDatabase
) {
    suspend fun buildBackupPayload(storeSettings: StoreSettingsBackup): SayurBackupPayload =
        withContext(Dispatchers.IO) {
            val items = database.vegetableDao().getAllItemsOnce()
            val ordersWithItems = database.orderDao().getAllOrdersWithItemsOnce()
            val orders = ordersWithItems.map { it.order }
            val orderItems = ordersWithItems.flatMap { it.items }
            val movements = database.stockMovementDao().getAllMovementsOnce()

            SayurBackupPayload(
                appPackage = context.packageName,
                backupVersion = 1,
                databaseVersion = SayurDatabase.SCHEMA_VERSION,
                exportedAtMillis = System.currentTimeMillis(),
                storeSettings = storeSettings,
                items = items,
                orders = orders,
                orderItems = orderItems,
                stockMovements = movements
            )
        }

    suspend fun exportBackupToUri(
        targetUri: Uri,
        format: BackupFileFormat,
        storeSettings: StoreSettingsBackup
    ): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val payload = buildBackupPayload(storeSettings)
            val jsonText = serializePayloadToJson(payload)

            val outputBytes: ByteArray = when (format) {
                BackupFileFormat.JSON -> jsonText.toByteArray(Charsets.UTF_8)
                BackupFileFormat.ZIP -> {
                    val baos = ByteArrayOutputStream()
                    ZipOutputStream(baos).use { zos ->
                        zos.putNextEntry(ZipEntry("sayurku_backup.json"))
                        zos.write(jsonText.toByteArray(Charsets.UTF_8))
                        zos.closeEntry()

                        val metaJson = JSONObject().apply {
                            put("appPackage", payload.appPackage)
                            put("backupVersion", payload.backupVersion)
                            put("databaseVersion", payload.databaseVersion)
                            put("exportedAtMillis", payload.exportedAtMillis)
                        }
                        zos.putNextEntry(ZipEntry("metadata.json"))
                        zos.write(metaJson.toString(2).toByteArray(Charsets.UTF_8))
                        zos.closeEntry()
                    }
                    baos.toByteArray()
                }
            }

            context.contentResolver.openOutputStream(targetUri, "wt")?.use { out ->
                out.write(outputBytes)
                out.flush()
            } ?: throw IllegalStateException("Tidak dapat membuka lokasi penyimpanan file backup.")
        }
    }

    suspend fun validateBackupUri(sourceUri: Uri): BackupValidationResult =
        withContext(Dispatchers.IO) {
            runCatching {
                val rawBytes = context.contentResolver.openInputStream(sourceUri)?.use { input ->
                    input.readBytes()
                } ?: return@runCatching BackupValidationResult(
                    isValid = false,
                    errorMessage = "File backup tidak dapat dibaca."
                )

                if (rawBytes.isEmpty()) {
                    return@runCatching BackupValidationResult(
                        isValid = false,
                        errorMessage = "File backup kosong."
                    )
                }

                val jsonContent = extractJsonFromBytes(rawBytes)
                    ?: return@runCatching BackupValidationResult(
                        isValid = false,
                        errorMessage = "Format file tidak valid. Pilih file backup JSON atau ZIP SayurKu."
                    )

                val payload = parseJsonToPayload(jsonContent)
                if (payload.appPackage != "com.sayurku.app" && payload.appPackage != context.packageName) {
                    return@runCatching BackupValidationResult(
                        isValid = false,
                        errorMessage = "File backup bukan berasal dari aplikasi SayurKu."
                    )
                }

                if (payload.databaseVersion > SayurDatabase.SCHEMA_VERSION) {
                    return@runCatching BackupValidationResult(
                        isValid = false,
                        errorMessage = "Versi database backup (v${payload.databaseVersion}) lebih baru dari versi aplikasi saat ini (v${SayurDatabase.SCHEMA_VERSION})."
                    )
                }

                val summary = "${payload.items.size} barang • ${payload.orders.size} pesanan • ${payload.stockMovements.size} riwayat stok"
                BackupValidationResult(
                    isValid = true,
                    payload = payload,
                    summaryText = summary
                )
            }.getOrElse { err ->
                BackupValidationResult(
                    isValid = false,
                    errorMessage = err.message ?: "Gagal memvalidasi file backup."
                )
            }
        }

    suspend fun restoreFromValidatedPayload(
        payload: SayurBackupPayload,
        onRestoreStoreSettings: suspend (StoreSettingsBackup) -> Unit
    ): Result<Unit> = runCatching {
        if (payload.databaseVersion > SayurDatabase.SCHEMA_VERSION) {
            throw IllegalArgumentException("Versi database tidak kompatibel.")
        }

        // Deduplikasi berdasarkan ID unik sebelum menulis ke database
        val uniqueItems = payload.items.associateBy { it.id }.values.toList()
        val uniqueOrders = payload.orders.associateBy { it.id }.values.toList()
        val validOrderIds = uniqueOrders.map { it.id }.toSet()
        val validItemIds = uniqueItems.map { it.id }.toSet()

        val uniqueOrderItems = payload.orderItems
            .associateBy { it.id }
            .values
            .filter { it.orderId in validOrderIds && it.itemId in validItemIds }

        val uniqueMovements = payload.stockMovements
            .associateBy { it.id }
            .values
            .filter { it.itemId in validItemIds }

        // Semua perubahan database dilakukan di dalam satu transaksi;
        // jika terjadi kegagalan, transaksi otomatis di-rollback sehingga data lama aman.
        database.withTransaction {
            database.stockMovementDao().clearAllMovements()
            database.orderDao().clearAllOrderItems()
            database.orderDao().clearAllOrders()
            database.vegetableDao().clearAllItems()

            if (uniqueItems.isNotEmpty()) {
                database.vegetableDao().upsertAllItems(uniqueItems)
            }
            if (uniqueOrders.isNotEmpty()) {
                uniqueOrders.forEach { order ->
                    database.orderDao().upsertOrder(order)
                }
            }
            if (uniqueOrderItems.isNotEmpty()) {
                database.orderDao().upsertOrderItems(uniqueOrderItems)
            }
            if (uniqueMovements.isNotEmpty()) {
                database.stockMovementDao().insertAllMovements(uniqueMovements)
            }
        }

        onRestoreStoreSettings(payload.storeSettings)
    }

    private fun extractJsonFromBytes(bytes: ByteArray): String? {
        // Cek header ZIP ('PK' = 0x50, 0x4B)
        if (bytes.size >= 4 && bytes[0] == 0x50.toByte() && bytes[1] == 0x4B.toByte()) {
            ZipInputStream(bytes.inputStream()).use { zis ->
                var entry = zis.nextEntry
                while (entry != null) {
                    if (!entry.isDirectory && entry.name.endsWith(".json", ignoreCase = true) &&
                        !entry.name.equals("metadata.json", ignoreCase = true)
                    ) {
                        return BufferedReader(InputStreamReader(zis, Charsets.UTF_8)).readText()
                    }
                    entry = zis.nextEntry
                }
            }
            return null
        }

        val text = bytes.toString(Charsets.UTF_8).trim()
        return if (text.startsWith("{")) text else null
    }

    private fun serializePayloadToJson(payload: SayurBackupPayload): String {
        val root = JSONObject().apply {
            put("appPackage", payload.appPackage)
            put("backupVersion", payload.backupVersion)
            put("databaseVersion", payload.databaseVersion)
            put("exportedAtMillis", payload.exportedAtMillis)

            put("storeSettings", JSONObject().apply {
                put("storeName", payload.storeSettings.storeName)
                put("tagline", payload.storeSettings.tagline)
                put("address", payload.storeSettings.address)
                put("whatsapp", payload.storeSettings.whatsapp)
                put("logoUri", payload.storeSettings.logoUri ?: JSONObject.NULL)
                put("currencyCode", payload.storeSettings.currencyCode)
                put("dateFormatPattern", payload.storeSettings.dateFormatPattern)
                put("receiptPaperSize", payload.storeSettings.receiptPaperSize.name)
                put("receiptImageQuality", payload.storeSettings.receiptImageQuality)
                put("darkThemeEnabled", payload.storeSettings.darkThemeEnabled ?: JSONObject.NULL)
                put("autoBackupEnabled", payload.storeSettings.autoBackupEnabled)
                put("thankYouMessage", payload.storeSettings.thankYouMessage)
            })

            put("items", JSONArray().apply {
                payload.items.forEach { item ->
                    put(JSONObject().apply {
                        put("id", item.id)
                        put("name", item.name)
                        put("category", item.category)
                        put("photoUri", item.photoUri ?: JSONObject.NULL)
                        put("initialStock", item.initialStock)
                        put("stockInTotal", item.stockInTotal)
                        put("stockReservedTotal", item.stockReservedTotal)
                        put("stockReturnedTotal", item.stockReturnedTotal)
                        put("availableStock", item.availableStock)
                        put("unit", item.unit)
                        put("costPrice", item.costPrice ?: JSONObject.NULL)
                        put("unitPrice", item.unitPrice)
                        put("bundlePrice", item.bundlePrice)
                        put("bundleSize", item.bundleSize)
                        put("lowStockThreshold", item.lowStockThreshold)
                        put("notes", item.notes)
                        put("createdAt", item.createdAt)
                        put("updatedAt", item.updatedAt)
                    })
                }
            })

            put("orders", JSONArray().apply {
                payload.orders.forEach { order ->
                    put(JSONObject().apply {
                        put("id", order.id)
                        put("orderNumber", order.orderNumber)
                        put("customerName", order.customerName)
                        put("customerWhatsapp", order.customerWhatsapp)
                        put("orderDateMillis", order.orderDateMillis)
                        put("subtotal", order.subtotal)
                        put("discountType", order.discountType.name)
                        put("discountInputValue", order.discountInputValue)
                        put("discountAmount", order.discountAmount)
                        put("totalAmount", order.totalAmount)
                        put("paidAmount", order.paidAmount)
                        put("remainingAmount", order.remainingAmount)
                        put("paymentStatus", order.paymentStatus.name)
                        put("orderStatus", order.orderStatus.name)
                        put("stockAllocated", order.stockAllocated)
                        put("notes", order.notes)
                        put("createdAt", order.createdAt)
                        put("updatedAt", order.updatedAt)
                    })
                }
            })

            put("orderItems", JSONArray().apply {
                payload.orderItems.forEach { oi ->
                    put(JSONObject().apply {
                        put("id", oi.id)
                        put("orderId", oi.orderId)
                        put("itemId", oi.itemId)
                        put("itemNameSnapshot", oi.itemNameSnapshot)
                        put("photoUriSnapshot", oi.photoUriSnapshot ?: JSONObject.NULL)
                        put("pricingMode", oi.pricingMode.name)
                        put("quantity", oi.quantity)
                        put("unit", oi.unit)
                        put("bundleSizeSnapshot", oi.bundleSizeSnapshot)
                        put("baseUnitQuantity", oi.baseUnitQuantity)
                        put("appliedPrice", oi.appliedPrice)
                        put("unitPriceSnapshot", oi.unitPriceSnapshot)
                        put("bundlePriceSnapshot", oi.bundlePriceSnapshot)
                        put("subtotal", oi.subtotal)
                    })
                }
            })

            put("stockMovements", JSONArray().apply {
                payload.stockMovements.forEach { mv ->
                    put(JSONObject().apply {
                        put("id", mv.id)
                        put("itemId", mv.itemId)
                        put("itemNameSnapshot", mv.itemNameSnapshot)
                        put("unitSnapshot", mv.unitSnapshot)
                        put("movementType", mv.movementType.name)
                        put("deltaBaseUnit", mv.deltaBaseUnit)
                        put("resultingAvailableStock", mv.resultingAvailableStock)
                        put("referenceOrderId", mv.referenceOrderId ?: JSONObject.NULL)
                        put("note", mv.note)
                        put("createdAt", mv.createdAt)
                    })
                }
            })
        }
        return root.toString(2)
    }

    private fun parseJsonToPayload(jsonText: String): SayurBackupPayload {
        val root = JSONObject(jsonText)
        val appPackage = root.optString("appPackage", "")
        val backupVersion = root.optInt("backupVersion", 0)
        val databaseVersion = root.optInt("databaseVersion", 0)
        if (appPackage.isBlank() || backupVersion <= 0 || databaseVersion <= 0) {
            throw IllegalArgumentException("Struktur metadata backup tidak lengkap.")
        }

        val settingsObj = root.optJSONObject("storeSettings") ?: JSONObject()
        val darkThemeRaw = if (settingsObj.isNull("darkThemeEnabled")) null else settingsObj.optBoolean("darkThemeEnabled")
        val paperSizeStr = settingsObj.optString("receiptPaperSize", ReceiptPaperSize.FULL_HD.name)
        val paperSize = runCatching { ReceiptPaperSize.valueOf(paperSizeStr) }
            .getOrDefault(ReceiptPaperSize.FULL_HD)

        val storeSettings = StoreSettingsBackup(
            storeName = settingsObj.optString("storeName", "SAYURKU"),
            tagline = settingsObj.optString("tagline", "TOKO SAYUR SEGAR"),
            address = settingsObj.optString("address", ""),
            whatsapp = settingsObj.optString("whatsapp", ""),
            logoUri = if (settingsObj.isNull("logoUri")) null else settingsObj.optString("logoUri"),
            currencyCode = settingsObj.optString("currencyCode", "IDR"),
            dateFormatPattern = settingsObj.optString("dateFormatPattern", "dd/MM/yyyy HH:mm"),
            receiptPaperSize = paperSize,
            receiptImageQuality = settingsObj.optInt("receiptImageQuality", 95).coerceIn(50, 100),
            darkThemeEnabled = darkThemeRaw,
            autoBackupEnabled = settingsObj.optBoolean("autoBackupEnabled", false),
            thankYouMessage = settingsObj.optString("thankYouMessage", "Terima kasih telah berbelanja!")
        )

        val itemsArr = root.optJSONArray("items") ?: JSONArray()
        val items = (0 until itemsArr.length()).map { idx ->
            val o = itemsArr.getJSONObject(idx)
            VegetableItemEntity(
                id = o.getString("id"),
                name = o.getString("name"),
                category = o.optString("category", "Umum"),
                photoUri = if (o.isNull("photoUri")) null else o.optString("photoUri"),
                initialStock = o.optLong("initialStock", 0L),
                stockInTotal = o.optLong("stockInTotal", 0L),
                stockReservedTotal = o.optLong("stockReservedTotal", 0L),
                stockReturnedTotal = o.optLong("stockReturnedTotal", 0L),
                availableStock = o.optLong("availableStock", 0L),
                unit = o.optString("unit", "kg"),
                costPrice = if (o.isNull("costPrice")) null else o.optLong("costPrice"),
                unitPrice = o.optLong("unitPrice", 0L),
                bundlePrice = o.optLong("bundlePrice", 0L),
                bundleSize = o.optLong("bundleSize", 1L).coerceAtLeast(1L),
                lowStockThreshold = o.optLong("lowStockThreshold", 10L),
                notes = o.optString("notes", ""),
                createdAt = o.optLong("createdAt", System.currentTimeMillis()),
                updatedAt = o.optLong("updatedAt", System.currentTimeMillis())
            )
        }

        val ordersArr = root.optJSONArray("orders") ?: JSONArray()
        val orders = (0 until ordersArr.length()).map { idx ->
            val o = ordersArr.getJSONObject(idx)
            OrderEntity(
                id = o.getString("id"),
                orderNumber = o.getString("orderNumber"),
                customerName = o.optString("customerName", "Pelanggan Umum"),
                customerWhatsapp = o.optString("customerWhatsapp", ""),
                orderDateMillis = o.optLong("orderDateMillis", System.currentTimeMillis()),
                subtotal = o.optLong("subtotal", 0L),
                discountType = runCatching { DiscountType.valueOf(o.optString("discountType")) }.getOrDefault(DiscountType.NONE),
                discountInputValue = o.optLong("discountInputValue", 0L),
                discountAmount = o.optLong("discountAmount", 0L),
                totalAmount = o.optLong("totalAmount", 0L),
                paidAmount = o.optLong("paidAmount", 0L),
                remainingAmount = o.optLong("remainingAmount", 0L),
                paymentStatus = runCatching { PaymentStatus.valueOf(o.optString("paymentStatus")) }.getOrDefault(PaymentStatus.UNPAID),
                orderStatus = runCatching { OrderStatus.valueOf(o.optString("orderStatus")) }.getOrDefault(OrderStatus.DRAFT),
                stockAllocated = o.optBoolean("stockAllocated", false),
                notes = o.optString("notes", ""),
                createdAt = o.optLong("createdAt", System.currentTimeMillis()),
                updatedAt = o.optLong("updatedAt", System.currentTimeMillis())
            )
        }

        val orderItemsArr = root.optJSONArray("orderItems") ?: JSONArray()
        val orderItems = (0 until orderItemsArr.length()).map { idx ->
            val o = orderItemsArr.getJSONObject(idx)
            OrderItemEntity(
                id = o.getString("id"),
                orderId = o.getString("orderId"),
                itemId = o.getString("itemId"),
                itemNameSnapshot = o.getString("itemNameSnapshot"),
                photoUriSnapshot = if (o.isNull("photoUriSnapshot")) null else o.optString("photoUriSnapshot"),
                pricingMode = runCatching { PricingMode.valueOf(o.optString("pricingMode")) }.getOrDefault(PricingMode.UNIT),
                quantity = o.optLong("quantity", 1L),
                unit = o.optString("unit", "kg"),
                bundleSizeSnapshot = o.optLong("bundleSizeSnapshot", 1L).coerceAtLeast(1L),
                baseUnitQuantity = o.optLong("baseUnitQuantity", 1L),
                appliedPrice = o.optLong("appliedPrice", 0L),
                unitPriceSnapshot = o.optLong("unitPriceSnapshot", 0L),
                bundlePriceSnapshot = o.optLong("bundlePriceSnapshot", 0L),
                subtotal = o.optLong("subtotal", 0L)
            )
        }

        val movementsArr = root.optJSONArray("stockMovements") ?: JSONArray()
        val movements = (0 until movementsArr.length()).map { idx ->
            val o = movementsArr.getJSONObject(idx)
            StockMovementEntity(
                id = o.getString("id"),
                itemId = o.getString("itemId"),
                itemNameSnapshot = o.getString("itemNameSnapshot"),
                unitSnapshot = o.getString("unitSnapshot"),
                movementType = runCatching { StockMovementType.valueOf(o.optString("movementType")) }.getOrDefault(StockMovementType.STOCK_IN),
                deltaBaseUnit = o.optLong("deltaBaseUnit", 0L),
                resultingAvailableStock = o.optLong("resultingAvailableStock", 0L),
                referenceOrderId = if (o.isNull("referenceOrderId")) null else o.optString("referenceOrderId"),
                note = o.optString("note", ""),
                createdAt = o.optLong("createdAt", System.currentTimeMillis())
            )
        }

        return SayurBackupPayload(
            appPackage = appPackage,
            backupVersion = backupVersion,
            databaseVersion = databaseVersion,
            exportedAtMillis = root.optLong("exportedAtMillis", System.currentTimeMillis()),
            storeSettings = storeSettings,
            items = items,
            orders = orders,
            orderItems = orderItems,
            stockMovements = movements
        )
    }
}
