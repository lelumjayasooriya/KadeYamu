package com.geniusbuild.kadeyamu.data.repository

import android.util.Log
import com.geniusbuild.kadeyamu.data.model.GroceryItem
import com.geniusbuild.kadeyamu.data.model.GroceryList
import com.geniusbuild.kadeyamu.data.model.UserProfile
import com.google.firebase.auth.EmailAuthProvider
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseAuthRecentLoginRequiredException
import com.google.firebase.auth.GoogleAuthProvider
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
                    // A doc that exists but is missing this field is a legacy account (toObject
                    // fills it with the model's true default). A doc that doesn't exist at all is
                    // never a legacy account, only a brand-new one whose profile write from
                    // register()/signInWithGoogle() hasn't landed yet — defaulting that case to
                    // onboardingCompleted=true would momentarily skip onboarding for it.
                    snapshot.toObject<UserProfile>() ?: UserProfile(
                        uid = firebaseUser.uid,
                        email = firebaseUser.email ?: "",
                        onboardingCompleted = false
                    )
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
            val profile = UserProfile(uid = user.uid, name = name, email = email, onboardingCompleted = false)
            firestore.collection("users").document(user.uid).set(profile).await()
            Result.success(profile)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    override suspend fun signInWithGoogle(idToken: String): Result<UserProfile> {
        return try {
            val credential = GoogleAuthProvider.getCredential(idToken, null)
            val result = auth.signInWithCredential(credential).await()
            val firebaseUser = result.user ?: throw Exception("Google sign-in failed")
            val docRef = firestore.collection("users").document(firebaseUser.uid)
            val existingProfile = docRef.get().await().toObject<UserProfile>()
            val profile = existingProfile ?: UserProfile(
                uid = firebaseUser.uid,
                name = firebaseUser.displayName ?: "",
                email = firebaseUser.email ?: "",
                onboardingCompleted = false
            ).also { docRef.set(it).await() }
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

    override suspend fun updateNotificationsEnabled(enabled: Boolean): Result<Unit> {
        return try {
            val uid = auth.currentUser?.uid ?: throw Exception("Not authenticated")
            firestore.collection("users").document(uid).update("notificationsEnabled", enabled).await()
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    override suspend fun updateReminderTime(slot: String, time: String): Result<Unit> {
        return try {
            val uid = auth.currentUser?.uid ?: throw Exception("Not authenticated")
            val field = when (slot) {
                "Afternoon" -> "afternoonReminderTime"
                "Evening" -> "eveningReminderTime"
                "Night" -> "nightReminderTime"
                else -> "morningReminderTime"
            }
            firestore.collection("users").document(uid).update(field, time).await()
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

    override fun hasPasswordProvider(): Boolean {
        val user = auth.currentUser ?: return false
        return user.providerData.any { it.providerId == EmailAuthProvider.PROVIDER_ID }
    }

    override suspend fun setOnboardingCompleted(): Result<Unit> {
        return try {
            val uid = auth.currentUser?.uid ?: throw Exception("Not authenticated")
            firestore.collection("users").document(uid).update("onboardingCompleted", true).await()
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    override suspend fun deleteAccount(password: String?, googleIdToken: String?): Result<Unit> {
        return try {
            val user = auth.currentUser ?: throw Exception("Not authenticated")
            val uid = user.uid

            // Firebase requires a recent sign-in before destructive account operations,
            // so re-authenticate up front rather than reacting to the recent-login error.
            when {
                password != null -> {
                    val email = user.email ?: throw Exception("No email on account")
                    user.reauthenticate(EmailAuthProvider.getCredential(email, password)).await()
                }
                googleIdToken != null -> {
                    user.reauthenticate(GoogleAuthProvider.getCredential(googleIdToken, null)).await()
                }
                else -> throw Exception("Re-authentication credential required")
            }

            // Delete data while still authenticated (Firestore rules need the uid),
            // then the auth account last. Chunked to stay under the 500-write batch limit.
            val listDocs = firestore.collection("groceryLists")
                .whereEqualTo("userId", uid)
                .get().await().documents
            val userDoc = firestore.collection("users").document(uid)
            (listDocs.map { it.reference } + userDoc).chunked(450).forEach { chunk ->
                val batch = firestore.batch()
                chunk.forEach { batch.delete(it) }
                batch.commit().await()
            }

            // Firestore data is already gone at this point, so this step is the only
            // one left to complete the deletion. Retry it a few times before giving up:
            // a transient failure here (network drop, brief re-auth hiccup) would otherwise
            // leave the account logged-in with all its data wiped and no way to tell.
            var lastError: Exception? = null
            repeat(3) { attempt ->
                try {
                    user.delete().await()
                    return Result.success(Unit)
                } catch (e: Exception) {
                    lastError = e
                    if (attempt < 2) kotlinx.coroutines.delay(1000L * (attempt + 1))
                }
            }
            throw Exception(
                "Your account data was deleted, but we couldn't finish removing your login. Please try deleting your account again.",
                lastError
            )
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
