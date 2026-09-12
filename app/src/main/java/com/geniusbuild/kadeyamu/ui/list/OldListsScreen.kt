package com.geniusbuild.kadeyamu.ui.list

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.geniusbuild.kadeyamu.R
import com.geniusbuild.kadeyamu.data.model.GroceryList
import com.geniusbuild.kadeyamu.ui.components.BrandedHeaderImage
import com.geniusbuild.kadeyamu.ui.components.scaffoldContentWindowInsets
import com.geniusbuild.kadeyamu.utils.EmojiSuggester
import java.text.SimpleDateFormat
import java.util.*

@Composable
fun OldListsScreen(
    listViewModel: ListViewModel,
    onNavigateToCurrent: () -> Unit,
    onShowSnackbar: (String, String, () -> Unit) -> Unit
) {
    val uiState by listViewModel.uiState.collectAsState()
    val context = LocalContext.current
    var listToRollover by remember { mutableStateOf<GroceryList?>(null) }

    // Resolved here (composable context) so they can be used inside the plain
    // (non-@Composable) onClick lambdas below.
    val okLabel = stringResource(R.string.action_ok)
    val listDeletedMessage = stringResource(R.string.list_deleted_message)
    val listReusedMessage = stringResource(R.string.list_reused_message)

    Scaffold(
        containerColor = MaterialTheme.colorScheme.surface,
        contentWindowInsets = scaffoldContentWindowInsets
    ) { padding ->
        LazyVerticalGrid(
            columns = GridCells.Fixed(1),
            verticalArrangement = Arrangement.spacedBy(16.dp),
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentPadding = PaddingValues(top = 24.dp, bottom = 120.dp)
        ) {
            item(span = { GridItemSpan(1) }) {
                Column(modifier = Modifier.padding(horizontal = 24.dp)) {
                    BrandedHeaderImage()
                    Spacer(modifier = Modifier.height(16.dp))
                    Text(
                        stringResource(R.string.history_header_title),
                        style = MaterialTheme.typography.headlineMedium.copy(
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 28.sp
                        ),
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        stringResource(R.string.history_header_subtitle),
                        style = MaterialTheme.typography.bodyLarge.copy(
                            fontWeight = FontWeight.Medium
                        ),
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f)
                    )
                }
            }

            items(uiState.archivedLists, key = { it.listId }) { list ->
                val favourite = uiState.favouriteLists.find { it.sourceListId == list.listId }
                SwipeToDismissArchivedCard(
                    modifier = Modifier.animateItem(),
                    list = list,
                    onClick = { listToRollover = list },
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

        if (listToRollover != null) {
            val list = listToRollover!! // Safe
            AlertDialog(
                onDismissRequest = { listToRollover = null },
                shape = RoundedCornerShape(28.dp),
                containerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                confirmButton = {
                    Button(
                        onClick = {
                            listViewModel.rolloverList(list)
                            listToRollover = null
                            onShowSnackbar(listReusedMessage, okLabel) {}
                            onNavigateToCurrent()
                        },
                        shape = RoundedCornerShape(16.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary
                        )
                    ) { Text(stringResource(R.string.action_reuse_list)) }
                },
                dismissButton = {
                    TextButton(onClick = { listToRollover = null }) {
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
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SwipeToDismissArchivedCard(
    modifier: Modifier = Modifier,
    list: GroceryList,
    onClick: () -> Unit,
    onDelete: () -> Unit,
    isFavourited: Boolean,
    onToggleFavourite: () -> Unit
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
            val backgroundColor by animateColorAsState(
                if (isDismissing) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.3f),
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
    ) {
        Box(modifier = Modifier.padding(horizontal = 16.dp)) {
            ArchivedListCard(
                list = list,
                onClick = onClick,
                isFavourited = isFavourited,
                onToggleFavourite = onToggleFavourite
            )
        }
    }
}

@Composable
fun ArchivedListCard(
    list: GroceryList,
    onClick: () -> Unit,
    isFavourited: Boolean,
    onToggleFavourite: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onClick() },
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
        Column(
            modifier = Modifier.padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = list.shopName, 
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold, fontSize = 20.sp),
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.8f),
                        maxLines = 1,
                        overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                    )
                    val date = list.targetDate?.let { SimpleDateFormat("dd MMM", Locale.getDefault()).format(Date(it)) }
                        ?: stringResource(R.string.no_date_set)
                    Text(
                        text = date, 
                        style = MaterialTheme.typography.labelMedium, 
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
                    )
                }
                
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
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

                    Surface(
                        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.08f),
                        shape = CircleShape,
                        modifier = Modifier.size(32.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                Icons.Default.Restore,
                                contentDescription = stringResource(R.string.action_restore),
                                modifier = Modifier.size(16.dp),
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
            }
            
            if (list.items.isNotEmpty()) {
                androidx.compose.foundation.layout.FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.alpha(0.8f)
                ) {
                    list.items.take(3).forEach { item ->
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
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
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
