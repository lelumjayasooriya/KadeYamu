package com.geniusbuild.kadeyamu.data.repository

import com.geniusbuild.kadeyamu.data.model.GroceryList
import com.geniusbuild.kadeyamu.data.model.UserProfile
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import java.util.UUID

interface AuthRepository {
    val currentUser: Flow<UserProfile?>
    suspend fun login(email: String, password: String): Result<UserProfile>
    suspend fun register(name: String, email: String, password: String): Result<UserProfile>
    suspend fun logout()
    suspend fun updateProfile(name: String): Result<Unit>
    suspend fun updateFavoriteStores(stores: List<String>): Result<Unit>
    suspend fun updateThemePreference(theme: String): Result<Unit>
    suspend fun updateNotificationSettings(enabled: Boolean, timeSlot: String): Result<Unit>
    suspend fun sendPasswordResetEmail(email: String): Result<Unit>
    suspend fun updatePassword(newPassword: String): Result<Unit>
}

interface GroceryRepository {
    fun getGroceryLists(userId: String): Flow<List<GroceryList>>
    suspend fun addGroceryList(list: GroceryList): Result<GroceryList>
    suspend fun updateGroceryList(list: GroceryList): Result<Unit>
    suspend fun deleteGroceryList(listId: String): Result<Unit>
}

class InMemoryAuthRepository : AuthRepository {
    private val _currentUser = MutableStateFlow<UserProfile?>(null)
    override val currentUser: Flow<UserProfile?> = _currentUser.asStateFlow()

    override suspend fun login(email: String, password: String): Result<UserProfile> {
        val user = UserProfile(uid = UUID.randomUUID().toString(), name = "Dummy User", email = email, favoriteStores = listOf("Keells", "Cargills"))
        _currentUser.value = user
        return Result.success(user)
    }

    override suspend fun register(name: String, email: String, password: String): Result<UserProfile> {
        val user = UserProfile(uid = UUID.randomUUID().toString(), name = name, email = email)
        _currentUser.value = user
        return Result.success(user)
    }

    override suspend fun logout() {
        _currentUser.value = null
    }

    override suspend fun updateProfile(name: String): Result<Unit> {
        _currentUser.value = _currentUser.value?.copy(name = name)
        return Result.success(Unit)
    }

    override suspend fun updateFavoriteStores(stores: List<String>): Result<Unit> {
        _currentUser.value = _currentUser.value?.copy(favoriteStores = stores)
        return Result.success(Unit)
    }

    override suspend fun updateThemePreference(theme: String): Result<Unit> {
        _currentUser.value = _currentUser.value?.copy(themePreference = theme)
        return Result.success(Unit)
    }

    override suspend fun updateNotificationSettings(enabled: Boolean, timeSlot: String): Result<Unit> {
        _currentUser.value = _currentUser.value?.copy(
            notificationsEnabled = enabled,
            preferredTimeSlot = timeSlot
        )
        return Result.success(Unit)
    }

    override suspend fun sendPasswordResetEmail(email: String): Result<Unit> {
        return Result.success(Unit)
    }

    override suspend fun updatePassword(newPassword: String): Result<Unit> {
        return Result.success(Unit)
    }
}

class InMemoryGroceryRepository : GroceryRepository {
    private val _lists = MutableStateFlow<List<GroceryList>>(emptyList())

    override fun getGroceryLists(userId: String): Flow<List<GroceryList>> {
        return _lists.asStateFlow().map { it.filter { list -> list.userId == userId } }
    }

    override suspend fun addGroceryList(list: GroceryList): Result<GroceryList> {
        val newList = list.copy(listId = if (list.listId.isEmpty()) UUID.randomUUID().toString() else list.listId)
        _lists.value = _lists.value + newList
        return Result.success(newList)
    }

    override suspend fun updateGroceryList(list: GroceryList): Result<Unit> {
        _lists.value = _lists.value.map { if (it.listId == list.listId) list else it }
        return Result.success(Unit)
    }

    override suspend fun deleteGroceryList(listId: String): Result<Unit> {
        _lists.value = _lists.value.filter { it.listId != listId }
        return Result.success(Unit)
    }
}
