package com.geniusbuild.kadeyamu

import android.os.Bundle
import androidx.appcompat.app.AppCompatActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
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
import androidx.compose.ui.res.stringResource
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
import com.geniusbuild.kadeyamu.ui.onboarding.OnboardingScreen
import com.geniusbuild.kadeyamu.ui.profile.ProfileViewModel
import com.geniusbuild.kadeyamu.ui.theme.KadeYamuTheme
import com.geniusbuild.kadeyamu.notifications.NotificationScheduler
import com.geniusbuild.kadeyamu.utils.NetworkObserver
import com.geniusbuild.kadeyamu.utils.ThemePreferences

class MainActivity : AppCompatActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        ThemePreferences.init(this)
        enableEdgeToEdge()
        setContent {
            // KadeYamuApp applies KadeYamuTheme itself with the user's saved theme mode;
            // wrapping it again here would just apply a default-mode theme that gets overridden.
            KadeYamuApp()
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
    val themeMode by ThemePreferences.themeMode.collectAsState()

    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    // Tracks the coroutine controlling the currently visible snackbar so a newer snackbar
    // can cancel it — otherwise the older one's 5s timer keeps running and dismisses the
    // newer snackbar early, cutting its undo window short.
    val snackbarControlJob = remember { mutableStateOf<kotlinx.coroutines.Job?>(null) }

    // First-run onboarding: brand-new accounts are created with onboardingCompleted=false
    // and land on the onboarding flow instead of the dashboard until they finish it.
    // Read straight off the StateFlow rather than the captured `authState`: this runs
    // from navigation callbacks held by the NavHost graph, which is built once, so a
    // captured value can be a composition behind and send a brand-new account to the
    // dashboard instead of onboarding.
    fun postAuthDestination(): String {
        val needsOnboarding =
            (authViewModel.authState.value as? AuthState.Authenticated)?.user?.onboardingCompleted == false
        return if (needsOnboarding) Screen.Onboarding.route else Screen.Dashboard.route
    }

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
                                navController.navigate(postAuthDestination()) {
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
                                navController.navigate(postAuthDestination()) {
                                    popUpTo(Screen.GetStarted.route) { inclusive = true }
                                }
                            },
                            onBack = { navController.popBackStack() },
                            onForgotPasswordClick = { navController.navigate(Screen.ForgotPassword.route) },
                            onRegisterClick = {
                                navController.navigate(Screen.Register.route) {
                                    popUpTo(Screen.Login.route) { inclusive = true }
                                }
                            }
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
                                navController.navigate(postAuthDestination()) {
                                    popUpTo(Screen.GetStarted.route) { inclusive = true }
                                }
                            },
                            onBack = { navController.popBackStack() },
                            onLoginClick = {
                                navController.navigate(Screen.Login.route) {
                                    popUpTo(Screen.Register.route) { inclusive = true }
                                }
                            }
                        )
                    }
                    composable(Screen.Onboarding.route) {
                        OnboardingScreen(
                            profileViewModel = profileViewModel,
                            onFinished = {
                                navController.navigate(Screen.Dashboard.route) {
                                    popUpTo(Screen.Onboarding.route) { inclusive = true }
                                }
                            }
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
                        // A notification deep link lands directly on this route, skipping the
                        // Splash auth check — without this, a signed-out user gets a dead-end
                        // empty dashboard instead of the login flow.
                        LaunchedEffect(authState) {
                            if (authState is AuthState.Unauthenticated) {
                                navController.navigate(Screen.GetStarted.route) {
                                    popUpTo(Screen.Dashboard.route) { inclusive = true }
                                    launchSingleTop = true
                                }
                            }
                        }
                        DashboardScreen(
                            listViewModel = listViewModel,
                            profileViewModel = profileViewModel,
                            onLogout = {
                                authViewModel.logout()
                                NotificationScheduler.cancelAll(context)
                                navController.navigate(Screen.GetStarted.route) {
                                    popUpTo(Screen.Dashboard.route) { inclusive = true }
                                }
                            },
                            onShowSnackbar = { message, actionLabel, onAction ->
                                snackbarControlJob.value?.cancel()
                                snackbarControlJob.value = scope.launch {
                                    snackbarHostState.currentSnackbarData?.dismiss()
                                    // Use Indefinite + manual delay to perfectly match our 5s undo window
                                    val snackbarJob = launch {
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
                        // ModernBottomNavBar is itself navigationBarsPadding() + 72dp tall, so
                        // the 96dp offset has to start above the navigation bar as well —
                        // measured from the window edge it landed behind the bar on devices
                        // with 3-button navigation.
                        .navigationBarsPadding()
                        .padding(bottom = 96.dp) // Leave room for the ModernBottomNavBar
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
                stringResource(R.string.no_internet_title),
                style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold)
            )
        },
        text = {
            Text(
                stringResource(R.string.no_internet_desc),
                style = MaterialTheme.typography.bodyMedium
            )
        },
        confirmButton = {
            Button(
                onClick = { /* Just a re-trigger - state handles dismissal */ }
            ) {
                Text(stringResource(R.string.action_try_again))
            }
        },
        containerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
        shape = MaterialTheme.shapes.extraLarge
    )
}
