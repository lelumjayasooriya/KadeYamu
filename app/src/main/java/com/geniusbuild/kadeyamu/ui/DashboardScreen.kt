package com.geniusbuild.kadeyamu.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.geniusbuild.kadeyamu.ui.components.AddListButton
import com.geniusbuild.kadeyamu.ui.components.ListPromptField
import com.geniusbuild.kadeyamu.ui.components.ModernBottomNavBar
import com.geniusbuild.kadeyamu.ui.list.CurrentListsScreen
import com.geniusbuild.kadeyamu.ui.list.ListViewModel
import com.geniusbuild.kadeyamu.ui.list.OldListsScreen
import com.geniusbuild.kadeyamu.ui.navigation.Tab
import com.geniusbuild.kadeyamu.ui.profile.SettingsScreen
import com.geniusbuild.kadeyamu.ui.profile.ProfileViewModel
import com.geniusbuild.kadeyamu.utils.ListPromptParser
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
    val isCreatingList by listViewModel.isCreatingList.collectAsState()
    var promptText by remember { mutableStateOf("") }

    // A selected list only makes sense while its tab is on screen. Without this, leaving
    // via History/Settings and tapping back into Lists would reopen whatever detail view
    // was last showing instead of the list overview.
    LaunchedEffect(pagerState) {
        snapshotFlow { pagerState.currentPage }
            .collect { page ->
                if (tabs.getOrNull(page) != Tab.CurrentLists) {
                    listViewModel.clearSelectedList()
                }
            }
    }

    // Use derivedStateOf for smooth, performant visibility calculation
    val showNavBar by remember(pagerState.currentPage, selectedListId, isCreatingList) {
        derivedStateOf {
            (tabs.getOrNull(pagerState.currentPage) != Tab.CurrentLists || selectedListId == null) &&
                !isCreatingList
        }
    }
    // "+ List" is only meaningful on the Lists tab itself, unlike the nav bar which stays
    // visible everywhere - showing it on History/Settings would just overlap their content.
    val showAddButton by remember(pagerState.currentPage, showNavBar) {
        derivedStateOf {
            showNavBar && tabs.getOrNull(pagerState.currentPage) == Tab.CurrentLists
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        HorizontalPager(
            state = pagerState,
            modifier = Modifier.fillMaxSize(),
            beyondViewportPageCount = 2,
            // Swiping over list content to change tabs fought with the swipe-to-delete
            // gesture on list cards, occasionally deleting a list the user meant to page
            // past. Tabs are switched via the bottom nav bar (tap or its own drag) instead.
            userScrollEnabled = false
        ) { page ->
            when (tabs[page]) {
                Tab.CurrentLists -> {
                    CurrentListsScreen(
                        listViewModel, 
                        profileViewModel, 
                        onShowSnackbar,
                        onNavigateToHistory = {
                            scope.launch {
                                pagerState.scrollToPage(tabs.indexOf(Tab.OldLists))
                            }
                        }
                    )
                }
                Tab.OldLists -> {
                    OldListsScreen(
                        listViewModel,
                        onNavigateToCurrent = {
                            scope.launch {
                                pagerState.scrollToPage(0)
                            }
                        },
                        onShowSnackbar = onShowSnackbar
                    )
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
            modifier = Modifier.align(Alignment.BottomCenter)
        ) {
            ModernBottomNavBar(
                pagerState = pagerState,
                onTabSelected = { tab ->
                    scope.launch {
                        // scrollToPage (not animateScrollToPage): a tap on a non-adjacent tab
                        // (e.g. Lists -> Settings) would otherwise animate the pager through
                        // the History page in between, which briefly flashes History's
                        // indicator as "selected" since its highlight tracks the live scroll
                        // offset - a jump should land directly on the target tab instead.
                        pagerState.scrollToPage(tabs.indexOf(tab))
                    }
                }
            )
        }

        // The type-a-list field and "+ List" float together above the nav bar, and slide/fade in
        // from the right (rather than just vanishing) whenever another tab is opened.
        AnimatedVisibility(
            visible = showAddButton,
            enter = slideInHorizontally(initialOffsetX = { it }) + fadeIn(),
            exit = slideOutHorizontally(targetOffsetX = { it }) + fadeOut(),
            modifier = Modifier.align(Alignment.BottomCenter)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    // max(navigation bar, IME) so the row clears the keyboard while it is open and
                    // the navigation bar while it isn't. Applying both paddings would stack them.
                    .windowInsetsPadding(WindowInsets.navigationBars.union(WindowInsets.ime))
                    .padding(horizontal = 16.dp)
                    .padding(bottom = 88.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ListPromptField(
                    value = promptText,
                    onValueChange = { promptText = it },
                    onSubmit = {
                        listViewModel.startCreatingFromPrompt(ListPromptParser.parse(promptText))
                        promptText = ""
                    },
                    modifier = Modifier.weight(1f)
                )
                AddListButton(onClick = { listViewModel.setCreatingList(true) })
            }
        }
    }
}
