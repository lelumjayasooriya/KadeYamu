package com.geniusbuild.kadeyamu.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import com.geniusbuild.kadeyamu.ui.components.ModernBottomNavBar
import com.geniusbuild.kadeyamu.ui.list.CurrentListsScreen
import com.geniusbuild.kadeyamu.ui.list.ListViewModel
import com.geniusbuild.kadeyamu.ui.list.OldListsScreen
import com.geniusbuild.kadeyamu.ui.navigation.Tab
import com.geniusbuild.kadeyamu.ui.profile.SettingsScreen
import com.geniusbuild.kadeyamu.ui.profile.ProfileViewModel
import kotlinx.coroutines.launch

@Composable
fun DashboardScreen(
    listViewModel: ListViewModel,
    profileViewModel: ProfileViewModel,
    onLogout: () -> Unit,
    onShowSnackbar: (String, String, () -> Unit) -> Unit
) {
    val tabs = listOf(Tab.CurrentLists, Tab.OldLists, Tab.Settings)
    val pagerState = rememberPagerState(pageCount = { tabs.size })
    val scope = rememberCoroutineScope()
    
    val selectedListId by listViewModel.selectedListId.collectAsState()
    
    // Use derivedStateOf for smooth, performant visibility calculation
    val showNavBar by remember(pagerState.currentPage, selectedListId) {
        derivedStateOf {
            tabs.getOrNull(pagerState.currentPage) != Tab.CurrentLists || selectedListId == null
        }
    }
    
    val isSwipeEnabled by remember(selectedListId) {
        derivedStateOf { selectedListId == null }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        HorizontalPager(
            state = pagerState,
            modifier = Modifier.fillMaxSize(),
            beyondViewportPageCount = 2,
            userScrollEnabled = isSwipeEnabled
        ) { page ->
            when (tabs[page]) {
                Tab.CurrentLists -> {
                    CurrentListsScreen(listViewModel, profileViewModel)
                }
                Tab.OldLists -> {
                    OldListsScreen(listViewModel, onNavigateToCurrent = {
                        scope.launch {
                            pagerState.animateScrollToPage(0)
                        }
                    })
                }
                Tab.Settings -> {
                    SettingsScreen(profileViewModel, listViewModel, onLogout, onShowSnackbar)
                }
            }
        }

        // Overlay the navigation bar to allow content to scroll behind it
        AnimatedVisibility(
            visible = showNavBar,
            enter = slideInVertically(initialOffsetY = { it }),
            exit = slideOutVertically(targetOffsetY = { it }),
            modifier = Modifier.align(androidx.compose.ui.Alignment.BottomCenter)
        ) {
            ModernBottomNavBar(
                pagerState = pagerState,
                onTabSelected = { tab ->
                    scope.launch {
                        pagerState.animateScrollToPage(tabs.indexOf(tab))
                    }
                }
            )
        }
    }
}
