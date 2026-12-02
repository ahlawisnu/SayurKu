package com.sayurku.app.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.sayurku.app.data.dao.OrderWithItems
import com.sayurku.app.data.entity.OrderEntity
import com.sayurku.app.data.entity.VegetableItemEntity
import com.sayurku.app.data.repository.InventoryRepository
import com.sayurku.app.data.repository.OrderRepository
import com.sayurku.app.domain.model.DiscountType
import com.sayurku.app.domain.model.OrderStatus
import com.sayurku.app.domain.model.PaymentStatus
import com.sayurku.app.domain.model.PricingMode
import com.sayurku.app.domain.usecase.DraftOrderItemInput
import com.sayurku.app.domain.usecase.OrderCalculationSummary
import com.sayurku.app.domain.usecase.OrderCalculationUseCase
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.UUID

data class OrderFormUiState(
    val editingOrderId: String? = null,
    val customerName: String = "",
    val customerWhatsapp: String = "",
    val orderDateMillis: Long = System.currentTimeMillis(),
    val pickerSearchQuery: String = "",
    val draftItems: List<DraftOrderItemInput> = emptyList(),
    val discountType: DiscountType = DiscountType.NONE,
    val discountInputText: String = "",
    val orderStatus: OrderStatus = OrderStatus.CONFIRMED,
    val paymentStatus: PaymentStatus = PaymentStatus.UNPAID,
    val paidAmountText: String = "",
    val notes: String = "",
    val isSaving: Boolean = false,
    val isLoadingForEdit: Boolean = false,
    val errorMessage: String? = null,
    val showStockExceedConfirmation: Boolean = false,
    val savedOrderId: String? = null,
    /** Set once a delete succeeded so the UI can confirm and navigate away. */
    val deletedOrderId: String? = null
) {
    /** True when an existing order is being modified rather than created. */
    val isEditing: Boolean get() = editingOrderId != null
}

class OrderViewModel(
    private val orderRepository: OrderRepository,
    private val inventoryRepository: InventoryRepository,
    private val calculationUseCase: OrderCalculationUseCase = OrderCalculationUseCase()
) : ViewModel() {

    val ordersWithItems: StateFlow<List<OrderWithItems>> =
        orderRepository.observeAllOrdersWithItems()
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val availableVegetables: StateFlow<List<VegetableItemEntity>> =
        inventoryRepository.observeAllItems()
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private val _formState = MutableStateFlow(OrderFormUiState())
    val formState: StateFlow<OrderFormUiState> = _formState.asStateFlow()

    private val _feedbackMessage = MutableStateFlow<String?>(null)
    val feedbackMessage: StateFlow<String?> = _feedbackMessage.asStateFlow()

    fun consumeFeedbackMessage() {
        _feedbackMessage.value = null
    }

    fun consumeDeletedOrderId() {
        _formState.update { it.copy(deletedOrderId = null) }
    }

    val filteredPickerVegetables: StateFlow<List<VegetableItemEntity>> = combine(
        availableVegetables,
        _formState
    ) { items, state ->
        val q = state.pickerSearchQuery.trim().lowercase()
        if (q.isEmpty()) items
        else items.filter {
            it.name.lowercase().contains(q) || it.category.lowercase().contains(q)
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val calculationSummary: StateFlow<OrderCalculationSummary> = _formState
        .combine(MutableStateFlow(Unit)) { state, _ ->
            val discountVal = state.discountInputText.trim().toLongOrNull() ?: 0L
            calculationUseCase.calculate(
                inputs = state.draftItems,
                discountType = state.discountType,
                discountInputValue = discountVal
            )
        }
        .stateIn(
            viewModelScope,
            SharingStarted.WhileSubscribed(5_000),
            calculationUseCase.calculate(emptyList(), DiscountType.NONE, 0L)
        )

    fun startNewOrder() {
        _formState.value = OrderFormUiState(orderDateMillis = System.currentTimeMillis())
    }

    /**
     * Loads an existing order into the form so it can be edited.
     *
     * This is what makes it possible to fix a cancelled order (or any order)
     * without re-typing every line. Lines whose vegetable has since been deleted
     * are skipped, and the user is told about it.
     */
    fun startEditOrder(orderId: String) {
        _formState.update { it.copy(isLoadingForEdit = true, errorMessage = null) }
        viewModelScope.launch {
            val existing = orderRepository.getOrderWithItemsById(orderId)
            if (existing == null) {
                _formState.update {
                    it.copy(isLoadingForEdit = false, errorMessage = "Pesanan tidak ditemukan.")
                }
                return@launch
            }
            val drafts = orderRepository.buildDraftsForOrder(orderId)
            val missingCount = existing.items.size - drafts.size
            val order = existing.order
            _formState.update {
                it.copy(
                    editingOrderId = order.id,
                    customerName = order.customerName,
                    customerWhatsapp = order.customerWhatsapp,
                    orderDateMillis = order.orderDateMillis,
                    draftItems = drafts,
                    discountType = order.discountType,
                    discountInputText = if (order.discountType == DiscountType.NONE)
                        "" else order.discountInputValue.toString(),
                    orderStatus = order.orderStatus,
                    paymentStatus = order.paymentStatus,
                    paidAmountText = if (order.paidAmount > 0L)
                        order.paidAmount.toString() else "",
                    notes = order.notes,
                    pickerSearchQuery = "",
                    isLoadingForEdit = false,
                    errorMessage = null
                )
            }
            if (missingCount > 0) {
                _feedbackMessage.value =
                    "$missingCount barang pada pesanan ini sudah dihapus dari stok " +
                        "dan tidak ikut dimuat."
            }
        }
    }

    /**
     * Permanently deletes an order from history, returning any stock it still
     * holds. See [OrderRepository.deleteOrder].
     */
    fun deleteOrder(orderId: String) {
        viewModelScope.launch {
            orderRepository.deleteOrder(orderId).fold(
                onSuccess = { deleted ->
                    _feedbackMessage.value =
                        "Pesanan ${deleted.orderNumber} dihapus dari riwayat."
                    _formState.update { it.copy(deletedOrderId = deleted.id) }
                },
                onFailure = { err ->
                    _feedbackMessage.value = err.message ?: "Gagal menghapus pesanan."
                }
            )
        }
    }

    /**
     * Restarts the finished order as a brand new one, keeping the same lines.
     * Useful when a customer repeats an order.
     */
    fun duplicateOrderIntoNewDraft(orderId: String) {
        viewModelScope.launch {
            val drafts = orderRepository.buildDraftsForOrder(orderId)
            if (drafts.isEmpty()) {
                _feedbackMessage.value = "Tidak ada barang yang bisa disalin dari pesanan ini."
                return@launch
            }
            _formState.value = OrderFormUiState(
                orderDateMillis = System.currentTimeMillis(),
                draftItems = drafts
            )
        }
    }

    fun consumeSavedOrderId() {
        _formState.update { it.copy(savedOrderId = null) }
    }

    fun updateCustomerName(value: String) {
        _formState.update { it.copy(customerName = value, errorMessage = null) }
    }

    fun updateCustomerWhatsapp(value: String) {
        _formState.update {
            it.copy(
                customerWhatsapp = value.filter { ch -> ch.isDigit() || ch == '+' },
                errorMessage = null
            )
        }
    }

    fun updatePickerSearch(query: String) {
        _formState.update { it.copy(pickerSearchQuery = query) }
    }

    fun addVegetableToOrder(item: VegetableItemEntity) {
        val existingIndex = _formState.value.draftItems.indexOfFirst {
            it.item.id == item.id && it.pricingMode == PricingMode.UNIT
        }
        if (existingIndex >= 0) {
            val current = _formState.value.draftItems[existingIndex]
            updateDraftQuantity(current.draftId, current.quantity + 1L)
            return
        }
        val newDraft = DraftOrderItemInput(
            draftId = UUID.randomUUID().toString(),
            item = item,
            pricingMode = PricingMode.UNIT,
            quantity = 1L,
            customPrice = item.unitPrice
        )
        _formState.update {
            it.copy(
                draftItems = it.draftItems + newDraft,
                errorMessage = null
            )
        }
    }

    fun updateDraftQuantity(draftId: String, newQuantity: Long) {
        _formState.update { state ->
            val updated = state.draftItems.map { draft ->
                if (draft.draftId == draftId) draft.copy(quantity = newQuantity.coerceAtLeast(0L))
                else draft
            }
            state.copy(draftItems = updated, errorMessage = null)
        }
    }

    fun updateDraftPricingMode(draftId: String, mode: PricingMode) {
        _formState.update { state ->
            val updated = state.draftItems.map { draft ->
                if (draft.draftId == draftId) {
                    val priceForMode = when (mode) {
                        PricingMode.UNIT -> draft.item.unitPrice
                        PricingMode.BUNDLE -> if (draft.item.bundlePrice > 0L) draft.item.bundlePrice else draft.item.unitPrice
                        PricingMode.CUSTOM -> draft.customPrice ?: draft.item.unitPrice
                    }
                    draft.copy(pricingMode = mode, customPrice = priceForMode)
                } else draft
            }
            state.copy(draftItems = updated, errorMessage = null)
        }
    }

    fun updateDraftCustomPrice(draftId: String, price: Long) {
        _formState.update { state ->
            val updated = state.draftItems.map { draft ->
                if (draft.draftId == draftId) {
                    draft.copy(pricingMode = PricingMode.CUSTOM, customPrice = price.coerceAtLeast(0L))
                } else draft
            }
            state.copy(draftItems = updated, errorMessage = null)
        }
    }

    fun removeDraftItem(draftId: String) {
        _formState.update { state ->
            state.copy(
                draftItems = state.draftItems.filterNot { it.draftId == draftId },
                errorMessage = null
            )
        }
    }

    fun updateDiscountType(type: DiscountType) {
        _formState.update {
            it.copy(
                discountType = type,
                discountInputText = if (type == DiscountType.NONE) "" else it.discountInputText,
                errorMessage = null
            )
        }
    }

    fun updateDiscountInputText(text: String) {
        _formState.update {
            it.copy(
                discountInputText = text.filter(Char::isDigit),
                errorMessage = null
            )
        }
    }

    fun updateOrderStatus(status: OrderStatus) {
        _formState.update { it.copy(orderStatus = status, errorMessage = null) }
    }

    fun updatePaymentStatus(status: PaymentStatus) {
        _formState.update { it.copy(paymentStatus = status, errorMessage = null) }
    }

    fun updatePaidAmountText(text: String) {
        _formState.update {
            it.copy(
                paidAmountText = text.filter(Char::isDigit),
                errorMessage = null
            )
        }
    }

    fun updateNotes(text: String) {
        _formState.update { it.copy(notes = text) }
    }

    fun dismissStockExceedDialog() {
        _formState.update { it.copy(showStockExceedConfirmation = false) }
    }

    fun confirmSaveOrderExceedingStock() {
        _formState.update { it.copy(showStockExceedConfirmation = false) }
        saveOrder(allowExceedStock = true)
    }

    fun saveOrder(allowExceedStock: Boolean = false) {
        val state = _formState.value
        if (state.isSaving) return

        val summary = calculationSummary.value
        if (state.orderStatus.allocatesStock() && summary.hasStockWarning && !allowExceedStock) {
            _formState.update { it.copy(showStockExceedConfirmation = true) }
            return
        }

        val discountValue = state.discountInputText.trim().toLongOrNull() ?: 0L
        val paidValue = state.paidAmountText.trim().toLongOrNull() ?: 0L

        viewModelScope.launch {
            _formState.update { it.copy(isSaving = true, errorMessage = null) }
            val result = orderRepository.saveOrder(
                existingOrderId = state.editingOrderId,
                customerName = state.customerName,
                customerWhatsapp = state.customerWhatsapp,
                orderDateMillis = state.orderDateMillis,
                inputs = state.draftItems,
                discountType = state.discountType,
                discountInputValue = discountValue,
                orderStatus = state.orderStatus,
                paymentStatus = state.paymentStatus,
                paidAmountInput = paidValue,
                notes = state.notes,
                allowExceedStock = allowExceedStock
            )
            result.fold(
                onSuccess = { saved: OrderEntity ->
                    _formState.update {
                        it.copy(
                            isSaving = false,
                            savedOrderId = saved.id,
                            errorMessage = null
                        )
                    }
                },
                onFailure = { err ->
                    _formState.update {
                        it.copy(
                            isSaving = false,
                            errorMessage = err.message ?: "Gagal menyimpan pesanan."
                        )
                    }
                }
            )
        }
    }

    companion object {
        fun factory(
            orderRepository: OrderRepository,
            inventoryRepository: InventoryRepository
        ): ViewModelProvider.Factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T {
                return OrderViewModel(orderRepository, inventoryRepository) as T
            }
        }
    }
}
