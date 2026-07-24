package com.geniusbuild.kadeyamu.ui.navigation

sealed class Screen(val route: String) {
    object Splash : Screen("splash")
    object GetStarted : Screen("get_started")
    object Login : Screen("login")
    object Register : Screen("register")
    object ForgotPassword : Screen("forgot_password")
    object Dashboard : Screen("dashboard")
}

sealed class Tab(val route: String, val label: String) {
    object CurrentLists : Tab("current_lists", "Current")
    object OldLists : Tab("old_lists", "History")
    object Settings : Tab("settings", "Settings")
}
