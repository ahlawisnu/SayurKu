package com.sayurku.app.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.sayurku.app.data.dao.OrderWithItems
import com.sayurku.app.data.entity.VegetableItemEntity
import com.sayurku.app.data.repository.InventoryRepository
import com.sayurku.app.data.repository.OrderRepository
import com.sayurku.app.domain.model.OrderStatus
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import java.util.Calendar

data class DashboardSummaryUiState(
    val totalItemTypes: Int = 0,
    val totalAvailableStock: Long = 0L,
    val totalOrderedStock: Long = 0L,
    val totalRemainingStock: Long = 0L,
    val todayOrdersCount: Int = 0,
    val todayRevenue: Long = 0L,
    val unfinishedOrdersCount: Int = 0
)

class DashboardViewModel(
    inventoryRepository: InventoryRepository,
    orderRepository: OrderRepository
) : ViewModel() {

    val dashboardSummary: StateFlow<DashboardSummaryUiState> = combine(
        inventoryRepository.observeAllItems(),
        orderRepository.observeAllOrdersWithItems()
    ) { items: List<VegetableItemEntity>, orders: List<OrderWithItems> ->
        val totalItemTypes = items.size
        val totalAvailableStock = items.sumOf { it.availableStock }
        val totalOrderedStock = items.sumOf { it.stockReservedTotal }
        val totalRemainingStock = items.sumOf { it.availableStock }

        val startOfTodayMillis = startOfTodayTimestamp()
        val endOfTodayMillis = startOfTodayMillis + 24L * 60L * 60L * 1000L

        val nonCancelledOrders = orders.filter { it.order.orderStatus != OrderStatus.CANCELLED }
        val todayOrders = nonCancelledOrders.filter {
            it.order.orderDateMillis in startOfTodayMillis until endOfTodayMillis
        }

        val todayOrdersCount = todayOrders.size
        val todayRevenue = todayOrders.sumOf { it.order.totalAmount }

        val unfinishedOrdersCount = orders.count {
            it.order.orderStatus != OrderStatus.COMPLETED &&
                it.order.orderStatus != OrderStatus.CANCELLED
        }

        DashboardSummaryUiState(
            totalItemTypes = totalItemTypes,
            totalAvailableStock = totalAvailableStock,
            totalOrderedStock = totalOrderedStock,
            totalRemainingStock = totalRemainingStock,
            todayOrdersCount = todayOrdersCount,
            todayRevenue = todayRevenue,
            unfinishedOrdersCount = unfinishedOrdersCount
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = DashboardSummaryUiState()
    )

    private fun startOfTodayTimestamp(): Long {
        val cal = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        return cal.timeInMillis
    }

    companion object {
        fun factory(
            inventoryRepository: InventoryRepository,
            orderRepository: OrderRepository
        ): ViewModelProvider.Factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T {
                return DashboardViewModel(inventoryRepository, orderRepository) as T
            }
        }
    }
}
