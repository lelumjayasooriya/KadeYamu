package com.geniusbuild.kadeyamu.ui.list

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.geniusbuild.kadeyamu.data.model.GroceryItem
import com.geniusbuild.kadeyamu.data.model.GroceryList
import com.geniusbuild.kadeyamu.data.repository.AuthRepository
import com.geniusbuild.kadeyamu.data.repository.GroceryRepository
import com.geniusbuild.kadeyamu.data.repository.RepositoryProvider
import com.geniusbuild.kadeyamu.notifications.NotificationScheduler
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import java.util.Calendar
import java.util.UUID

data class ListUiState(
    val activeLists: List<GroceryList> = emptyList(),
    val archivedLists: List<GroceryList> = emptyList(),
    val isLoading: Boolean = false
)

class ListViewModel(
    private val groceryRepository: GroceryRepository = RepositoryProvider.groceryRepository,
    private val authRepository: AuthRepository = RepositoryProvider.authRepository
) : ViewModel() {

    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    private val rawLists: StateFlow<List<GroceryList>> = authRepository.currentUser
        .flatMapLatest { user ->
            if (user == null) flowOf(emptyList())
            else groceryRepository.getGroceryLists(user.uid)
        }.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val uiState: StateFlow<ListUiState> = rawLists.map { allLists ->
        val today = getTodayMidnight()

        val processedLists = allLists.map { list ->
            // Repair and stabilize IDs
            val repairedItems = list.items.map { item ->
                val stableId = if (item.itemId.isEmpty()) {
                    "stable_${(item.itemName + item.scaleUnit).hashCode()}"
                } else item.itemId
                item.copy(itemId = stableId)
            }
            list.copy(items = repairedItems)
        }

        val active = processedLists.filter { it.status == "active" && it.targetDate >= today }
        val archived = processedLists.filter { it.status == "expired" || it.targetDate < today }
        ListUiState(activeLists = active, archivedLists = archived)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), ListUiState())

    private val _selectedListId = MutableStateFlow<String?>(null)
    val selectedListId: StateFlow<String?> = _selectedListId.asStateFlow()

    fun addNewList(context: Context, shopName: String, date: Long, items: List<GroceryItem>) {
        viewModelScope.launch {
            val user = authRepository.currentUser.first() ?: return@launch
            val newListId = UUID.randomUUID().toString()
            val newList = GroceryList(
                listId = newListId,
                userId = user.uid,
                shopName = shopName,
                targetDate = date,
                status = "active",
                items = items.map { if (it.itemId.isEmpty()) it.copy(itemId = UUID.randomUUID().toString()) else it }
            )
            val result = groceryRepository.addGroceryList(newList)
            if (result.isSuccess) {
                if (user.notificationsEnabled) {
                    NotificationScheduler.scheduleReminder(context, newList, user.preferredTimeSlot)
                }
            }
        }
    }

    fun toggleItemCollection(listId: String, itemId: String) {
        viewModelScope.launch {
            val list = rawLists.value.find { it.listId == listId } ?: return@launch
            val updatedItems = list.items.map {
                if (it.itemId == itemId) it.copy(isCollected = !it.isCollected) else it
            }
            groceryRepository.updateGroceryList(list.copy(items = updatedItems))
        }
    }

    fun updateItemQuantity(listId: String, itemId: String, delta: Double) {
        viewModelScope.launch {
            val list = rawLists.value.find { it.listId == listId } ?: return@launch
            val updatedItems = list.items.map {
                if (it.itemId == itemId) {
                    val newQty = (it.quantity + delta).coerceIn(1.0, 9999.0)
                    it.copy(quantity = newQty)
                } else it
            }
            groceryRepository.updateGroceryList(list.copy(items = updatedItems))
        }
    }

    fun addItemToList(listId: String, item: GroceryItem) {
        viewModelScope.launch {
            val list = rawLists.value.find { it.listId == listId } ?: return@launch
            val newItem = item.copy(itemId = UUID.randomUUID().toString())
            groceryRepository.updateGroceryList(list.copy(items = list.items + newItem))
        }
    }

    fun deleteItemFromList(listId: String, itemId: String) {
        viewModelScope.launch {
            val list = rawLists.value.find { it.listId == listId } ?: return@launch
            val updatedItems = list.items.filter { it.itemId != itemId }
            groceryRepository.updateGroceryList(list.copy(items = updatedItems))
        }
    }

    fun deleteList(listId: String) {
        viewModelScope.launch {
            groceryRepository.deleteGroceryList(listId)
        }
    }

    fun rolloverList(context: Context, expiredList: GroceryList) {
        viewModelScope.launch {
            val user = authRepository.currentUser.first() ?: return@launch
            val newListId = UUID.randomUUID().toString()
            val newList = GroceryList(
                listId = newListId,
                userId = user.uid,
                shopName = expiredList.shopName,
                targetDate = System.currentTimeMillis(),
                status = "active",
                items = expiredList.items.map { it.copy(itemId = UUID.randomUUID().toString(), isCollected = false) }
            )
            val result = groceryRepository.addGroceryList(newList)
            if (result.isSuccess) {
                if (user.notificationsEnabled) {
                    NotificationScheduler.scheduleReminder(context, newList, user.preferredTimeSlot)
                }
            }
        }
    }

    fun applyReminderSettings(context: Context, enabled: Boolean, timeSlot: String) {
        uiState.value.activeLists.forEach { list ->
            if (enabled) {
                NotificationScheduler.scheduleReminder(context, list, timeSlot)
            } else {
                NotificationScheduler.cancelReminder(context, list.listId)
            }
        }
    }

    private fun getTodayMidnight(): Long {
        val cal = Calendar.getInstance()
        cal.set(Calendar.HOUR_OF_DAY, 0)
        cal.set(Calendar.MINUTE, 0)
        cal.set(Calendar.SECOND, 0)
        cal.set(Calendar.MILLISECOND, 0)
        return cal.timeInMillis
    }

    fun validateDate(date: Long): Boolean {
        return date >= getTodayMidnight()
    }

    fun selectList(id: String?) {
        _selectedListId.value = id
    }

    fun clearSelectedList() {
        _selectedListId.value = null
    }
}
