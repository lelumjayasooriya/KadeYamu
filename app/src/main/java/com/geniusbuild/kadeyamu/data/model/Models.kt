package com.geniusbuild.kadeyamu.data.model

import com.google.firebase.firestore.PropertyName

data class UserProfile(
    val uid: String = "",
    val name: String = "",
    val email: String = "",
    val favoriteStores: List<String> = emptyList(),
    val themePreference: String = "system", // system, light, dark
    val notificationsEnabled: Boolean = false,
    val preferredTimeSlot: String = "Morning" // Morning, Afternoon, Evening, Night
)

data class GroceryItem(
    val itemId: String = "",
    val itemName: String = "",
    val quantity: Double = 0.0,
    val scaleUnit: String = "pcs", // pcs, kg, g, lbs, ltr
    @get:PropertyName("isCollected")
    @set:PropertyName("isCollected")
    var isCollected: Boolean = false
)

data class GroceryList(
    val listId: String = "",
    val userId: String = "",
    val shopName: String = "",
    val targetDate: Long = 0L,
    val status: String = "active", // active, expired
    val items: List<GroceryItem> = emptyList()
)
