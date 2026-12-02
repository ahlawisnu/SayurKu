package com.sayurku.app.data.repository

import androidx.room.withTransaction
import com.sayurku.app.data.database.SayurDatabase
import com.sayurku.app.data.entity.StockMovementEntity
import com.sayurku.app.data.entity.VegetableItemEntity
import com.sayurku.app.domain.model.SampleVegetables
import com.sayurku.app.domain.model.StockMovementType
import kotlinx.coroutines.flow.Flow
import java.util.UUID

class InventoryRepository(
    private val database: SayurDatabase
) {
    private val vegetableDao = database.vegetableDao()
    private val stockMovementDao = database.stockMovementDao()

    fun observeAllItems(): Flow<List<VegetableItemEntity>> =
        vegetableDao.observeAllItems()

    fun observeAllMovements(): Flow<List<StockMovementEntity>> =
        stockMovementDao.observeAllMovements()

    fun observeMovementsByItem(itemId: String): Flow<List<StockMovementEntity>> =
        stockMovementDao.observeMovementsByItem(itemId)

    suspend fun getItemById(itemId: String): VegetableItemEntity? =
        vegetableDao.getItemById(itemId)

    suspend fun seedDefaultVegetablesIfEmpty() {
        if (vegetableDao.countItems() > 0) return
        database.withTransaction {
            if (vegetableDao.countItems() > 0) return@withTransaction
            val now = System.currentTimeMillis()
            val entities = mutableListOf<VegetableItemEntity>()
            val movements = mutableListOf<StockMovementEntity>()

            SampleVegetables.items.forEachIndexed { index, seed ->
                val id = UUID.randomUUID().toString()
                val timestamp = now + index
                val entity = VegetableItemEntity(
                    id = id,
                    name = seed.name,
                    category = seed.category,
                    photoUri = null,
                    initialStock = seed.initialStock,
                    stockInTotal = seed.initialStock,
                    stockReservedTotal = 0L,
                    stockReturnedTotal = 0L,
                    availableStock = seed.initialStock,
                    unit = seed.unit,
                    costPrice = null,
                    unitPrice = seed.unitPrice,
                    bundlePrice = seed.bundlePrice,
                    bundleSize = seed.bundleSize,
                    lowStockThreshold = seed.lowStockThreshold,
                    notes = "",
                    createdAt = timestamp,
                    updatedAt = timestamp
                )
                entities.add(entity)
                movements.add(
                    StockMovementEntity(
                        id = UUID.randomUUID().toString(),
                        itemId = id,
                        itemNameSnapshot = seed.name,
                        unitSnapshot = seed.unit,
                        movementType = StockMovementType.INITIAL_STOCK,
                        deltaBaseUnit = seed.initialStock,
                        resultingAvailableStock = seed.initialStock,
                        note = "Data contoh awal SayurKu",
                        createdAt = timestamp
                    )
                )
            }
            vegetableDao.upsertAllItems(entities)
            stockMovementDao.insertAllMovements(movements)
        }
    }

    suspend fun saveItem(
        existingId: String?,
        name: String,
        category: String,
        photoUri: String?,
        initialStockInput: Long,
        unit: String,
        costPrice: Long?,
        unitPrice: Long,
        bundlePrice: Long,
        bundleSize: Long,
        lowStockThreshold: Long,
        notes: String
    ): Result<VegetableItemEntity> = runCatching {
        val cleanName = name.trim()
        require(cleanName.isNotEmpty()) { "Nama barang tidak boleh kosong." }
        require(initialStockInput >= 0L) { "Stok awal tidak boleh negatif." }
        require(unit.trim().isNotEmpty()) { "Satuan barang tidak boleh kosong." }
        require(unitPrice >= 0L) { "Harga satuan tidak boleh negatif." }
        require(bundlePrice >= 0L) { "Harga paket tidak boleh negatif." }
        require(bundleSize >= 1L) { "Isi paket minimal 1 satuan." }
        if (costPrice != null) {
            require(costPrice >= 0L) { "Harga modal tidak boleh negatif." }
        }

        database.withTransaction {
            val now = System.currentTimeMillis()
            val existing = existingId?.let { vegetableDao.getItemById(it) }

            if (existing == null) {
                val newId = UUID.randomUUID().toString()
                val newEntity = VegetableItemEntity(
                    id = newId,
                    name = cleanName,
                    category = category.trim().ifEmpty { "Umum" },
                    photoUri = photoUri,
                    initialStock = initialStockInput,
                    stockInTotal = initialStockInput,
                    stockReservedTotal = 0L,
                    stockReturnedTotal = 0L,
                    availableStock = initialStockInput,
                    unit = unit.trim(),
                    costPrice = costPrice,
                    unitPrice = unitPrice,
                    bundlePrice = bundlePrice,
                    bundleSize = bundleSize,
                    lowStockThreshold = lowStockThreshold.coerceAtLeast(0L),
                    notes = notes.trim(),
                    createdAt = now,
                    updatedAt = now
                )
                vegetableDao.upsertItem(newEntity)
                if (initialStockInput > 0L) {
                    stockMovementDao.insertMovement(
                        StockMovementEntity(
                            id = UUID.randomUUID().toString(),
                            itemId = newId,
                            itemNameSnapshot = newEntity.name,
                            unitSnapshot = newEntity.unit,
                            movementType = StockMovementType.INITIAL_STOCK,
                            deltaBaseUnit = initialStockInput,
                            resultingAvailableStock = initialStockInput,
                            note = "Stok awal barang baru",
                            createdAt = now
                        )
                    )
                }
                newEntity
            } else {
                val deltaInitial = initialStockInput - existing.initialStock
                val newStockIn = (existing.stockInTotal + deltaInitial).coerceAtLeast(0L)
                val newAvailable = (newStockIn - existing.stockReservedTotal + existing.stockReturnedTotal)
                    .coerceAtLeast(0L)

                val updated = existing.copy(
                    name = cleanName,
                    category = category.trim().ifEmpty { "Umum" },
                    photoUri = photoUri,
                    initialStock = initialStockInput,
                    stockInTotal = newStockIn,
                    availableStock = newAvailable,
                    unit = unit.trim(),
                    costPrice = costPrice,
                    unitPrice = unitPrice,
                    bundlePrice = bundlePrice,
                    bundleSize = bundleSize,
                    lowStockThreshold = lowStockThreshold.coerceAtLeast(0L),
                    notes = notes.trim(),
                    updatedAt = now
                )
                vegetableDao.updateItem(updated)
                if (deltaInitial != 0L) {
                    stockMovementDao.insertMovement(
                        StockMovementEntity(
                            id = UUID.randomUUID().toString(),
                            itemId = updated.id,
                            itemNameSnapshot = updated.name,
                            unitSnapshot = updated.unit,
                            movementType = if (deltaInitial > 0L) StockMovementType.STOCK_IN else StockMovementType.STOCK_OUT_MANUAL,
                            deltaBaseUnit = deltaInitial,
                            resultingAvailableStock = newAvailable,
                            note = "Penyesuaian stok awal saat edit barang",
                            createdAt = now
                        )
                    )
                }
                updated
            }
        }
    }

    suspend fun adjustStock(
        itemId: String,
        delta: Long,
        note: String
    ): Result<VegetableItemEntity> = runCatching {
        require(delta != 0L) { "Jumlah perubahan stok tidak boleh nol." }
        database.withTransaction {
            val existing = vegetableDao.getItemById(itemId)
                ?: throw IllegalArgumentException("Barang tidak ditemukan.")

            val now = System.currentTimeMillis()
            val newStockIn: Long
            val newAvailable: Long

            if (delta > 0L) {
                newStockIn = existing.stockInTotal + delta
                newAvailable = existing.availableStock + delta
            } else {
                val reduction = -delta
                require(existing.availableStock >= reduction) {
                    "Stok tersedia (${existing.availableStock} ${existing.unit}) tidak mencukupi untuk dikurangi $reduction ${existing.unit}."
                }
                newStockIn = (existing.stockInTotal - reduction).coerceAtLeast(0L)
                newAvailable = existing.availableStock - reduction
            }

            val updated = existing.copy(
                stockInTotal = newStockIn,
                availableStock = newAvailable,
                updatedAt = now
            )
            vegetableDao.updateItem(updated)
            stockMovementDao.insertMovement(
                StockMovementEntity(
                    id = UUID.randomUUID().toString(),
                    itemId = updated.id,
                    itemNameSnapshot = updated.name,
                    unitSnapshot = updated.unit,
                    movementType = if (delta > 0L) StockMovementType.STOCK_IN else StockMovementType.STOCK_OUT_MANUAL,
                    deltaBaseUnit = delta,
                    resultingAvailableStock = newAvailable,
                    note = note.trim().ifEmpty {
                        if (delta > 0L) "Penambahan stok manual" else "Pengurangan stok manual"
                    },
                    createdAt = now
                )
            )
            updated
        }
    }

    suspend fun deleteItem(itemId: String): Result<Unit> = runCatching {
        database.withTransaction {
            val existing = vegetableDao.getItemById(itemId)
                ?: throw IllegalArgumentException("Barang tidak ditemukan.")
            require(existing.stockReservedTotal == 0L) {
                "Barang ${existing.name} masih terpakai pada pesanan aktif " +
                    "sebanyak ${existing.stockReservedTotal} ${existing.unit}. " +
                    "Selesaikan atau batalkan pesanan tersebut terlebih dahulu."
            }
            vegetableDao.deleteItemById(itemId)
        }
    }
}
