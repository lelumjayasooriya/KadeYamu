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
import androidx.compose.material.icons.filled.Add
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
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.geniusbuild.kadeyamu.R
import com.geniusbuild.kadeyamu.ui.navigation.Tab
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt

// Shrinks the reported layout width to `progress` of the content's natural width (instead of
// just visually scaling it), and reports that natural width back via onNaturalWidth so a sibling
// can reserve matching space for it without the two ever having to share a SpaceAround row.
private fun Modifier.collapsibleWidth(progress: Float, onNaturalWidth: (Int) -> Unit = {}) = this
    .graphicsLayer { alpha = progress; clip = true }
    .layout { measurable, constraints ->
        val placeable = measurable.measure(constraints.copy(minWidth = 0))
        onNaturalWidth(placeable.width)
        val width = (placeable.width * progress).roundToInt().coerceAtLeast(0)
        layout(width, placeable.height) {
            placeable.placeRelative(0, 0)
        }
    }

@Composable
fun ModernBottomNavBar(
    pagerState: PagerState,
    onTabSelected: (Tab) -> Unit,
    onAddClick: () -> Unit
) {
    val items = listOf(Tab.CurrentLists, Tab.OldLists, Tab.Settings)
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current
    var addButtonNaturalWidthPx by remember { mutableIntStateOf(0) }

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
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.95f),
        shape = RoundedCornerShape(40.dp),
        shadowElevation = 8.dp,
        tonalElevation = 2.dp
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 8.dp)
        ) {
            // Derived from the same continuous drag offset the tabs below use, so the
            // add button's fade/width tracks the finger 1:1 instead of racing a fixed-
            // duration AnimatedVisibility transition against the live swipe gesture.
            val pageOffset = pagerState.currentPage + pagerState.currentPageOffsetFraction
            val addButtonProgress = (1f - abs(pageOffset - items.indexOf(Tab.CurrentLists))).coerceIn(0f, 1f)

            // The tabs always see exactly 3 children, so SpaceAround stays correct and
            // centered on its own — it never has to account for the add button, which lives
            // in a separate overlay below and instead reserves matching space via padding
            // (a plain numeric change, not an add/remove of a row child).
            val reservedStartPadding = with(density) { (addButtonNaturalWidthPx * addButtonProgress).roundToInt().toDp() }

            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(start = reservedStartPadding),
                horizontalArrangement = Arrangement.SpaceAround,
                verticalAlignment = Alignment.CenterVertically
            ) {
                items.forEachIndexed { index, tab ->
                    // Calculate selection progress (0.0 to 1.0) for this specific tab
                    val selectionProgress = (1f - abs(pageOffset - index)).coerceIn(0f, 1f)

                    ModernTabItem(
                        tab = tab,
                        selectionProgress = selectionProgress,
                        onClick = { onTabSelected(tab) }
                    )
                }
            }

            AddListButton(
                onClick = onAddClick,
                enabled = addButtonProgress > 0.5f,
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .collapsibleWidth(addButtonProgress) { addButtonNaturalWidthPx = it }
            )
        }
    }
}

@Composable
fun AddListButton(onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true) {
    Surface(
        onClick = onClick,
        enabled = enabled,
        color = MaterialTheme.colorScheme.primary,
        shape = RoundedCornerShape(22.dp),
        modifier = modifier.height(44.dp)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Icon(
                Icons.Default.Add,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier.size(20.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = stringResource(R.string.action_add_new),
                color = MaterialTheme.colorScheme.onPrimary,
                style = MaterialTheme.typography.labelLarge.copy(
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold
                ),
                maxLines = 1
            )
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
    
    val backgroundColor = if (isSelected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.8f) else Color.Transparent
    
    val contentColor by animateColorAsState(
        targetValue = if (isSelected) MaterialTheme.colorScheme.onPrimaryContainer 
                      else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
        label = "tabContent"
    )

    Box(
        modifier = Modifier
            .height(44.dp)
            .clip(RoundedCornerShape(22.dp))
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
            val tabLabel = stringResource(tab.labelRes)
            Icon(
                imageVector = when (tab) {
                    Tab.CurrentLists -> Icons.AutoMirrored.Filled.List
                    Tab.OldLists -> Icons.Default.History
                    Tab.Settings -> Icons.Default.Person
                },
                contentDescription = tabLabel,
                tint = contentColor,
                modifier = Modifier.size(20.dp)
            )

            if (selectionProgress > 0.1f) {
                Text(
                    text = tabLabel,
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
