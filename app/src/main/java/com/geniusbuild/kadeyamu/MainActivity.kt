package com.geniusbuild.kadeyamu

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.WifiOff
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.text.style.TextAlign
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navDeepLink
import com.geniusbuild.kadeyamu.ui.DashboardScreen
import com.geniusbuild.kadeyamu.ui.auth.*
import com.geniusbuild.kadeyamu.ui.list.ListViewModel
import com.geniusbuild.kadeyamu.ui.navigation.Screen
import com.geniusbuild.kadeyamu.ui.profile.ProfileViewModel
import com.geniusbuild.kadeyamu.ui.theme.KadeYamuTheme
import com.geniusbuild.kadeyamu.utils.NetworkObserver

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            KadeYamuTheme {
                KadeYamuApp()
            }
        }
    }
}

@Composable
fun KadeYamuApp() {
    val context = LocalContext.current
    val networkObserver = remember { NetworkObserver(context) }
    val networkStatus by networkObserver.observe.collectAsState(initial = NetworkObserver.Status.Available)
    
    val navController = rememberNavController()
    val authViewModel: AuthViewModel = viewModel()
    val listViewModel: ListViewModel = viewModel()
    val profileViewModel: ProfileViewModel = viewModel()
    
    val authState by authViewModel.authState.collectAsState()
    val userProfile by profileViewModel.userProfile.collectAsState()
    val themeMode = userProfile?.themePreference ?: "system"

    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    KadeYamuTheme(themeMode = themeMode) {
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = MaterialTheme.colorScheme.background
        ) {
            Box(modifier = Modifier.fillMaxSize()) {
                NavHost(navController = navController, startDestination = Screen.Splash.route) {
                    composable(Screen.Splash.route) {
                        SplashScreen(
                            authState = authState,
                            onNavigateToDashboard = {
                                navController.navigate(Screen.Dashboard.route) {
                                    popUpTo(Screen.Splash.route) { inclusive = true }
                                }
                            },
                            onNavigateToGetStarted = {
                                navController.navigate(Screen.GetStarted.route) {
                                    popUpTo(Screen.Splash.route) { inclusive = true }
                                }
                            }
                        )
                    }
                    composable(Screen.GetStarted.route) {
                        GetStartedScreen(
                            onLoginClick = { navController.navigate(Screen.Login.route) },
                            onRegisterClick = { navController.navigate(Screen.Register.route) }
                        )
                    }
                    composable(Screen.Login.route) {
                        LoginScreen(
                            viewModel = authViewModel,
                            onAuthSuccess = {
                                navController.navigate(Screen.Dashboard.route) {
                                    popUpTo(Screen.GetStarted.route) { inclusive = true }
                                }
                            },
                            onBack = { navController.popBackStack() },
                            onForgotPasswordClick = { navController.navigate(Screen.ForgotPassword.route) }
                        )
                    }
                    composable(Screen.ForgotPassword.route) {
                        ForgotPasswordScreen(
                            viewModel = authViewModel,
                            onBack = { navController.popBackStack() }
                        )
                    }
                    composable(Screen.Register.route) {
                        RegisterScreen(
                            viewModel = authViewModel,
                            onAuthSuccess = {
                                navController.navigate(Screen.Dashboard.route) {
                                    popUpTo(Screen.GetStarted.route) { inclusive = true }
                                }
                            },
                            onBack = { navController.popBackStack() }
                        )
                    }
                    composable(
                        route = Screen.Dashboard.route,
                        deepLinks = listOf(
                            navDeepLink { uriPattern = "kadeyamu://list/{listId}" }
                        )
                    ) { backStackEntry ->
                        val listId = backStackEntry.arguments?.getString("listId")
                        LaunchedEffect(listId) {
                            if (listId != null) {
                                listViewModel.selectList(listId)
                            }
                        }
                        DashboardScreen(
                            listViewModel = listViewModel,
                            profileViewModel = profileViewModel,
                            onLogout = {
                                authViewModel.logout()
                                navController.navigate(Screen.GetStarted.route) {
                                    popUpTo(Screen.Dashboard.route) { inclusive = true }
                                }
                            },
                            onShowSnackbar = { message, actionLabel, onAction ->
                                scope.launch {
                                    snackbarHostState.currentSnackbarData?.dismiss()
                                    // Use Indefinite + manual delay to perfectly match our 5s undo window
                                    val snackbarJob = scope.launch {
                                        val result = snackbarHostState.showSnackbar(
                                            message = message,
                                            actionLabel = actionLabel,
                                            duration = SnackbarDuration.Indefinite
                                        )
                                        if (result == SnackbarResult.ActionPerformed) {
                                            onAction()
                                        }
                                    }
                                    delay(5000)
                                    snackbarJob.cancel()
                                    snackbarHostState.currentSnackbarData?.dismiss()
                                }
                            }
                        )
                    }
                }

                // Global Snackbar Host - Positioned above the Bottom Nav Bar area
                SnackbarHost(
                    hostState = snackbarHostState,
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(bottom = 100.dp) // Leave room for the ModernBottomNavBar pill
                )

                if (networkStatus == NetworkObserver.Status.Unavailable) {
                    NoInternetDialog()
                }
            }
        }
    }
}

@Composable
fun NoInternetDialog() {
    AlertDialog(
        onDismissRequest = { /* Modal - cannot dismiss without internet */ },
        icon = {
            Icon(
                imageVector = Icons.Default.WifiOff,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.error,
                modifier = Modifier.size(48.dp)
            )
        },
        title = {
            Text(
                "No Internet Connection",
                style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold)
            )
        },
        text = {
            Text(
                "Kade Yamu needs an active internet connection to sync your grocery lists. Please check your settings and try again.",
                style = MaterialTheme.typography.bodyMedium
            )
        },
        confirmButton = {
            Button(
                onClick = { /* Just a re-trigger - state handles dismissal */ }
            ) {
                Text("Try Again")
            }
        },
        containerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
        shape = MaterialTheme.shapes.extraLarge
    )
}
