package com.geniusbuild.kadeyamu.ui.navigation

import com.geniusbuild.kadeyamu.R

sealed class Screen(val route: String) {
    object Splash : Screen("splash")
    object GetStarted : Screen("get_started")
    object Login : Screen("login")
    object Register : Screen("register")
    object ForgotPassword : Screen("forgot_password")
    object Onboarding : Screen("onboarding")
    object Dashboard : Screen("dashboard")
}

sealed class Tab(val route: String, val labelRes: Int) {
    object CurrentLists : Tab("current_lists", R.string.tab_lists)
    object OldLists : Tab("old_lists", R.string.tab_history)
    object Settings : Tab("settings", R.string.tab_settings)
}
