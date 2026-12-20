package com.geniusbuild.kadeyamu.ui.list

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.geniusbuild.kadeyamu.R
import com.geniusbuild.kadeyamu.data.model.GroceryItem
import com.geniusbuild.kadeyamu.data.model.GroceryList
import com.geniusbuild.kadeyamu.ui.components.BrandedHeaderImage
import com.geniusbuild.kadeyamu.ui.components.EmojiPickerDialog
import com.geniusbuild.kadeyamu.ui.components.EmojiPreviewButton
import com.geniusbuild.kadeyamu.ui.components.ItemSuggestionRow
import com.geniusbuild.kadeyamu.ui.components.scaffoldContentWindowInsets
import com.geniusbuild.kadeyamu.ui.profile.ProfileViewModel
import com.geniusbuild.kadeyamu.utils.EmojiSuggester
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.*

// DatePicker reports selections as UTC-midnight timestamps for the picked calendar day,
// but the rest of the app (ListViewModel.getTodayMidnight/validateDate, notification
// scheduling, "days until" formatting) works in the device's local timezone. Left
// unconverted, a date picked in a timezone behind UTC lands on the *previous* local day.
// Re-anchoring the picker's Y/M/D onto a local-timezone midnight keeps every downstream
// comparison in the same timezone frame.
private fun utcDateMillisToLocalMidnight(utcMillis: Long): Long {
    val utcCalendar = Calendar.getInstance(TimeZone.getTimeZone("UTC"))
    utcCalendar.timeInMillis = utcMillis
    val localCalendar = Calendar.getInstance()
    localCalendar.clear()
    localCalendar.set(
        utcCalendar.get(Calendar.YEAR),
        utcCalendar.get(Calendar.MONTH),
        utcCalendar.get(Calendar.DAY_OF_MONTH),
        0, 0, 0
    )
    return localCalendar.timeInMillis
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun CurrentListsScreen(
    listViewModel: ListViewModel,
    profileViewModel: ProfileViewModel,
    onShowSnackbar: (String, String, () -> Unit) -> Unit,
    onNavigateToHistory: () -> Unit
) {
    val uiState by listViewModel.uiState.collectAsState()
    val userProfile by profileViewModel.userProfile.collectAsState()
    val context = LocalContext.current
    val showAddSheet by listViewModel.isCreatingList.collectAsState()
    val createDraft by listViewModel.createDraft.collectAsState()
    val itemSuggestions by listViewModel.itemSuggestions.collectAsState()
    val selectedListId by listViewModel.selectedListId.collectAsState()

    // Resolved here (composable context) so they can be used inside the plain
    // (non-@Composable) onClick lambdas below.
    val okLabel = stringResource(R.string.action_ok)
    val listDeletedMessage = stringResource(R.string.list_deleted_message)
    val favouriteRemovedMessage = stringResource(R.string.favourite_removed_message)
    val listReusedMessage = stringResource(R.string.list_reused_message)

    // 0 = Lists (current, active lists), 1 = Favourites (reusable saved templates)
    var selectedSection by remember { mutableIntStateOf(0) }
    var listToReuse by remember { mutableStateOf<GroceryList?>(null) }
    var listToEdit by remember { mutableStateOf<GroceryList?>(null) }

    val selectedList = remember(uiState, selectedListId) {
        (uiState.activeLists + uiState.archivedLists).find { it.listId == selectedListId }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.surface,
        contentWindowInsets = scaffoldContentWindowInsets
    ) { padding ->
        if (selectedListId != null && selectedList != null) {
                ListDetailView(
                    list = selectedList,
                    onBack = { listViewModel.clearSelectedList() },
                    onToggleItem = { listId: String, itemId: String -> listViewModel.toggleItemCollection(listId, itemId) },
                    onEditItem = { listId: String, itemId: String, name: String, quantity: Double, unit: String, emoji: String ->
                        listViewModel.editItem(listId, itemId, name, quantity, unit, emoji)
                    },
                    onAddItem = { listId: String, item: GroceryItem -> listViewModel.addItemToList(listId, item) },
                    onDeleteItem = { listId: String, itemId: String ->
                        listViewModel.deleteItemFromList(listId, itemId)
                    },
                    onNavigateToHistory = onNavigateToHistory,
                    itemSuggestions = itemSuggestions
                )
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding),
                verticalArrangement = Arrangement.spacedBy(16.dp),
                contentPadding = PaddingValues(top = 24.dp, bottom = 180.dp)
            ) {
                item {
                    Column(modifier = Modifier.padding(horizontal = 24.dp)) {
                        BrandedHeaderImage()
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 16.dp)
                        ) {
                            Text(
                                text = stringResource(R.string.lists_header_title),
                                style = MaterialTheme.typography.headlineMedium.copy(
                                    fontWeight = FontWeight.ExtraBold,
                                    fontSize = 28.sp
                                ),
                                color = MaterialTheme.colorScheme.onBackground
                            )
                            Text(
                                text = stringResource(R.string.lists_header_subtitle),
                                style = MaterialTheme.typography.bodyLarge.copy(
                                    fontWeight = FontWeight.Medium
                                ),
                                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f)
                            )
                        }
                    }
                }

                item {
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 24.dp, vertical = 8.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.2f),
                        shape = RoundedCornerShape(32.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(4.dp),
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            listOf(stringResource(R.string.tab_lists), stringResource(R.string.segment_favourites)).forEachIndexed { index, label ->
                                val isSelected = selectedSection == index
                                Surface(
                                    onClick = { selectedSection = index },
                                    modifier = Modifier.weight(1f),
                                    color = if (isSelected) MaterialTheme.colorScheme.surface else Color.Transparent,
                                    shape = RoundedCornerShape(28.dp),
                                    tonalElevation = if (isSelected) 2.dp else 0.dp
                                ) {
                                    Row(
                                        modifier = Modifier.padding(vertical = 10.dp),
                                        horizontalArrangement = Arrangement.Center,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        if (isSelected) {
                                            Icon(
                                                imageVector = if (index == 0) Icons.Default.Check else Icons.Default.Favorite,
                                                contentDescription = null,
                                                modifier = Modifier.size(16.dp).padding(end = 4.dp)
                                            )
                                        }
                                        Text(
                                            text = label,
                                            style = MaterialTheme.typography.labelLarge.copy(
                                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                                            ),
                                            color = if (isSelected) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                if (selectedSection == 0) {
                    if (uiState.activeLists.isEmpty()) {
                        item {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 24.dp)
                                    .padding(top = 64.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Icon(
                                    Icons.Default.Storefront,
                                    contentDescription = null,
                                    modifier = Modifier.size(40.dp),
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f)
                                )
                                Spacer(modifier = Modifier.height(12.dp))
                                Text(
                                    stringResource(R.string.no_active_lists_title),
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    stringResource(R.string.no_active_lists_desc),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                                    textAlign = androidx.compose.ui.text.style.TextAlign.Center
                                )
                            }
                        }

                        // Favourites first (they're the user's deliberate picks), then history,
                        // deduped since a list can be both favourited and previously archived.
                        val suggestions = (uiState.favouriteLists + uiState.archivedLists)
                            .distinctBy { it.listId }
                            .take(5)
                        if (suggestions.isNotEmpty()) {
                            item {
                                Text(
                                    text = stringResource(R.string.suggested_lists_title),
                                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(horizontal = 24.dp, vertical = 4.dp)
                                )
                            }
                            items(suggestions, key = { it.listId }) { list ->
                                SuggestedListCard(
                                    modifier = Modifier
                                        .animateItem()
                                        .padding(horizontal = 24.dp),
                                    list = list,
                                    onClick = { listToReuse = list }
                                )
                            }
                        }
                    } else {
                        items(uiState.activeLists, key = { it.listId }) { list ->
                            val favourite = uiState.favouriteLists.find { it.sourceListId == list.listId }
                            SwipeToDismissListCard(
                                modifier = Modifier.animateItem(),
                                list = list,
                                onClick = { listViewModel.selectList(list.listId) },
                                onLongClick = { listToEdit = list },
                                onDelete = {
                                    listViewModel.deleteList(context, list.listId)
                                    onShowSnackbar(listDeletedMessage, okLabel) {}
                                },
                                isFavourited = favourite != null,
                                onToggleFavourite = {
                                    if (favourite != null) listViewModel.removeFavourite(favourite.listId)
                                    else listViewModel.addToFavourites(list)
                                }
                            )
                        }
                    }
                } else {
                    if (uiState.favouriteLists.isEmpty()) {
                        item {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 24.dp)
                                    .padding(top = 64.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Icon(
                                    Icons.Default.FavoriteBorder,
                                    contentDescription = null,
                                    modifier = Modifier.size(40.dp),
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f)
                                )
                                Spacer(modifier = Modifier.height(12.dp))
                                Text(
                                    stringResource(R.string.favourites_empty_title),
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    stringResource(R.string.favourites_empty_desc),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                                    textAlign = androidx.compose.ui.text.style.TextAlign.Center
                                )
                            }
                        }
                    } else {
                        items(uiState.favouriteLists, key = { it.listId }) { list ->
                            SwipeToDismissListCard(
                                modifier = Modifier.animateItem(),
                                list = list,
                                onClick = { listToReuse = list },
                                onDelete = {
                                    listViewModel.removeFavourite(list.listId)
                                    onShowSnackbar(favouriteRemovedMessage, okLabel) {}
                                },
                                isFavourited = true,
                                onToggleFavourite = { listViewModel.removeFavourite(list.listId) },
                                showProgress = false
                            )
                        }
                    }
                }
            }
        }

        // An overlay, not a branch of the if/else above: keeping the list screen mounted
        // underneath and sliding CreateListScreen in/out over it is what gives the open/close
        // its motion. AnimatedVisibility keeps the exiting content composed for the duration
        // of its exit transition instead of yanking it out immediately, so closing animates too.
        AnimatedVisibility(
            visible = showAddSheet,
            enter = slideInVertically(initialOffsetY = { fullHeight -> fullHeight }) + fadeIn(),
            exit = slideOutVertically(targetOffsetY = { fullHeight -> fullHeight }) + fadeOut(),
            modifier = Modifier.fillMaxSize()
        ) {
            CreateListScreen(
                favoriteStores = userProfile?.favoriteStores ?: emptyList(),
                initialName = createDraft?.listName ?: "",
                initialItems = createDraft?.items ?: emptyList(),
                itemSuggestions = itemSuggestions,
                onBack = { listViewModel.setCreatingList(false) },
                onSave = { name, date, items, reminderTimeSlot ->
                    listViewModel.addNewList(context, name, date, items, reminderTimeSlot)
                    listViewModel.setCreatingList(false)
                },
                validateDate = { listViewModel.validateDate(it) }
            )
        }

        if (listToReuse != null) {
            val list = listToReuse!! // Safe
            AlertDialog(
                onDismissRequest = { listToReuse = null },
                shape = RoundedCornerShape(28.dp),
                containerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                confirmButton = {
                    Button(
                        onClick = {
                            listViewModel.rolloverList(list)
                            listToReuse = null
                            selectedSection = 0
                            onShowSnackbar(listReusedMessage, okLabel) {}
                        },
                        shape = RoundedCornerShape(16.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary
                        )
                    ) { Text(stringResource(R.string.action_reuse_list)) }
                },
                dismissButton = {
                    TextButton(onClick = { listToReuse = null }) {
                        Text(stringResource(R.string.action_cancel), color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                },
                title = {
                    Text(
                        stringResource(R.string.reuse_list_dialog_title),
                        style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold)
                    )
                },
                text = {
                    Text(
                        stringResource(R.string.reuse_list_dialog_desc, list.shopName),
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
            )
        }

        if (listToEdit != null) {
            val list = listToEdit!! // Safe
            EditListDialog(
                list = list,
                onDismiss = { listToEdit = null },
                validateDate = { listViewModel.validateDate(it) },
                onSave = { name, date, reminderTimeSlot ->
                    listViewModel.updateListDetails(context, list.listId, name, date, reminderTimeSlot)
                    listToEdit = null
                }
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SwipeToDismissListCard(
    modifier: Modifier = Modifier,
    list: GroceryList,
    onClick: () -> Unit,
    onLongClick: () -> Unit = {},
    onDelete: () -> Unit,
    isFavourited: Boolean,
    onToggleFavourite: () -> Unit,
    showProgress: Boolean = true
) {
    // enableDismissFromStartToEnd = false below already restricts the reachable anchors to
    // Settled/EndToStart, so no confirmValueChange veto is needed (that overload is deprecated).
    val dismissState = rememberSwipeToDismissBoxState(
        // A deliberately high threshold (60% of width) so an incidental horizontal
        // wobble during a vertical scroll can't accidentally cross it and trigger a deletion.
        positionalThreshold = { it * 0.6f }
    )

    // Defer the actual delete until the dismiss animation has settled, instead of
    // firing it mid-swipe from confirmValueChange, which stutters the settle animation.
    LaunchedEffect(dismissState.currentValue) {
        if (dismissState.currentValue == SwipeToDismissBoxValue.EndToStart) {
            onDelete()
        }
    }

    SwipeToDismissBox(
        state = dismissState,
        modifier = modifier,
        enableDismissFromStartToEnd = false,
        backgroundContent = {
            val isDismissing = dismissState.targetValue == SwipeToDismissBoxValue.EndToStart
            // Only tint/show the delete bin while actively swiping; otherwise it stays
            // transparent so it can't bleed through content rendered with alpha < 1.
            val isSwiping = dismissState.dismissDirection == SwipeToDismissBoxValue.EndToStart
            val backgroundColor by animateColorAsState(
                when {
                    isDismissing -> MaterialTheme.colorScheme.error
                    isSwiping -> MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.3f)
                    else -> Color.Transparent
                },
                label = "delete_bg"
            )
            val iconScale by animateFloatAsState(
                if (isDismissing) 1.2f else 1f,
                label = "delete_icon"
            )

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 16.dp, vertical = 4.dp)
                    .clip(RoundedCornerShape(24.dp))
                    .background(backgroundColor),
                contentAlignment = Alignment.CenterEnd
            ) {
                if (isSwiping) {
                    Icon(
                        Icons.Default.Delete,
                        contentDescription = stringResource(R.string.action_delete),
                        tint = if (isDismissing) Color.White else MaterialTheme.colorScheme.error,
                        modifier = Modifier
                            .padding(end = 24.dp)
                            .graphicsLayer(scaleX = iconScale, scaleY = iconScale)
                    )
                }
            }
        }
    ) {
        Box(modifier = Modifier.padding(horizontal = 16.dp)) {
            ListCard(
                list = list,
                onClick = onClick,
                onLongClick = onLongClick,
                isFavourited = isFavourited,
                onToggleFavourite = onToggleFavourite,
                showProgress = showProgress
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun ListCard(
    list: GroceryList,
    onClick: () -> Unit,
    onLongClick: () -> Unit = {},
    isFavourited: Boolean,
    onToggleFavourite: () -> Unit,
    showProgress: Boolean = true
) {
    val collectedCount = list.items.count { it.isCollected }
    val totalCount = list.items.size
    val progress = if (totalCount > 0) collectedCount.toFloat() / totalCount else 0f
    val isCompleted = totalCount > 0 && collectedCount == totalCount

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .combinedClickable(onClick = onClick, onLongClick = onLongClick),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLowest
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
        border = androidx.compose.foundation.BorderStroke(
            1.dp, 
            MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.3f)
        ),
        shape = RoundedCornerShape(28.dp)
    ) {
        Column(modifier = Modifier.padding(24.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = list.shopName, 
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontWeight = FontWeight.Bold,
                            fontSize = 20.sp
                        ),
                        maxLines = 1,
                        overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.padding(top = 4.dp)
                    ) {
                        Icon(
                            Icons.Default.Schedule,
                            contentDescription = null,
                            modifier = Modifier.size(14.dp),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f)
                        )
                        val date = list.targetDate?.let { SimpleDateFormat("dd MMM", Locale.getDefault()).format(Date(it)) }
                            ?: stringResource(R.string.no_date_set)
                        Text(
                            text = date,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f)
                        )
                    }
                }
                
                IconButton(
                    onClick = onToggleFavourite,
                    modifier = Modifier.size(24.dp)
                ) {
                    Icon(
                        if (isFavourited) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                        contentDescription = stringResource(
                            if (isFavourited) R.string.action_remove_favourite else R.string.action_add_favourite
                        ),
                        modifier = Modifier.size(20.dp),
                        tint = if (isFavourited) Color(0xFFE91E63) else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f)
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Bottom
            ) {
                if (list.items.isNotEmpty()) {
                    FlowRow(
                        modifier = Modifier.weight(1f),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        list.items.take(3).forEach { item ->
                            Surface(
                                color = MaterialTheme.colorScheme.primary.copy(alpha = 0.08f),
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = item.emoji.ifBlank { EmojiSuggester.suggest(item.itemName) },
                                        fontSize = 12.sp
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(
                                        text = item.itemName,
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }
                        }
                        if (totalCount > 3) {
                            Text(
                                text = stringResource(R.string.more_items_count, totalCount - 3),
                                style = MaterialTheme.typography.labelSmall,
                                modifier = Modifier.align(Alignment.CenterVertically).padding(start = 4.dp),
                                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f)
                            )
                        }
                    }
                } else {
                    Spacer(modifier = Modifier.weight(1f))
                }

                if (showProgress) {
                    Box(
                        modifier = Modifier.size(52.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator(
                            progress = { progress },
                            modifier = Modifier.size(52.dp),
                            color = MaterialTheme.colorScheme.primary,
                            trackColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.1f),
                            strokeWidth = 3.dp,
                            strokeCap = androidx.compose.ui.graphics.StrokeCap.Round
                        )
                        if (isCompleted) {
                            Icon(
                                Icons.Default.Check,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(24.dp)
                            )
                        } else {
                            Text(
                                text = "${(progress * 100).toInt()}%",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Black),
                                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.8f)
                            )
                        }
                    }
                }
            }
        }
    }
}

// Compact, non-swipeable card for the "suggest a list to reuse" empty state — a lighter-weight
// preview than ListCard since these aren't real active lists yet, just tap-to-add suggestions.
@Composable
fun SuggestedListCard(list: GroceryList, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Card(
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLowest
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
        border = androidx.compose.foundation.BorderStroke(
            1.dp,
            MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.3f)
        ),
        shape = RoundedCornerShape(20.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = list.shopName,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    maxLines = 1,
                    overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                )
                if (list.items.isNotEmpty()) {
                    Text(
                        text = list.items.take(3).joinToString(" ") { it.emoji.ifBlank { EmojiSuggester.suggest(it.itemName) } } +
                            if (list.items.size > 3) " +${list.items.size - 3}" else "",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                        modifier = Modifier.padding(top = 2.dp)
                    )
                }
            }
            Icon(
                Icons.Default.Add,
                contentDescription = stringResource(R.string.action_reuse_list),
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

// A dedicated full screen instead of a ModalBottomSheet: the sheet capped itself to
// fillMaxHeight(0.9f) and fought its own imePadding() as the keyboard opened/closed, and
// combined with the auto-scroll-to-new-item logic below that's what made added rows visibly
// jiggle. A full screen has no sheet height/drag-anchor to fight, so the keyboard and the
// list's own remeasuring settle independently instead of racing each other.
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CreateListScreen(
    favoriteStores: List<String>,
    onBack: () -> Unit,
    onSave: (String, Long?, List<GroceryItem>, String) -> Unit,
    validateDate: (Long) -> Boolean,
    initialName: String = "",
    initialItems: List<GroceryItem> = emptyList(),
    itemSuggestions: List<GroceryItem> = emptyList()
) {
    // Keyed on the prefill so opening the screen from a typed prompt (or from the plain "+ List"
    // button, which resets the prefill to empty) starts from that prompt's contents.
    var shopName by remember(initialName) { mutableStateOf(initialName) }
    var selectedDate by remember { mutableStateOf<Long?>(null) }
    var showDatePicker by remember { mutableStateOf(false) }
    var reminderEnabled by remember { mutableStateOf(false) }
    var reminderTimeSlot by remember { mutableStateOf("Morning") }
    var items by remember(initialItems) { mutableStateOf(initialItems) }

    var newItemName by remember { mutableStateOf("") }
    var newItemQty by remember { mutableStateOf("1") }
    var newItemUnit by remember { mutableStateOf("pcs") }
    var newItemEmojiOverride by remember { mutableStateOf<String?>(null) }
    var showEmojiPicker by remember { mutableStateOf(false) }

    val listState = rememberLazyListState()
    val coroutineScope = rememberCoroutineScope()
    var scrollJob by remember { mutableStateOf<Job?>(null) }

    // The header (title/store/date/quick-add row) is a single lazy item at index 0,
    // so a newly appended item row always lands at index == items.size after the append.
    // Scrolling there keeps it inside the keyboard-shrunk viewport instead of leaving it
    // off-screen until the keyboard closes.
    //
    // Cancel any in-flight scroll before starting a new one and clamp the target to the
    // list's current bounds: rapid taps on "Add Item" (or a swipe-to-delete firing mid-scroll)
    // otherwise queue overlapping scrolls, or one that targets an index that just went out of
    // range, causing the list to visibly bounce and occasionally crash.
    //
    // The clamp bound must come from the caller's own `items` count, not
    // listState.layoutInfo.totalItemsCount: that reflects the last *measured* layout, which
    // still lags behind the state write that triggered this call (recomposition/remeasure
    // hasn't run yet). Reading it here clamped the target a row short on effectively every
    // add, and repeated taps raced their own stale reads against each other — that's what
    // showed up as the list jiggling up and down instead of settling on the new row.
    //
    // A plain (non-animated) scrollToItem is used instead of animateScrollToItem: the animated
    // version recomputes its target offset every frame while the list is still remeasuring
    // (rows being added/removed, imePadding settling), and if that target shifts mid-animation
    // it overshoots and corrects, which is what shows up as the list "jumping."
    fun scrollToItemIndex(index: Int, itemCount: Int) {
        scrollJob?.cancel()
        val maxIndex = (itemCount + 1).coerceAtLeast(0) // +1 header, +1 footer, 0-indexed
        scrollJob = coroutineScope.launch {
            listState.scrollToItem(index.coerceIn(0, maxIndex))
        }
    }

    BackHandler { onBack() }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.surface,
        contentWindowInsets = scaffoldContentWindowInsets,
        topBar = {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier
                        .size(40.dp)
                        .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f), CircleShape)
                ) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.action_back))
                }
                Spacer(modifier = Modifier.width(12.dp))
                Text(
                    stringResource(R.string.create_list_title),
                    style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold)
                )
            }
        }
    ) { padding ->
    LazyColumn(
        state = listState,
        modifier = Modifier
            .fillMaxWidth()
            .padding(padding)
            .imePadding(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        item {
            Column {
                Text(stringResource(R.string.label_list_name), style = MaterialTheme.typography.labelLarge)
                Spacer(modifier = Modifier.height(8.dp))

                OutlinedTextField(
                    value = shopName,
                    onValueChange = { shopName = it },
                    placeholder = { Text(stringResource(R.string.placeholder_list_name)) },
                    modifier = Modifier.fillMaxWidth(),
                    shape = MaterialTheme.shapes.medium,
                    singleLine = true,
                    leadingIcon = {
                        Icon(
                            Icons.Default.Storefront,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                )

                if (favoriteStores.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(12.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        favoriteStores.forEach { store ->
                            val isSelected = shopName == store
                            SuggestionChip(
                                onClick = { shopName = store },
                                label = { Text(store) },
                                colors = SuggestionChipDefaults.suggestionChipColors(
                                    containerColor = if (isSelected) MaterialTheme.colorScheme.primaryContainer else Color.Transparent,
                                    labelColor = if (isSelected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant
                                ),
                                border = if (isSelected) null else SuggestionChipDefaults.suggestionChipBorder(
                                    enabled = true,
                                    borderColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
                                ),
                                shape = RoundedCornerShape(12.dp)
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(24.dp))
                Text(stringResource(R.string.label_shopping_date), style = MaterialTheme.typography.labelLarge)
                Spacer(modifier = Modifier.height(8.dp))
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    val dateStr = selectedDate?.let { SimpleDateFormat("dd MMM yyyy", Locale.getDefault()).format(Date(it)) }
                        ?: stringResource(R.string.no_date_set)
                    OutlinedButton(
                        onClick = { showDatePicker = true },
                        modifier = Modifier.weight(1f),
                        shape = MaterialTheme.shapes.medium
                    ) {
                        Text(dateStr, color = MaterialTheme.colorScheme.onSurface)
                    }
                    if (selectedDate != null) {
                        IconButton(onClick = { selectedDate = null }) {
                            Icon(Icons.Default.Close, contentDescription = stringResource(R.string.action_clear_date))
                        }
                    }
                }

                if (showDatePicker) {
                    val datePickerState = rememberDatePickerState(
                        initialSelectedDateMillis = selectedDate ?: System.currentTimeMillis(),
                        selectableDates = object : SelectableDates {
                            override fun isSelectableDate(utcTimeMillis: Long): Boolean {
                                return validateDate(utcTimeMillis)
                            }
                        }
                    )
                    DatePickerDialog(
                        onDismissRequest = { showDatePicker = false },
                        confirmButton = {
                            TextButton(onClick = {
                                selectedDate = datePickerState.selectedDateMillis
                                    ?.let { utcDateMillisToLocalMidnight(it) } ?: selectedDate
                                showDatePicker = false
                            }) { Text(stringResource(R.string.action_ok)) }
                        }
                    ) {
                        DatePicker(state = datePickerState)
                    }
                }

                Spacer(modifier = Modifier.height(24.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(stringResource(R.string.label_reminder), style = MaterialTheme.typography.labelLarge)
                    Switch(
                        checked = reminderEnabled,
                        onCheckedChange = { reminderEnabled = it },
                        enabled = selectedDate != null
                    )
                }
                if (selectedDate == null) {
                    Text(
                        stringResource(R.string.reminder_needs_date_hint),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                        modifier = Modifier.padding(top = 4.dp)
                    )
                } else if (reminderEnabled) {
                    Spacer(modifier = Modifier.height(8.dp))
                    val timeSlots = listOf(
                        "Morning" to stringResource(R.string.time_slot_morning),
                        "Afternoon" to stringResource(R.string.time_slot_afternoon),
                        "Evening" to stringResource(R.string.time_slot_evening),
                        "Night" to stringResource(R.string.time_slot_night)
                    )
                    SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                        timeSlots.forEachIndexed { index, (key, label) ->
                            SegmentedButton(
                                shape = SegmentedButtonDefaults.itemShape(index = index, count = timeSlots.size),
                                onClick = { reminderTimeSlot = key },
                                selected = reminderTimeSlot == key
                            ) {
                                Text(label, style = MaterialTheme.typography.labelSmall)
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.3f))
                Spacer(modifier = Modifier.height(16.dp))
                Text(stringResource(R.string.label_quick_add_items), style = MaterialTheme.typography.labelLarge)
                Spacer(modifier = Modifier.height(8.dp))

                // Name on its own full-width row, quantity/unit/add below it — cramming all four
                // into one row left the name field squeezed down to a sliver next to the
                // quantity/unit controls, especially once the quantity got its own typable field.
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    val previewEmoji = newItemEmojiOverride ?: EmojiSuggester.suggest(newItemName)
                    EmojiPreviewButton(
                        emoji = previewEmoji,
                        onClick = { showEmojiPicker = true }
                    )

                    TextField(
                        value = newItemName,
                        onValueChange = { newItemName = it },
                        modifier = Modifier.weight(1f),
                        placeholder = { Text(stringResource(R.string.label_item_name)) },
                        shape = RoundedCornerShape(16.dp),
                        colors = TextFieldDefaults.colors(
                            focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                            unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                            focusedIndicatorColor = Color.Transparent,
                            unfocusedIndicatorColor = Color.Transparent
                        ),
                        singleLine = true
                    )
                }

                ItemSuggestionRow(
                    query = newItemName,
                    suggestions = itemSuggestions,
                    onPick = { picked ->
                        newItemName = picked.itemName
                        newItemUnit = picked.scaleUnit
                        newItemEmojiOverride = picked.emoji.ifBlank { null }
                    },
                    modifier = Modifier.padding(top = 8.dp)
                )

                Spacer(modifier = Modifier.height(8.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End)
                ) {
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(horizontal = 4.dp)) {
                            // Derived from newItemQty (the value actually saved) rather than held as
                            // separate remembered state, which went stale after the post-add reset
                            // and made the stepper display a quantity the next item wouldn't get.
                            val qtyInt = newItemQty.toIntOrNull() ?: 1

                            IconButton(
                                onClick = { if (qtyInt > 1) newItemQty = (qtyInt - 1).toString() },
                                modifier = Modifier.size(32.dp)
                            ) {
                                Icon(Icons.Default.Remove, contentDescription = null, modifier = Modifier.size(16.dp))
                            }

                            // A typable field alongside the +/- buttons: tapping '+' 23 times to
                            // reach a quantity of 24 was the only way to enter a bulk quantity before.
                            BasicTextField(
                                value = newItemQty,
                                onValueChange = { input ->
                                    if (input.length <= 4 && input.all { it.isDigit() }) newItemQty = input
                                },
                                // BasicTextField has no intrinsic content-based width like Text does —
                                // left unconstrained, it expands to fill most of the available row
                                // width, starving the sibling item-name field (which uses weight(1f))
                                // down to a sliver. A fixed cap keeps it sized like the digit count it
                                // actually holds.
                                modifier = Modifier.width(32.dp),
                                textStyle = MaterialTheme.typography.bodyMedium.copy(
                                    textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface
                                ),
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = androidx.compose.ui.text.input.KeyboardType.Number),
                                cursorBrush = SolidColor(MaterialTheme.colorScheme.primary)
                            )

                            IconButton(
                                onClick = { if (qtyInt < 9999) newItemQty = (qtyInt + 1).toString() },
                                modifier = Modifier.size(32.dp)
                            ) {
                                Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                            }

                            Box(modifier = Modifier.width(1.dp).height(24.dp).background(MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)))

                            var unitExpanded by remember { mutableStateOf(false) }
                            Box {
                                TextButton(onClick = { unitExpanded = true }) {
                                    Text(newItemUnit, style = MaterialTheme.typography.bodyMedium)
                                }
                                DropdownMenu(
                                    expanded = unitExpanded,
                                    onDismissRequest = { unitExpanded = false },
                                    shape = RoundedCornerShape(20.dp)
                                ) {
                                    listOf("pcs", "kg", "g", "l", "ml").forEach { unit ->
                                        DropdownMenuItem(text = { Text(unit) }, onClick = { newItemUnit = unit; unitExpanded = false })
                                    }
                                }
                            }
                        }
                    }

                    IconButton(
                        onClick = {
                            if (newItemName.isNotBlank()) {
                                val newItem = GroceryItem(
                                    itemId = UUID.randomUUID().toString(),
                                    itemName = newItemName,
                                    quantity = (newItemQty.toDoubleOrNull() ?: 1.0).coerceAtLeast(1.0),
                                    scaleUnit = newItemUnit,
                                    emoji = newItemEmojiOverride ?: EmojiSuggester.suggest(newItemName)
                                )
                                val updatedItems = items + newItem
                                items = updatedItems
                                newItemName = ""
                                newItemQty = "1"
                                newItemEmojiOverride = null
                                scrollToItemIndex(updatedItems.size, updatedItems.size)
                            }
                        },
                        colors = IconButtonDefaults.iconButtonColors(containerColor = MaterialTheme.colorScheme.primaryContainer)
                    ) {
                        Icon(Icons.Default.Add, contentDescription = stringResource(R.string.action_add_item), tint = MaterialTheme.colorScheme.onPrimaryContainer)
                    }
                }
            }
        }

        if (items.isEmpty()) {
            item {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(top = 24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f),
                        shape = CircleShape,
                        modifier = Modifier.size(64.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                Icons.Default.Add,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
                                modifier = Modifier.size(32.dp)
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        stringResource(R.string.no_items_title),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)
                    )
                    Text(
                        stringResource(R.string.no_items_desc),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
                    )
                }
            }
        } else {
            items(items, key = { it.itemId }) { item ->
                BuilderItemRow(
                    item = item,
                    onRemove = {
                        scrollJob?.cancel()
                        items = items.filter { it.itemId != item.itemId }
                    },
                    onQuantityChange = { newQuantity, newUnit ->
                        items = items.map {
                            if (it.itemId == item.itemId) it.copy(quantity = newQuantity, scaleUnit = newUnit) else it
                        }
                    }
                )
            }
        }

        item {
            Spacer(modifier = Modifier.height(16.dp))
            Button(
                onClick = {
                    val slot = if (reminderEnabled && selectedDate != null) reminderTimeSlot else ""
                    onSave(shopName, selectedDate, items, slot)
                },
                modifier = Modifier.fillMaxWidth().height(60.dp),
                shape = RoundedCornerShape(20.dp),
                enabled = shopName.isNotBlank() && items.isNotEmpty(),
                elevation = ButtonDefaults.buttonElevation(defaultElevation = 2.dp)
            ) {
                Text(stringResource(R.string.action_create_list), style = MaterialTheme.typography.labelLarge.copy(fontSize = 16.sp))
            }
            Spacer(modifier = Modifier.height(16.dp))
        }
    }
    }

    if (showEmojiPicker) {
        EmojiPickerDialog(
            onDismiss = { showEmojiPicker = false },
            onSelect = { emoji ->
                newItemEmojiOverride = emoji
                showEmojiPicker = false
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BuilderItemRow(
    item: GroceryItem,
    onRemove: () -> Unit,
    onQuantityChange: (Double, String) -> Unit
) {
    var showQuantityEditor by remember { mutableStateOf(false) }

    // enableDismissFromStartToEnd = false below already restricts the reachable anchors to
    // Settled/EndToStart, so no confirmValueChange veto is needed (that overload is deprecated).
    val dismissState = rememberSwipeToDismissBoxState(
        positionalThreshold = { it * 0.6f }
    )

    LaunchedEffect(dismissState.currentValue) {
        if (dismissState.currentValue == SwipeToDismissBoxValue.EndToStart) {
            onRemove()
        }
    }

    SwipeToDismissBox(
        state = dismissState,
        enableDismissFromStartToEnd = false,
        backgroundContent = {
            val isSwiping = dismissState.dismissDirection == SwipeToDismissBoxValue.EndToStart
            val color = if (isSwiping) MaterialTheme.colorScheme.error.copy(alpha = 0.8f) else Color.Transparent
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(vertical = 4.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(color),
                contentAlignment = Alignment.CenterEnd
            ) {
                // Only draw the icon while actively swiping — otherwise it stays rendered
                // (just over a transparent background), which shows through as a faint
                // "ghost" delete bin behind every row, especially visible in dark mode.
                if (isSwiping) {
                    Icon(
                        Icons.Default.Delete,
                        contentDescription = stringResource(R.string.action_delete),
                        tint = Color.White,
                        modifier = Modifier.padding(end = 16.dp)
                    )
                }
            }
        }
    ) {
        Surface(
            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.2f),
            shape = RoundedCornerShape(16.dp),
            border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.2f))
        ) {
            Row(
                modifier = Modifier
                    .padding(horizontal = 16.dp, vertical = 12.dp)
                    .fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "${item.emoji.ifBlank { EmojiSuggester.suggest(item.itemName) }} ${item.itemName}",
                    style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium),
                    maxLines = 1,
                    overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )

                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.3f),
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier.clickable { showQuantityEditor = true }
                ) {
                    Text(
                        text = "${item.quantity.toInt()} ${item.scaleUnit}",
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }
        }
    }

    if (showQuantityEditor) {
        BuilderItemQuantityDialog(
            initialQuantity = item.quantity,
            initialUnit = item.scaleUnit,
            onDismiss = { showQuantityEditor = false },
            onSave = { quantity, unit ->
                onQuantityChange(quantity, unit)
                showQuantityEditor = false
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BuilderItemQuantityDialog(
    initialQuantity: Double,
    initialUnit: String,
    onDismiss: () -> Unit,
    onSave: (Double, String) -> Unit
) {
    var quantityText by remember { mutableStateOf(initialQuantity.toInt().toString()) }
    var unit by remember { mutableStateOf(initialUnit) }
    var unitExpanded by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(28.dp),
        containerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
        title = {
            Text(
                stringResource(R.string.label_quantity),
                style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold)
            )
        },
        text = {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = quantityText,
                    onValueChange = { input ->
                        if (input.length <= 4 && input.all { it.isDigit() }) quantityText = input
                    },
                    label = { Text(stringResource(R.string.label_quantity)) },
                    modifier = Modifier.weight(1f),
                    singleLine = true,
                    shape = MaterialTheme.shapes.medium,
                    keyboardOptions = KeyboardOptions(keyboardType = androidx.compose.ui.text.input.KeyboardType.Number)
                )

                Box {
                    OutlinedButton(
                        onClick = { unitExpanded = true },
                        shape = MaterialTheme.shapes.medium
                    ) {
                        Text(unit)
                    }
                    DropdownMenu(
                        expanded = unitExpanded,
                        onDismissRequest = { unitExpanded = false },
                        shape = RoundedCornerShape(20.dp)
                    ) {
                        listOf("pcs", "kg", "g", "l", "ml").forEach { option ->
                            DropdownMenuItem(text = { Text(option) }, onClick = { unit = option; unitExpanded = false })
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val quantity = (quantityText.toDoubleOrNull() ?: 1.0).coerceIn(1.0, 9999.0)
                    onSave(quantity, unit)
                },
                enabled = quantityText.isNotBlank(),
                shape = RoundedCornerShape(16.dp)
            ) {
                Text(stringResource(R.string.action_save))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.action_cancel), color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EditListDialog(
    list: GroceryList,
    onDismiss: () -> Unit,
    validateDate: (Long) -> Boolean,
    onSave: (String, Long?, String) -> Unit
) {
    var name by remember { mutableStateOf(list.shopName) }
    var selectedDate by remember { mutableStateOf(list.targetDate) }
    var showDatePicker by remember { mutableStateOf(false) }
    var reminderEnabled by remember { mutableStateOf(list.reminderTimeSlot.isNotEmpty()) }
    var reminderTimeSlot by remember { mutableStateOf(list.reminderTimeSlot.ifEmpty { "Morning" }) }

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(28.dp),
        containerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
        title = {
            Text(
                stringResource(R.string.edit_list_title),
                style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold)
            )
        },
        text = {
            Column {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text(stringResource(R.string.label_list_name)) },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    shape = MaterialTheme.shapes.medium
                )

                Spacer(modifier = Modifier.height(16.dp))
                Text(stringResource(R.string.label_shopping_date), style = MaterialTheme.typography.labelLarge)
                Spacer(modifier = Modifier.height(8.dp))

                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    val dateStr = selectedDate?.let { SimpleDateFormat("dd MMM yyyy", Locale.getDefault()).format(Date(it)) }
                        ?: stringResource(R.string.no_date_set)
                    OutlinedButton(
                        onClick = { showDatePicker = true },
                        modifier = Modifier.weight(1f),
                        shape = MaterialTheme.shapes.medium
                    ) {
                        Text(dateStr, color = MaterialTheme.colorScheme.onSurface)
                    }
                    if (selectedDate != null) {
                        IconButton(onClick = { selectedDate = null }) {
                            Icon(Icons.Default.Close, contentDescription = stringResource(R.string.action_clear_date))
                        }
                    }
                }

                if (showDatePicker) {
                    val datePickerState = rememberDatePickerState(
                        initialSelectedDateMillis = selectedDate ?: System.currentTimeMillis(),
                        selectableDates = object : SelectableDates {
                            override fun isSelectableDate(utcTimeMillis: Long): Boolean {
                                return validateDate(utcTimeMillis)
                            }
                        }
                    )
                    DatePickerDialog(
                        onDismissRequest = { showDatePicker = false },
                        confirmButton = {
                            TextButton(onClick = {
                                selectedDate = datePickerState.selectedDateMillis
                                    ?.let { utcDateMillisToLocalMidnight(it) } ?: selectedDate
                                showDatePicker = false
                            }) { Text(stringResource(R.string.action_ok)) }
                        }
                    ) {
                        DatePicker(state = datePickerState)
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(stringResource(R.string.label_reminder), style = MaterialTheme.typography.labelLarge)
                    Switch(
                        checked = reminderEnabled,
                        onCheckedChange = { reminderEnabled = it },
                        enabled = selectedDate != null
                    )
                }
                if (selectedDate == null) {
                    Text(
                        stringResource(R.string.reminder_needs_date_hint),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                        modifier = Modifier.padding(top = 4.dp)
                    )
                } else if (reminderEnabled) {
                    Spacer(modifier = Modifier.height(8.dp))
                    val timeSlots = listOf(
                        "Morning" to stringResource(R.string.time_slot_morning),
                        "Afternoon" to stringResource(R.string.time_slot_afternoon),
                        "Evening" to stringResource(R.string.time_slot_evening),
                        "Night" to stringResource(R.string.time_slot_night)
                    )
                    SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                        timeSlots.forEachIndexed { index, (key, label) ->
                            SegmentedButton(
                                shape = SegmentedButtonDefaults.itemShape(index = index, count = timeSlots.size),
                                onClick = { reminderTimeSlot = key },
                                selected = reminderTimeSlot == key
                            ) {
                                Text(
                                    label,
                                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                    maxLines = 1,
                                    overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val slot = if (reminderEnabled && selectedDate != null) reminderTimeSlot else ""
                    onSave(name.trim(), selectedDate, slot)
                },
                enabled = name.isNotBlank(),
                shape = RoundedCornerShape(16.dp)
            ) {
                Text(stringResource(R.string.action_save))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.action_cancel), color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    )
}
