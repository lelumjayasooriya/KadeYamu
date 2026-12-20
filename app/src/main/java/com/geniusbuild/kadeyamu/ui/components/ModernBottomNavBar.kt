package com.geniusbuild.kadeyamu.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.geniusbuild.kadeyamu.R
import com.geniusbuild.kadeyamu.ui.navigation.Tab
import kotlinx.coroutines.launch
import kotlin.math.abs

/**
 * Bottom navigation bar styled after the native Android Material 3 navigation
 * bar: docked flush to the bottom edge in a square container (no floating
 * margins or rounded corners), icon on top, label below, with a pill-shaped
 * indicator behind the icon of the selected tab. Labels stay visible for
 * every item.
 */
@Composable
fun ModernBottomNavBar(
    pagerState: PagerState,
    onTabSelected: (Tab) -> Unit
) {
    val items = listOf(Tab.CurrentLists, Tab.OldLists, Tab.Settings)
    val scope = rememberCoroutineScope()

    Surface(
        modifier = Modifier
            .fillMaxWidth()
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
        color = MaterialTheme.colorScheme.surface,
        shape = RectangleShape,
        shadowElevation = 8.dp,
        tonalElevation = 2.dp
    ) {
        val pageOffset = pagerState.currentPage + pagerState.currentPageOffsetFraction

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .height(72.dp)
                .padding(horizontal = 8.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically
        ) {
            items.forEachIndexed { index, tab ->
                val selectionProgress = (1f - abs(pageOffset - index)).coerceIn(0f, 1f)

                ModernTabItem(
                    tab = tab,
                    selectionProgress = selectionProgress,
                    onClick = { onTabSelected(tab) },
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

/**
 * Standalone "+ List" pill button, floated separately from the nav bar
 * (bottom-right of the screen) rather than embedded in it.
 */
@Composable
fun AddListButton(onClick: () -> Unit, modifier: Modifier = Modifier) {
    Surface(
        onClick = onClick,
        color = MaterialTheme.colorScheme.primary,
        shape = RoundedCornerShape(28.dp),
        shadowElevation = 6.dp,
        modifier = modifier.height(56.dp)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 22.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Icon(
                Icons.Default.Add,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier.size(22.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = stringResource(R.string.action_add_new),
                color = MaterialTheme.colorScheme.onPrimary,
                style = MaterialTheme.typography.labelLarge.copy(
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold
                ),
                maxLines = 1
            )
        }
    }
}

/**
 * Free-text "type a whole list" field that sits beside [AddListButton]. Styled after the quick-add
 * bar in the list detail view so the two read as the same kind of control.
 */
@Composable
fun ListPromptField(
    value: String,
    onValueChange: (String) -> Unit,
    onSubmit: () -> Unit,
    modifier: Modifier = Modifier
) {
    val hasText = value.isNotBlank()

    Surface(
        modifier = modifier.height(56.dp),
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(28.dp),
        shadowElevation = 6.dp,
        tonalElevation = 2.dp
    ) {
        TextField(
            value = value,
            onValueChange = onValueChange,
            placeholder = {
                Text(
                    text = stringResource(R.string.prompt_list_placeholder),
                    style = MaterialTheme.typography.labelMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            },
            singleLine = true,
            textStyle = MaterialTheme.typography.bodyMedium,
            trailingIcon = {
                IconButton(onClick = onSubmit, enabled = hasText) {
                    Icon(
                        imageVector = Icons.Default.AutoAwesome,
                        contentDescription = stringResource(R.string.action_build_list_from_prompt),
                        modifier = Modifier.size(20.dp),
                        tint = if (hasText) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f)
                    )
                }
            },
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(onDone = { if (hasText) onSubmit() }),
            colors = TextFieldDefaults.colors(
                focusedContainerColor = Color.Transparent,
                unfocusedContainerColor = Color.Transparent,
                focusedIndicatorColor = Color.Transparent,
                unfocusedIndicatorColor = Color.Transparent
            )
        )
    }
}

@Composable
fun ModernTabItem(
    tab: Tab,
    selectionProgress: Float,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isSelected = selectionProgress > 0.5f

    val indicatorColor by animateColorAsState(
        targetValue = if (isSelected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.8f)
                      else Color.Transparent,
        label = "tabIndicator"
    )
    val contentColor by animateColorAsState(
        targetValue = if (isSelected) MaterialTheme.colorScheme.onPrimaryContainer
                      else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
        label = "tabContent"
    )

    Column(
        modifier = modifier
            .fillMaxHeight()
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick
            ),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Box(
            modifier = Modifier
                .height(32.dp)
                .widthIn(min = 56.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(indicatorColor),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = when (tab) {
                    Tab.CurrentLists -> Icons.AutoMirrored.Filled.List
                    Tab.OldLists -> Icons.Default.History
                    Tab.Settings -> Icons.Default.Person
                },
                contentDescription = stringResource(tab.labelRes),
                tint = contentColor,
                modifier = Modifier.size(22.dp)
            )
        }
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = stringResource(tab.labelRes),
            color = contentColor,
            style = MaterialTheme.typography.labelMedium.copy(
                fontSize = 12.sp,
                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
            ),
            maxLines = 1
        )
    }
}
