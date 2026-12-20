package com.geniusbuild.kadeyamu.ui.list

import androidx.activity.compose.BackHandler
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.History
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.geniusbuild.kadeyamu.R
import com.geniusbuild.kadeyamu.data.model.GroceryItem
import com.geniusbuild.kadeyamu.data.model.GroceryList
import com.geniusbuild.kadeyamu.ui.components.EmojiPickerDialog
import com.geniusbuild.kadeyamu.ui.components.ItemSuggestionRow
import com.geniusbuild.kadeyamu.ui.components.scaffoldContentWindowInsets
import com.geniusbuild.kadeyamu.utils.EmojiSuggester

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ListDetailView(
    list: GroceryList,
    onBack: () -> Unit,
    onToggleItem: (String, String) -> Unit,
    onEditItem: (String, String, String, Double, String, String) -> Unit,
    onAddItem: (String, GroceryItem) -> Unit,
    onDeleteItem: (String, String) -> Unit,
    onNavigateToHistory: () -> Unit,
    itemSuggestions: List<GroceryItem> = emptyList()
) {
    var newItemName by remember { mutableStateOf("") }
    var newItemQty by remember { mutableStateOf("1") }
    var newItemUnit by remember { mutableStateOf("pcs") }
    var newItemEmojiOverride by remember { mutableStateOf<String?>(null) }

    val collectedCount = list.items.count { it.isCollected }
    val totalCount = list.items.size
    val progress = if (totalCount > 0) collectedCount.toFloat() / totalCount else 0f
    val animatedProgress by animateFloatAsState(targetValue = progress, label = "progress_ring")
    val isAllDone = totalCount > 0 && collectedCount == totalCount

    BackHandler { onBack() }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.surface,
        contentWindowInsets = scaffoldContentWindowInsets,
        topBar = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier
                            .size(40.dp)
                            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f), CircleShape)
                    ) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.action_back), modifier = Modifier.size(20.dp))
                    }
                    
                    Spacer(modifier = Modifier.width(16.dp))
                    
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.lists_header_title), 
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
                            )
                        )
                        Text(
                            text = if (isAllDone) stringResource(R.string.all_items_collected) else pluralStringResource(R.plurals.items_collected_progress, totalCount, collectedCount, totalCount),
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
                            color = if (isAllDone) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
                        )
                    }
                }
            }
        }
    ) { padding ->
        Box(modifier = Modifier.fillMaxSize().padding(padding)) {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(top = 16.dp, bottom = 140.dp)
            ) {
                // Progress Card — list name sits in its own block up top, in the
                // surface's text color, with a divider before the primary-colored
                // progress stats so the two don't blur into one visual unit.
                item {
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 24.dp)
                            .padding(bottom = 32.dp),
                        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.04f),
                        shape = RoundedCornerShape(28.dp)
                    ) {
                        Column(modifier = Modifier.padding(24.dp)) {
                            Text(
                                list.shopName,
                                style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Black),
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                            )
                            Spacer(modifier = Modifier.height(16.dp))
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
                            Spacer(modifier = Modifier.height(16.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    stringResource(R.string.shopping_progress_title),
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Box(
                                    modifier = Modifier.size(56.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    CircularProgressIndicator(
                                        progress = { 1f },
                                        modifier = Modifier.fillMaxSize(),
                                        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.1f),
                                        strokeWidth = 5.dp,
                                        strokeCap = StrokeCap.Round
                                    )
                                    CircularProgressIndicator(
                                        progress = { animatedProgress },
                                        modifier = Modifier.fillMaxSize(),
                                        color = MaterialTheme.colorScheme.primary,
                                        strokeWidth = 5.dp,
                                        strokeCap = StrokeCap.Round
                                    )
                                    Text(
                                        "${(animatedProgress * 100).toInt()}%",
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Black),
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }
                        }
                    }
                }

                val groups = list.items.groupBy { it.isCollected }
                
                // Active Items
                val activeItems = groups[false] ?: emptyList()
                if (activeItems.isNotEmpty()) {
                    items(activeItems, key = { it.itemId }) { item ->
                        ItemRow(
                            modifier = Modifier.animateItem(),
                            item = item,
                            onToggle = { onToggleItem(list.listId, item.itemId) },
                            onEdit = { name, quantity, unit, emoji -> onEditItem(list.listId, item.itemId, name, quantity, unit, emoji) },
                            onDelete = { onDeleteItem(list.listId, item.itemId) },
                            isArchived = list.status == "expired"
                        )
                    }
                }

                // Completed Section
                val completedItems = groups[true] ?: emptyList()
                if (completedItems.isNotEmpty()) {
                    item {
                        Text(
                            text = stringResource(R.string.section_collected),
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                            modifier = Modifier.padding(horizontal = 24.dp, vertical = 16.dp)
                        )
                    }
                    items(completedItems, key = { it.itemId }) { item ->
                        ItemRow(
                            modifier = Modifier.animateItem(),
                            item = item,
                            onToggle = { onToggleItem(list.listId, item.itemId) },
                            onEdit = { name, quantity, unit, emoji -> onEditItem(list.listId, item.itemId, name, quantity, unit, emoji) },
                            onDelete = { onDeleteItem(list.listId, item.itemId) },
                            isArchived = list.status == "expired"
                        )
                    }
                }

                // Suggested Section from Reference
                item {
                    Column(modifier = Modifier.padding(vertical = 32.dp)) {
                        Text(
                            // Uppercased the way ProfileSection does it, rather than baked into
                            // the string, so translations aren't forced to carry the styling.
                            stringResource(R.string.suggested_lists_title).uppercase(),
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 1.sp
                            ),
                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                            modifier = Modifier.padding(horizontal = 24.dp).padding(bottom = 16.dp)
                        )
                        
                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp),
                            shape = RoundedCornerShape(32.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)
                        ) {
                            Column {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(180.dp)
                                        .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
                                ) {
                                    // Use a relevant brand image
                                    androidx.compose.foundation.Image(
                                        painter = androidx.compose.ui.res.painterResource(id = R.drawable.food),
                                        contentDescription = null,
                                        modifier = Modifier.fillMaxSize(),
                                        contentScale = androidx.compose.ui.layout.ContentScale.Crop
                                    )
                                }
                                Column(modifier = Modifier.padding(24.dp)) {
                                    Text(
                                        stringResource(R.string.detail_reuse_card_title),
                                        style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Black)
                                    )
                                    Text(
                                        stringResource(R.string.detail_reuse_card_desc),
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                                        modifier = Modifier.padding(vertical = 8.dp)
                                    )
                                    // No explicit colors: the Material defaults are already
                                    // primary/onPrimary, which the hardcoded green was imitating
                                    // in light mode and clashing with in dark.
                                    Button(
                                        onClick = { onNavigateToHistory() },
                                        modifier = Modifier.fillMaxWidth().padding(top = 16.dp),
                                        shape = RoundedCornerShape(16.dp)
                                    ) {
                                        Icon(Icons.Default.History, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text(stringResource(R.string.action_view_history))
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // High-Polish Floating Quick Add Bar
            if (list.status == "active") {
                Column(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(horizontal = 16.dp)
                        .padding(bottom = 16.dp)
                        .imePadding() // Automatically move up with keyboard
                        .navigationBarsPadding()
                        .fillMaxWidth()
                ) {
                    ItemSuggestionRow(
                        query = newItemName,
                        suggestions = itemSuggestions,
                        onPick = { picked ->
                            newItemName = picked.itemName
                            newItemUnit = picked.scaleUnit
                            newItemEmojiOverride = picked.emoji.ifBlank { null }
                        },
                        modifier = Modifier.padding(bottom = 8.dp)
                    )
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.95f),
                        shape = RoundedCornerShape(32.dp),
                        shadowElevation = 16.dp,
                        tonalElevation = 8.dp
                    ) {
                        Row(
                            modifier = Modifier.padding(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            TextField(
                                value = newItemName,
                                onValueChange = { newItemName = it },
                                modifier = Modifier.weight(1f),
                                placeholder = {
                                    Text(
                                        stringResource(R.string.label_item_name),
                                        style = MaterialTheme.typography.labelSmall,
                                        maxLines = 1,
                                        overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                                    )
                                },
                                shape = RoundedCornerShape(24.dp),
                                colors = TextFieldDefaults.colors(
                                    focusedContainerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f),
                                    unfocusedContainerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f),
                                    focusedIndicatorColor = Color.Transparent,
                                    unfocusedIndicatorColor = Color.Transparent
                                ),
                                singleLine = true
                            )

                            Surface(
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f),
                                shape = RoundedCornerShape(24.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.padding(horizontal = 4.dp)
                                ) {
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

                                    Text(
                                        text = qtyInt.toString(),
                                        modifier = Modifier.widthIn(min = 24.dp),
                                        style = MaterialTheme.typography.bodyMedium.copy(
                                            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                                            fontWeight = FontWeight.Bold
                                        )
                                    )

                                    IconButton(
                                        onClick = { if (qtyInt < 9999) newItemQty = (qtyInt + 1).toString() },
                                        modifier = Modifier.size(32.dp)
                                    ) {
                                        Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                                    }

                                    Box(modifier = Modifier.width(1.dp).height(16.dp).background(MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)))

                                    var unitExpanded by remember { mutableStateOf(false) }
                                    Box {
                                        TextButton(
                                            onClick = { unitExpanded = true },
                                            contentPadding = PaddingValues(horizontal = 8.dp)
                                        ) {
                                            Text(newItemUnit, style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold))
                                        }
                                        DropdownMenu(
                                            expanded = unitExpanded,
                                            onDismissRequest = { unitExpanded = false },
                                            shape = RoundedCornerShape(20.dp)
                                        ) {
                                            listOf("pcs", "kg", "g", "l", "ml").forEach { unit ->
                                                DropdownMenuItem(
                                                    text = { Text(unit) },
                                                    onClick = {
                                                        newItemUnit = unit
                                                        unitExpanded = false
                                                    }
                                                )
                                            }
                                        }
                                    }
                                }
                            }

                            IconButton(
                                onClick = {
                                    if (newItemName.isNotBlank()) {
                                        onAddItem(
                                            list.listId,
                                            GroceryItem(
                                                itemName = newItemName,
                                                quantity = newItemQty.toDoubleOrNull() ?: 1.0,
                                                scaleUnit = newItemUnit,
                                                // Keeps the emoji a picked suggestion came with, which
                                                // may be one the user chose by hand for that item.
                                                emoji = newItemEmojiOverride
                                                    ?: EmojiSuggester.suggest(newItemName)
                                            )
                                        )
                                        newItemName = ""
                                        newItemQty = "1"
                                        newItemEmojiOverride = null
                                    }
                                },
                                modifier = Modifier
                                    .size(48.dp)
                                    .background(MaterialTheme.colorScheme.primary, CircleShape)
                            ) {
                                Icon(Icons.Default.Add, contentDescription = stringResource(R.string.action_add), tint = MaterialTheme.colorScheme.onPrimary)
                            }
                        }
                    }
                }
            }
        }
    }

}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun ItemRow(
    modifier: Modifier = Modifier,
    item: GroceryItem,
    onToggle: () -> Unit,
    onEdit: (String, Double, String, String) -> Unit,
    onDelete: () -> Unit,
    isArchived: Boolean
) {
    var showEditDialog by remember { mutableStateOf(false) }
    val isCollected = item.isCollected
    val opacity = if (isArchived) 0.6f else if (isCollected) 0.8f else 1.0f

    // enableDismissFromStartToEnd = false and enableDismissFromEndToStart = !isArchived below
    // already restrict the reachable anchors, so no confirmValueChange veto is needed here
    // (that overload is deprecated).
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
        enableDismissFromEndToStart = !isArchived,
        backgroundContent = {
            val isDismissing = dismissState.targetValue == SwipeToDismissBoxValue.EndToStart
            // Only tint/show the delete bin while actively swiping; otherwise it stays
            // transparent so it can't bleed through content rendered with alpha < 1 (e.g. collected items).
            val isSwiping = dismissState.dismissDirection == SwipeToDismissBoxValue.EndToStart
            val backgroundColor by animateColorAsState(
                when {
                    isDismissing -> MaterialTheme.colorScheme.error
                    isSwiping -> MaterialTheme.colorScheme.error.copy(alpha = 0.2f)
                    else -> Color.Transparent
                },
                label = "swipe_bg"
            )

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 16.dp, vertical = 6.dp)
                    .clip(RoundedCornerShape(20.dp))
                    .background(backgroundColor),
                contentAlignment = Alignment.CenterEnd
            ) {
                if (isSwiping) {
                    Icon(
                        Icons.Default.Delete,
                        contentDescription = stringResource(R.string.action_delete),
                        tint = if (isDismissing) Color.White else MaterialTheme.colorScheme.error,
                        modifier = Modifier.padding(end = 24.dp)
                    )
                }
            }
        }
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 4.dp)
                .alpha(opacity)
                .clip(RoundedCornerShape(24.dp))
                .combinedClickable(
                    enabled = !isArchived,
                    onClick = onToggle,
                    onLongClick = { showEditDialog = true }
                ),
            color = MaterialTheme.colorScheme.surface,
            shape = RoundedCornerShape(24.dp),
            border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.3f)),
            tonalElevation = if (isCollected) 0.dp else 1.dp
        ) {
            Row(
                modifier = Modifier.padding(16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    modifier = Modifier.size(48.dp),
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            text = item.emoji.ifBlank { EmojiSuggester.suggest(item.itemName) },
                            fontSize = 20.sp
                        )
                    }
                }
                
                Spacer(modifier = Modifier.width(16.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = item.itemName,
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontWeight = FontWeight.Bold,
                            color = if (isCollected) MaterialTheme.colorScheme.onSurface.copy(alpha = 0.4f) else MaterialTheme.colorScheme.onSurface
                        ),
                        textDecoration = if (isCollected) TextDecoration.LineThrough else null,
                        maxLines = 1,
                        overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${item.quantity.toInt()} ${item.scaleUnit}",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f)
                    )
                }

                Box(
                    modifier = Modifier
                        .size(24.dp)
                        .clip(CircleShape)
                        .background(
                            if (isCollected) MaterialTheme.colorScheme.primary 
                            else Color.Transparent
                        )
                        .border(
                            1.5.dp, 
                            if (isCollected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f),
                            CircleShape
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    if (isCollected) {
                        Icon(
                            Icons.Default.Check,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }
        }
    }

    if (showEditDialog) {
        EditItemDialog(
            item = item,
            onDismiss = { showEditDialog = false },
            onSave = { name, quantity, unit, emoji ->
                onEdit(name, quantity, unit, emoji)
                showEditDialog = false
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EditItemDialog(
    item: GroceryItem,
    onDismiss: () -> Unit,
    onSave: (String, Double, String, String) -> Unit
) {
    var name by remember { mutableStateOf(item.itemName) }
    var quantityText by remember {
        mutableStateOf(
            if (item.quantity == item.quantity.toLong().toDouble()) item.quantity.toLong().toString()
            else item.quantity.toString()
        )
    }
    var unit by remember { mutableStateOf(item.scaleUnit) }
    var unitExpanded by remember { mutableStateOf(false) }
    var emojiOverride by remember { mutableStateOf<String?>(null) }
    var showEmojiPicker by remember { mutableStateOf(false) }

    // Follow the suggester as the name changes, unless the user picked a custom
    // emoji this session or the name is unchanged (keep the item's existing emoji then).
    val currentEmoji = emojiOverride
        ?: if (name.trim() == item.itemName) item.emoji.ifBlank { EmojiSuggester.suggest(name) }
        else EmojiSuggester.suggest(name)

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(28.dp),
        containerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
        title = {
            Text(
                stringResource(R.string.edit_item_title),
                style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold)
            )
        },
        text = {
            Column {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text(stringResource(R.string.label_item_name)) },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    shape = MaterialTheme.shapes.medium,
                    leadingIcon = {
                        IconButton(
                            onClick = { showEmojiPicker = true },
                            modifier = Modifier.size(32.dp)
                        ) {
                            Text(currentEmoji, fontSize = 18.sp)
                        }
                    }
                )

                Spacer(modifier = Modifier.height(16.dp))

                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    OutlinedTextField(
                        value = quantityText,
                        onValueChange = { input ->
                            if (input.matches(Regex("^\\d{0,4}(\\.\\d{0,2})?$"))) {
                                val value = input.toDoubleOrNull() ?: 0.0
                                if (value <= 9999.0) quantityText = input
                            }
                        },
                        label = { Text(stringResource(R.string.label_quantity)) },
                        modifier = Modifier.weight(1f),
                        singleLine = true,
                        shape = MaterialTheme.shapes.medium,
                        keyboardOptions = KeyboardOptions(keyboardType = androidx.compose.ui.text.input.KeyboardType.Decimal)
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
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val quantity = quantityText.toDoubleOrNull()?.coerceIn(1.0, 9999.0) ?: 1.0
                    onSave(name.trim(), quantity, unit, currentEmoji)
                },
                enabled = name.isNotBlank() && quantityText.isNotBlank(),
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

    if (showEmojiPicker) {
        EmojiPickerDialog(
            onDismiss = { showEmojiPicker = false },
            onSelect = { emoji ->
                emojiOverride = emoji
                showEmojiPicker = false
            }
        )
    }
}
