package com.geniusbuild.kadeyamu.ui.list

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.geniusbuild.kadeyamu.data.model.GroceryItem
import com.geniusbuild.kadeyamu.data.model.GroceryList
import com.geniusbuild.kadeyamu.data.model.reminderHourMinute
import com.geniusbuild.kadeyamu.data.repository.AuthRepository
import com.geniusbuild.kadeyamu.data.repository.GroceryRepository
import com.geniusbuild.kadeyamu.data.repository.RepositoryProvider
import com.geniusbuild.kadeyamu.notifications.NotificationScheduler
import com.geniusbuild.kadeyamu.utils.ParsedListPrompt
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import java.util.Calendar
import java.util.UUID

data class ListUiState(
    val activeLists: List<GroceryList> = emptyList(),
    val archivedLists: List<GroceryList> = emptyList(),
    val favouriteLists: List<GroceryList> = emptyList(),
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
            // Repair and stabilize IDs. The index is part of the ID because two legacy
            // items with the same name+unit would otherwise repair to identical IDs, and
            // every LazyColumn keys on itemId — duplicate keys crash Compose at runtime.
            val repairedItems = list.items.mapIndexed { index, item ->
                val stableId = if (item.itemId.isEmpty()) {
                    "stable_${index}_${(item.itemName + item.scaleUnit).hashCode()}"
                } else item.itemId
                item.copy(itemId = stableId)
            }
            list.copy(items = repairedItems)
        }

        // Favourites are reusable copies kept in their own section, independent of
        // status/targetDate, so they're excluded from the active/archived split.
        val nonFavourites = processedLists.filter { !it.isFavourite }
        // Firestore's snapshots() has no orderBy, so it doesn't guarantee document order
        // between emissions (e.g. the optimistic local write vs. the server-acked one can
        // come back in a different order for the same data). Without a stable secondary
        // key, that reordering combined with animateItem() in the LazyColumn made cards
        // visibly jump position on every snapshot. Sorting by listId last keeps the order
        // deterministic regardless of what order Firestore happens to hand back.
        //
        // Fully-checked-off lists sink to the bottom so the lists still being shopped stay on top.
        // Lists without a date (targetDate == null) never auto-archive on their own.
        val active = nonFavourites
            .filter { it.status == "active" && (it.targetDate == null || it.targetDate >= today) }
            .sortedWith(
                compareBy<GroceryList> { it.items.isNotEmpty() && it.items.all { item -> item.isCollected } }
                    .thenBy { it.listId }
            )
        val archived = nonFavourites
            .filter { it.status == "expired" || (it.targetDate != null && it.targetDate < today) }
            .sortedBy { it.listId }
        val favourites = processedLists.filter { it.isFavourite }.sortedBy { it.listId }
        ListUiState(activeLists = active, archivedLists = archived, favouriteLists = favourites)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), ListUiState())

    // Every item the user has ever had, deduplicated by name and ordered most-bought first, so the
    // quick-add fields can suggest their regulars. Each entry keeps the unit and emoji that name
    // was last saved with, so picking a suggestion restores those too. Derived from the lists
    // already in memory — no extra reads.
    val itemSuggestions: StateFlow<List<GroceryItem>> = rawLists.map { lists ->
        lists.flatMap { it.items }
            .filter { it.itemName.isNotBlank() }
            .groupBy { it.itemName.trim().lowercase() }
            .values
            .sortedByDescending { it.size }
            .map { occurrences -> occurrences.first().copy(isCollected = false) }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _selectedListId = MutableStateFlow<String?>(null)
    val selectedListId: StateFlow<String?> = _selectedListId.asStateFlow()

    // Exposed so DashboardScreen can fold this into the same bottom-nav visibility
    // calculation it already uses for selectedListId, instead of the nav bar being driven
    // by state that's private to CurrentListsScreen.
    private val _isCreatingList = MutableStateFlow(false)
    val isCreatingList: StateFlow<Boolean> = _isCreatingList.asStateFlow()

    // What the typed prompt was understood as, pre-filled into the create screen so the user can
    // review and fix it before saving. Null means "start from a blank form".
    private val _createDraft = MutableStateFlow<ParsedListPrompt?>(null)
    val createDraft: StateFlow<ParsedListPrompt?> = _createDraft.asStateFlow()

    fun setCreatingList(creating: Boolean) {
        // Cleared on open rather than on close: the create screen animates out while still
        // composed, so clearing it on close would play that animation against emptied fields.
        if (creating) _createDraft.value = null
        _isCreatingList.value = creating
    }

    /** Opens the create screen pre-filled with whatever [ListPromptParser] understood. */
    fun startCreatingFromPrompt(parsed: ParsedListPrompt) {
        _createDraft.value = parsed
        _isCreatingList.value = true
    }

    fun addNewList(context: Context, shopName: String, date: Long?, items: List<GroceryItem>, reminderTimeSlot: String = "") {
        viewModelScope.launch {
            val user = authRepository.currentUser.first() ?: return@launch
            val newList = GroceryList(
                userId = user.uid,
                shopName = shopName,
                targetDate = date,
                status = "active",
                items = items.map { if (it.itemId.isEmpty()) it.copy(itemId = UUID.randomUUID().toString()) else it },
                reminderTimeSlot = reminderTimeSlot
            )
            val result = groceryRepository.addGroceryList(newList)
            // Schedule against the persisted list, not `newList`: addGroceryList assigns its
            // own Firestore document ID and discards whatever listId `newList` had, so
            // scheduling against `newList` would tag the reminder with an ID that never
            // matches the saved list — later cancel/update calls (and the notification's own
            // deep link) look up the real ID and never find it.
            result.getOrNull()?.let { savedList ->
                if (user.notificationsEnabled && reminderTimeSlot.isNotEmpty()) {
                    val (hour, minute) = user.reminderHourMinute(reminderTimeSlot)
                    NotificationScheduler.scheduleReminder(context, savedList, hour, minute)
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

    fun editItem(listId: String, itemId: String, name: String, quantity: Double, unit: String, emoji: String) {
        viewModelScope.launch {
            val list = rawLists.value.find { it.listId == listId } ?: return@launch
            val updatedItems = list.items.map {
                if (it.itemId == itemId) {
                    it.copy(itemName = name, quantity = quantity.coerceIn(1.0, 9999.0), scaleUnit = unit, emoji = emoji)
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

    fun deleteList(context: Context, listId: String) {
        viewModelScope.launch {
            groceryRepository.deleteGroceryList(listId)
            NotificationScheduler.cancelReminder(context, listId)
        }
    }

    fun updateListDetails(context: Context, listId: String, name: String, date: Long?, reminderTimeSlot: String = "") {
        viewModelScope.launch {
            val list = rawLists.value.find { it.listId == listId } ?: return@launch
            val updatedList = list.copy(shopName = name, targetDate = date, reminderTimeSlot = reminderTimeSlot)
            val result = groceryRepository.updateGroceryList(updatedList)
            if (result.isSuccess) {
                val user = authRepository.currentUser.first()
                if (user?.notificationsEnabled == true && date != null && reminderTimeSlot.isNotEmpty()) {
                    val (hour, minute) = user.reminderHourMinute(reminderTimeSlot)
                    NotificationScheduler.scheduleReminder(context, updatedList, hour, minute)
                } else {
                    NotificationScheduler.cancelReminder(context, listId)
                }
            }
        }
    }

    // Copies `list` into the Favourites section as a reusable, unchecked template.
    // The original list is untouched; the copy persists until removeFavourite is called.
    fun addToFavourites(list: GroceryList) {
        viewModelScope.launch {
            val alreadyFavourited = rawLists.value.any { it.sourceListId == list.listId }
            if (alreadyFavourited) return@launch
            val favourite = list.copy(
                listId = UUID.randomUUID().toString(),
                items = list.items.map { it.copy(itemId = UUID.randomUUID().toString(), isCollected = false) },
                isFavourite = true,
                sourceListId = list.listId
            )
            groceryRepository.addGroceryList(favourite)
        }
    }

    fun removeFavourite(favouriteListId: String) {
        viewModelScope.launch {
            groceryRepository.deleteGroceryList(favouriteListId)
        }
    }

    fun rolloverList(expiredList: GroceryList) {
        viewModelScope.launch {
            val user = authRepository.currentUser.first() ?: return@launch
            // No date is assumed on reuse (matches a freshly created list with no date
            // picked): stamping "now" here used to silently drop the reminder whenever the
            // preferred time slot for today had already passed, with no indication to the
            // user that it hadn't been scheduled. Leaving it unset shows "No date set" and
            // schedules nothing, which is honest; the user can set a real date via Edit List.
            val newList = GroceryList(
                userId = user.uid,
                shopName = expiredList.shopName,
                targetDate = null,
                status = "active",
                items = expiredList.items.map { it.copy(itemId = UUID.randomUUID().toString(), isCollected = false) }
            )
            groceryRepository.addGroceryList(newList)
        }
    }

    // Re-applies reminders for every active list against its own reminderTimeSlot (if any)
    // and the user's current per-slot clock times. Called on the global enable/disable
    // toggle, and again whenever a per-slot time is edited in Settings so already-scheduled
    // reminders pick up the new time.
    fun applyReminderSettings(context: Context, enabled: Boolean) {
        viewModelScope.launch {
            val user = authRepository.currentUser.first() ?: return@launch
            uiState.value.activeLists.forEach { list ->
                if (enabled && list.reminderTimeSlot.isNotEmpty() && list.targetDate != null) {
                    val (hour, minute) = user.reminderHourMinute(list.reminderTimeSlot)
                    NotificationScheduler.scheduleReminder(context, list, hour, minute)
                } else {
                    NotificationScheduler.cancelReminder(context, list.listId)
                }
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

    // Compose's DatePicker reports the day being validated as a UTC-midnight timestamp
    // (see SelectableDates.isSelectableDate), not a local-timezone one. Comparing that
    // against local-timezone midnight (getTodayMidnight) rejects "today" as unselectable
    // for any timezone behind UTC. Anchoring "today" onto the same UTC-midnight frame the
    // picker itself uses keeps the two comparable regardless of device timezone.
    private fun getTodayMidnightUtc(): Long {
        val local = Calendar.getInstance()
        val utc = Calendar.getInstance(java.util.TimeZone.getTimeZone("UTC"))
        utc.clear()
        utc.set(local.get(Calendar.YEAR), local.get(Calendar.MONTH), local.get(Calendar.DAY_OF_MONTH), 0, 0, 0)
        return utc.timeInMillis
    }

    fun validateDate(utcDateMillis: Long): Boolean {
        return utcDateMillis >= getTodayMidnightUtc()
    }

    fun selectList(id: String?) {
        _selectedListId.value = id
    }

    fun clearSelectedList() {
        _selectedListId.value = null
    }
}
