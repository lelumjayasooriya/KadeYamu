package com.geniusbuild.kadeyamu.data.model

import com.google.firebase.firestore.PropertyName

data class UserProfile(
    val uid: String = "",
    val name: String = "",
    val email: String = "",
    val favoriteStores: List<String> = emptyList(),
    val notificationsEnabled: Boolean = false,
    // Per-slot clock times ("HH:mm", 24h), user-adjustable in Settings. A list's
    // reminderTimeSlot picks one of these slots; the actual notification fires at
    // whatever time is currently configured here for that slot.
    val morningReminderTime: String = "08:00",
    val afternoonReminderTime: String = "13:00",
    val eveningReminderTime: String = "16:00",
    val nightReminderTime: String = "18:00",
    // Defaults to true so existing accounts (whose Firestore docs lack this field)
    // never see the first-run onboarding; brand-new profiles are written with false
    // explicitly and flip to true when the user finishes onboarding.
    val onboardingCompleted: Boolean = true
)

/** Resolves the "HH:mm" clock time currently configured for [slot] ("Morning"/"Afternoon"/"Evening"/"Night"). */
fun UserProfile.reminderTimeFor(slot: String): String = when (slot) {
    "Afternoon" -> afternoonReminderTime
    "Evening" -> eveningReminderTime
    "Night" -> nightReminderTime
    else -> morningReminderTime
}

/** Parses [reminderTimeFor] into an (hour, minute) pair, falling back to 8:00 on malformed input. */
fun UserProfile.reminderHourMinute(slot: String): Pair<Int, Int> {
    val parts = reminderTimeFor(slot).split(":")
    val hour = parts.getOrNull(0)?.toIntOrNull()?.coerceIn(0, 23) ?: 8
    val minute = parts.getOrNull(1)?.toIntOrNull()?.coerceIn(0, 59) ?: 0
    return hour to minute
}

data class GroceryItem(
    val itemId: String = "",
    val itemName: String = "",
    val quantity: Double = 0.0,
    val scaleUnit: String = "pcs", // pcs, kg, g, lbs, ltr
    // Empty for items saved before this field existed — callers should fall back
    // to EmojiSuggester.suggest(itemName) when displaying those.
    val emoji: String = "",
    @get:PropertyName("isCollected")
    @set:PropertyName("isCollected")
    var isCollected: Boolean = false
)

data class GroceryList(
    val listId: String = "",
    val userId: String = "",
    val shopName: String = "",
    // Null means no shopping date was set for this list — it's optional at creation time.
    val targetDate: Long? = null,
    val status: String = "active", // active, expired
    val items: List<GroceryItem> = emptyList(),
    @get:PropertyName("isFavourite")
    @set:PropertyName("isFavourite")
    var isFavourite: Boolean = false,
    // listId of the current/history list this favourite was copied from, so the
    // heart toggle on the original can find and remove its favourite copy again.
    // Empty for lists that aren't favourite copies.
    val sourceListId: String = "",
    // "", "Morning", "Afternoon", "Evening" or "Night". Empty means no reminder is
    // scheduled for this list — picking a slot at create/edit time is optional.
    val reminderTimeSlot: String = ""
)
