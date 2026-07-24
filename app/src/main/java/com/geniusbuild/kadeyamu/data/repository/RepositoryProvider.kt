package com.geniusbuild.kadeyamu.data.repository

object RepositoryProvider {
    val authRepository: AuthRepository by lazy { FirebaseAuthRepository() }
    val groceryRepository: GroceryRepository by lazy { FirebaseGroceryRepository() }
}
