package com.geniusbuild.kadeyamu.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.geniusbuild.kadeyamu.ui.navigation.Tab
import kotlinx.coroutines.launch
import kotlin.math.abs

@Composable
fun ModernBottomNavBar(
    pagerState: PagerState,
    onTabSelected: (Tab) -> Unit
) {
    val items = listOf(Tab.CurrentLists, Tab.OldLists, Tab.Settings)
    val scope = rememberCoroutineScope()

    Surface(
        modifier = Modifier
            .padding(horizontal = 24.dp)
            .padding(bottom = 24.dp)
            .navigationBarsPadding()
            .fillMaxWidth()
            .height(72.dp)
            .pointerInput(Unit) {
                detectHorizontalDragGestures(
                    onDragEnd = {
                        scope.launch {
                            pagerState.animateScrollToPage(pagerState.currentPage)
                        }
                    },
                    onDragCancel = {
                        scope.launch {
                            pagerState.animateScrollToPage(pagerState.currentPage)
                        }
                    },
                    onHorizontalDrag = { _, dragAmount ->
                        scope.launch {
                            // Sensitivity: 1px drag on bar = 3px scroll on pager for faster travel
                            pagerState.scroll {
                                scrollBy(-dragAmount * 3f)
                            }
                        }
                    }
                )
            },
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.85f),
        shape = RoundedCornerShape(36.dp),
        shadowElevation = 12.dp,
        tonalElevation = 4.dp
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 12.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically
        ) {
            items.forEachIndexed { index, tab ->
                // Calculate selection progress (0.0 to 1.0) for this specific tab
                val pageOffset = pagerState.currentPage + pagerState.currentPageOffsetFraction
                val selectionProgress = (1f - abs(pageOffset - index)).coerceIn(0f, 1f)

                ModernTabItem(
                    tab = tab,
                    selectionProgress = selectionProgress,
                    onClick = { onTabSelected(tab) }
                )
            }
        }
    }
}

@Composable
fun ModernTabItem(
    tab: Tab,
    selectionProgress: Float,
    onClick: () -> Unit
) {
    val isSelected = selectionProgress > 0.5f
    
    val backgroundColor = MaterialTheme.colorScheme.primaryContainer.copy(
        alpha = selectionProgress
    )
    
    val contentColor by animateColorAsState(
        targetValue = if (isSelected) MaterialTheme.colorScheme.onPrimaryContainer 
                      else MaterialTheme.colorScheme.onSurfaceVariant,
        label = "tabContent"
    )

    Box(
        modifier = Modifier
            .height(48.dp)
            .clip(RoundedCornerShape(24.dp))
            .background(backgroundColor)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick
            )
            .padding(horizontal = 12.dp * selectionProgress + 8.dp),
        contentAlignment = Alignment.Center
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = when (tab) {
                    Tab.CurrentLists -> Icons.AutoMirrored.Filled.List
                    Tab.OldLists -> Icons.Default.History
                    Tab.Settings -> Icons.Default.Person
                },
                contentDescription = tab.label,
                tint = contentColor,
                modifier = Modifier.size(24.dp)
            )
            
            if (selectionProgress > 0.1f) {
                Text(
                    text = tab.label,
                    color = contentColor.copy(alpha = selectionProgress),
                    style = MaterialTheme.typography.labelLarge.copy(
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold
                    ),
                    maxLines = 1,
                    modifier = Modifier
                        .padding(start = 8.dp * selectionProgress)
                        .widthIn(max = 100.dp * selectionProgress)
                        .alpha(selectionProgress)
                )
            }
        }
    }
}
