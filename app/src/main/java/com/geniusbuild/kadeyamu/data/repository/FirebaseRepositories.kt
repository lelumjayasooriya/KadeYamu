package com.geniusbuild.kadeyamu.data.repository

import android.util.Log
import com.geniusbuild.kadeyamu.data.model.GroceryItem
import com.geniusbuild.kadeyamu.data.model.GroceryList
import com.geniusbuild.kadeyamu.data.model.UserProfile
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseAuthRecentLoginRequiredException
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.toObject
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class FirebaseAuthRepository : AuthRepository {
    private val auth = FirebaseAuth.getInstance()
    private val firestore = FirebaseFirestore.getInstance()

    override val currentUser: Flow<UserProfile?> = callbackFlow {
        val listener = FirebaseAuth.AuthStateListener { firebaseAuth ->
            val user = firebaseAuth.currentUser
            trySend(user)
        }
        auth.addAuthStateListener(listener)
        awaitClose { auth.removeAuthStateListener(listener) }
    }.flatMapLatest { firebaseUser ->
        if (firebaseUser == null) {
            flowOf(null)
        } else {
            Log.d("FirebaseAuthRepo", "Fetching profile for UID: ${firebaseUser.uid}")
            firestore.collection("users").document(firebaseUser.uid)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObject<UserProfile>() ?: UserProfile(uid = firebaseUser.uid, email = firebaseUser.email ?: "")
                }
        }
    }

    override suspend fun login(email: String, password: String): Result<UserProfile> {
        return try {
            val result = auth.signInWithEmailAndPassword(email, password).await()
            val user = result.user ?: throw Exception("User not found")
            val profile = firestore.collection("users").document(user.uid).get().await().toObject<UserProfile>()
                ?: UserProfile(uid = user.uid, email = email)
            Result.success(profile)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    override suspend fun register(name: String, email: String, password: String): Result<UserProfile> {
        return try {
            val result = auth.createUserWithEmailAndPassword(email, password).await()
            val user = result.user ?: throw Exception("User creation failed")
            val profile = UserProfile(uid = user.uid, name = name, email = email)
            firestore.collection("users").document(user.uid).set(profile).await()
            Result.success(profile)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    override suspend fun logout() {
        auth.signOut()
    }

    override suspend fun updateProfile(name: String): Result<Unit> {
        return try {
            val uid = auth.currentUser?.uid ?: throw Exception("Not authenticated")
            firestore.collection("users").document(uid).update("name", name).await()
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    override suspend fun updateFavoriteStores(stores: List<String>): Result<Unit> {
        return try {
            val uid = auth.currentUser?.uid ?: throw Exception("Not authenticated")
            firestore.collection("users").document(uid).update("favoriteStores", stores).await()
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    override suspend fun updateThemePreference(theme: String): Result<Unit> {
        return try {
            val uid = auth.currentUser?.uid ?: throw Exception("Not authenticated")
            firestore.collection("users").document(uid).update("themePreference", theme).await()
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    override suspend fun updateNotificationSettings(enabled: Boolean, timeSlot: String): Result<Unit> {
        return try {
            val uid = auth.currentUser?.uid ?: throw Exception("Not authenticated")
            firestore.collection("users").document(uid).update(
                mapOf(
                    "notificationsEnabled" to enabled,
                    "preferredTimeSlot" to timeSlot
                )
            ).await()
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    override suspend fun sendPasswordResetEmail(email: String): Result<Unit> {
        return try {
            auth.sendPasswordResetEmail(email).await()
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    override suspend fun updatePassword(newPassword: String): Result<Unit> {
        return try {
            val user = auth.currentUser ?: throw Exception("Not authenticated")
            user.updatePassword(newPassword).await()
            Result.success(Unit)
        } catch (e: FirebaseAuthRecentLoginRequiredException) {
            Result.failure(Exception("For security, please log out and log back in before changing your password."))
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}

class FirebaseGroceryRepository : GroceryRepository {
    private val firestore = FirebaseFirestore.getInstance()

    override fun getGroceryLists(userId: String): Flow<List<GroceryList>> {
        return firestore.collection("groceryLists")
            .whereEqualTo("userId", userId)
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects(GroceryList::class.java)
            }
    }

    override suspend fun addGroceryList(list: GroceryList): Result<GroceryList> {
        return try {
            val ref = firestore.collection("groceryLists").document()
            val listWithId = list.copy(listId = ref.id)
            ref.set(listWithId).await()
            Result.success(listWithId)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    override suspend fun updateGroceryList(list: GroceryList): Result<Unit> {
        return try {
            if (list.listId.isEmpty()) throw Exception("List ID is empty")
            firestore.collection("groceryLists").document(list.listId).set(list).await()
            Result.success(Unit)
        } catch (e: Exception) {
            Log.e("FirebaseGroceryRepo", "Error updating list: ${e.message}")
            Result.failure(e)
        }
    }

    override suspend fun deleteGroceryList(listId: String): Result<Unit> {
        return try {
            firestore.collection("groceryLists").document(listId).delete().await()
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}
