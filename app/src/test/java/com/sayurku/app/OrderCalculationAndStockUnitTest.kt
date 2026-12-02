package com.sayurku.app

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.sayurku.app.data.database.SayurDatabase
import com.sayurku.app.data.entity.VegetableItemEntity
import com.sayurku.app.data.repository.InventoryRepository
import com.sayurku.app.data.repository.OrderRepository
import com.sayurku.app.domain.model.DiscountType
import com.sayurku.app.domain.model.OrderStatus
import com.sayurku.app.domain.model.PaymentStatus
import com.sayurku.app.domain.model.PricingMode
import com.sayurku.app.domain.usecase.DraftOrderItemInput
import com.sayurku.app.domain.usecase.OrderCalculationUseCase
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class OrderCalculationAndStockUnitTest {

    private lateinit var db: SayurDatabase
    private lateinit var inventoryRepository: InventoryRepository
    private lateinit var orderRepository: OrderRepository
    private val calculator = OrderCalculationUseCase()

    private fun sampleBayam(available: Long = 100L) = VegetableItemEntity(
        id = "item-bayam",
        name = "Bayam",
        category = "Sayuran Daun",
        photoUri = null,
        initialStock = 100L,
        stockInTotal = 100L,
        stockReservedTotal = 100L - available,
        stockReturnedTotal = 0L,
        availableStock = available,
        unit = "ikat",
        costPrice = 2_000L,
        unitPrice = 3_000L,
        bundlePrice = 10_000L,
        bundleSize = 4L,
        lowStockThreshold = 15L,
        notes = "",
        createdAt = 1_700_000_000_000L,
        updatedAt = 1_700_000_000_000L
    )

    @Before
    fun setup() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, SayurDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        inventoryRepository = InventoryRepository(db)
        orderRepository = OrderRepository(db, calculator)
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun `perhitungan subtotal, diskon nominal dan persentase, serta total pembayaran tidak negatif`() {
        val bayam = sampleBayam()
        val wortel = bayam.copy(id = "item-wortel", name = "Wortel", unit = "kg", unitPrice = 12_000L)

        // Bayam 2 ikat @ Rp3.000 = Rp6.000; Wortel 1 kg @ Rp12.000 = Rp12.000 -> Subtotal = Rp18.000
        val nominalSummary = calculator.calculate(
            inputs = listOf(
                DraftOrderItemInput("1", bayam, PricingMode.UNIT, 2L),
                DraftOrderItemInput("2", wortel, PricingMode.UNIT, 1L)
            ),
            discountType = DiscountType.NOMINAL,
            discountInputValue = 3_000L
        )
        assertEquals(18_000L, nominalSummary.subtotal)
        assertEquals(3_000L, nominalSummary.discountAmount)
        assertEquals(15_000L, nominalSummary.totalAmount)

        // Diskon 10% dari Rp18.000 = Rp1.800 -> Total = Rp16.200
        val percentSummary = calculator.calculate(
            inputs = listOf(
                DraftOrderItemInput("1", bayam, PricingMode.UNIT, 2L),
                DraftOrderItemInput("2", wortel, PricingMode.UNIT, 1L)
            ),
            discountType = DiscountType.PERCENTAGE,
            discountInputValue = 10L
        )
        assertEquals(1_800L, percentSummary.discountAmount)
        assertEquals(16_200L, percentSummary.totalAmount)

        // Diskon melebihi subtotal tidak menghasilkan total negatif
        val overDiscountSummary = calculator.calculate(
            inputs = listOf(DraftOrderItemInput("1", bayam, PricingMode.UNIT, 1L)),
            discountType = DiscountType.NOMINAL,
            discountInputValue = 50_000L
        )
        assertEquals(3_000L, overDiscountSummary.discountAmount)
        assertEquals(0L, overDiscountSummary.totalAmount)
    }

    @Test
    fun `konversi paket ke satuan dasar akurat`() {
        val baseQty = calculator.resolveBaseUnitQuantity(
            pricingMode = PricingMode.BUNDLE,
            quantity = 2L,
            bundleSize = 4L
        )
        assertEquals(8L, baseQty)
    }

    @Test
    fun `pengurangan stok saat dikonfirmasi, tidak ganda saat selesai, dan pengembalian stok saat dibatalkan`() = runBlocking {
        val savedBayam = inventoryRepository.saveItem(
            existingId = null,
            name = "Bayam",
            category = "Sayuran Daun",
            photoUri = null,
            initialStockInput = 100L,
            unit = "ikat",
            costPrice = null,
            unitPrice = 3_000L,
            bundlePrice = 10_000L,
            bundleSize = 4L,
            lowStockThreshold = 15L,
            notes = ""
        ).getOrThrow()

        // 1. Draft tidak mengurangi stok
        val draftOrder = orderRepository.saveOrder(
            existingOrderId = null,
            customerName = "Budi",
            customerWhatsapp = "",
            orderDateMillis = System.currentTimeMillis(),
            inputs = listOf(DraftOrderItemInput("d1", savedBayam, PricingMode.BUNDLE, 2L)),
            discountType = DiscountType.NONE,
            discountInputValue = 0L,
            orderStatus = OrderStatus.DRAFT,
            paymentStatus = PaymentStatus.UNPAID,
            paidAmountInput = 0L,
            notes = ""
        ).getOrThrow()
        assertEquals(100L, inventoryRepository.getItemById(savedBayam.id)?.availableStock)

        // 2. Dikonfirmasi mengurangi 8 ikat (2 paket x 4 ikat) -> sisa 92 ikat
        val confirmedOrder = orderRepository.saveOrder(
            existingOrderId = draftOrder.id,
            customerName = "Budi",
            customerWhatsapp = "",
            orderDateMillis = System.currentTimeMillis(),
            inputs = listOf(DraftOrderItemInput("d1", savedBayam, PricingMode.BUNDLE, 2L)),
            discountType = DiscountType.NONE,
            discountInputValue = 0L,
            orderStatus = OrderStatus.CONFIRMED,
            paymentStatus = PaymentStatus.UNPAID,
            paidAmountInput = 0L,
            notes = ""
        ).getOrThrow()
        assertEquals(92L, inventoryRepository.getItemById(savedBayam.id)?.availableStock)

        // 3. Selesai tidak mengurangi stok untuk kedua kalinya -> tetap 92 ikat
        orderRepository.updateOrderStatusAndPayment(
            orderId = confirmedOrder.id,
            newOrderStatus = OrderStatus.COMPLETED,
            newPaymentStatus = PaymentStatus.PAID,
            newPaidAmountInput = 20_000L
        ).getOrThrow()
        assertEquals(92L, inventoryRepository.getItemById(savedBayam.id)?.availableStock)

        // 4. Dibatalkan mengembalikan 8 ikat -> kembali menjadi 100 ikat
        orderRepository.cancelOrder(confirmedOrder.id).getOrThrow()
        assertEquals(100L, inventoryRepository.getItemById(savedBayam.id)?.availableStock)
    }

    @Test
    fun `pembayaran sebagian menghitung sisa tagihan dengan benar`() = runBlocking {
        val savedBayam = inventoryRepository.saveItem(
            existingId = null,
            name = "Bayam",
            category = "Sayuran Daun",
            photoUri = null,
            initialStockInput = 50L,
            unit = "ikat",
            costPrice = null,
            unitPrice = 10_000L,
            bundlePrice = 0L,
            bundleSize = 1L,
            lowStockThreshold = 5L,
            notes = ""
        ).getOrThrow()

        // 3 ikat @ Rp10.000 = Rp30.000, bayar Rp12.000 -> sisa Rp18.000
        val order = orderRepository.saveOrder(
            existingOrderId = null,
            customerName = "Siti",
            customerWhatsapp = "",
            orderDateMillis = System.currentTimeMillis(),
            inputs = listOf(DraftOrderItemInput("d1", savedBayam, PricingMode.UNIT, 3L)),
            discountType = DiscountType.NONE,
            discountInputValue = 0L,
            orderStatus = OrderStatus.CONFIRMED,
            paymentStatus = PaymentStatus.PARTIALLY_PAID,
            paidAmountInput = 12_000L,
            notes = ""
        ).getOrThrow()

        assertNotNull(order)
        assertEquals(30_000L, order.totalAmount)
        assertEquals(12_000L, order.paidAmount)
        assertEquals(18_000L, order.remainingAmount)
        assertEquals(PaymentStatus.PARTIALLY_PAID, order.paymentStatus)
    }

    @Test
    fun `pengembalian stok manual dan penyesuaian stok bekerja dengan benar`() = runBlocking {
        val savedBayam = inventoryRepository.saveItem(
            existingId = null,
            name = "Bayam",
            category = "Sayuran Daun",
            photoUri = null,
            initialStockInput = 20L,
            unit = "ikat",
            costPrice = null,
            unitPrice = 3_000L,
            bundlePrice = 0L,
            bundleSize = 1L,
            lowStockThreshold = 5L,
            notes = ""
        ).getOrThrow()

        inventoryRepository.adjustStock(savedBayam.id, -5L, "Rusak").getOrThrow()
        assertEquals(15L, inventoryRepository.getItemById(savedBayam.id)?.availableStock)

        val returned = inventoryRepository.adjustStock(savedBayam.id, +10L, "Retur").getOrThrow()
        assertTrue(returned.availableStock == 25L)
    }
}
