package com.geniusbuild.kadeyamu.ui.list

import androidx.activity.compose.BackHandler
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.geniusbuild.kadeyamu.data.model.GroceryItem
import com.geniusbuild.kadeyamu.data.model.GroceryList

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ListDetailView(
    list: GroceryList,
    onBack: () -> Unit,
    onToggleItem: (String, String) -> Unit,
    onUpdateQty: (String, String, Double) -> Unit,
    onAddItem: (String, GroceryItem) -> Unit,
    onDeleteItem: (String, String) -> Unit
) {
    var newItemName by remember { mutableStateOf("") }
    var newItemQty by remember { mutableStateOf("1") }
    var newItemUnit by remember { mutableStateOf("pcs") }
    
    val collectedCount = list.items.count { it.isCollected }
    val totalCount = list.items.size
    val progress = if (totalCount > 0) collectedCount.toFloat() / totalCount else 0f
    val isAllDone = totalCount > 0 && collectedCount == totalCount

    BackHandler { onBack() }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.surface,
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
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", modifier = Modifier.size(20.dp))
                    }
                    
                    Spacer(modifier = Modifier.width(16.dp))
                    
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = list.shopName, 
                            style = MaterialTheme.typography.headlineSmall.copy(
                                fontWeight = FontWeight.Bold,
                                letterSpacing = (-0.02).sp
                            )
                        )
                        Text(
                            text = if (isAllDone) "All items collected! 🎉" else "$collectedCount of $totalCount items",
                            style = MaterialTheme.typography.labelMedium,
                            color = if (isAllDone) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)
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
                // Progress Card
                item {
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp)
                            .padding(bottom = 24.dp),
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.1f),
                        shape = RoundedCornerShape(24.dp),
                        border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.05f))
                    ) {
                        Column(modifier = Modifier.padding(20.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    "Shopping Progress", 
                                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Text(
                                    "${(progress * 100).toInt()}%", 
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                            Spacer(modifier = Modifier.height(12.dp))
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(10.dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f))
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth(progress)
                                        .fillMaxHeight()
                                        .clip(CircleShape)
                                        .background(
                                            Brush.horizontalGradient(
                                                listOf(
                                                    MaterialTheme.colorScheme.primaryContainer,
                                                    MaterialTheme.colorScheme.primary
                                                )
                                            )
                                        )
                                )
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
                            onUpdateQty = { delta -> onUpdateQty(list.listId, item.itemId, delta) },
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
                            text = "Collected",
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
                            onUpdateQty = { delta -> onUpdateQty(list.listId, item.itemId, delta) },
                            onDelete = { onDeleteItem(list.listId, item.itemId) },
                            isArchived = list.status == "expired"
                        )
                    }
                }
            }

            // High-Polish Floating Quick Add Bar
            if (list.status == "active") {
                Surface(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(horizontal = 16.dp)
                        .padding(bottom = 16.dp)
                        .imePadding() // Automatically move up with keyboard
                        .navigationBarsPadding()
                        .fillMaxWidth(),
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
                            placeholder = { Text("Add item...", style = MaterialTheme.typography.bodyMedium) },
                            modifier = Modifier.weight(1f),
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
                                TextField(
                                    value = newItemQty,
                                    onValueChange = { input ->
                                        if (input.all { it.isDigit() }) {
                                            val value = input.toIntOrNull() ?: 0
                                            if (value <= 9999) {
                                                newItemQty = if (input.isEmpty()) "" else value.toString()
                                            }
                                        }
                                    },
                                    modifier = Modifier.width(60.dp),
                                    colors = TextFieldDefaults.colors(
                                        focusedContainerColor = Color.Transparent,
                                        unfocusedContainerColor = Color.Transparent,
                                        focusedIndicatorColor = Color.Transparent,
                                        unfocusedIndicatorColor = Color.Transparent
                                    ),
                                    textStyle = MaterialTheme.typography.bodyMedium.copy(
                                        textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                                        fontWeight = FontWeight.Bold
                                    ),
                                    singleLine = true,
                                    keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(
                                        keyboardType = androidx.compose.ui.text.input.KeyboardType.Number
                                    )
                                )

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
                                        onDismissRequest = { unitExpanded = false }
                                    ) {
                                        listOf("pcs", "kg", "g", "l").forEach { unit ->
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
                                            scaleUnit = newItemUnit
                                        )
                                    )
                                    newItemName = ""
                                    newItemQty = "1"
                                }
                            },
                            modifier = Modifier
                                .size(48.dp)
                                .background(MaterialTheme.colorScheme.primary, CircleShape)
                        ) {
                            Icon(Icons.Default.Add, contentDescription = "Add", tint = MaterialTheme.colorScheme.onPrimary)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun ItemRow(
    modifier: Modifier = Modifier,
    item: GroceryItem,
    onToggle: () -> Unit,
    onUpdateQty: (Double) -> Unit,
    onDelete: () -> Unit,
    isArchived: Boolean
) {
    val isCollected = item.isCollected
    val backgroundColor = if (isCollected) MaterialTheme.colorScheme.surfaceContainerLow else MaterialTheme.colorScheme.surfaceContainerLowest
    val opacity = if (isArchived) 0.6f else if (isCollected) 0.8f else 1.0f

    val dismissState = rememberSwipeToDismissBoxState(
        confirmValueChange = {
            !isArchived && it == SwipeToDismissBoxValue.EndToStart
        },
        // A deliberately high threshold (60% of width) so an incidental horizontal
        // wobble during a vertical scroll can't accidentally cross it and trigger a delete.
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
                        contentDescription = "Delete",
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
                .padding(horizontal = 16.dp, vertical = 6.dp)
                .alpha(opacity)
                .clip(RoundedCornerShape(20.dp))
                .clickable(enabled = !isArchived) { onToggle() },
            color = backgroundColor,
            shape = RoundedCornerShape(20.dp),
            border = if (!isCollected) androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.2f)) else null,
            tonalElevation = if (isCollected) 0.dp else 2.dp
        ) {
            Column {
                Row(
                    modifier = Modifier.padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = item.itemName,
                            style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium),
                            textDecoration = if (isCollected) TextDecoration.LineThrough else null,
                            color = if (isCollected) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                        )
                        Text(
                            text = "${item.quantity.toInt()} ${item.scaleUnit}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)
                        )
                    }

                    Spacer(modifier = Modifier.width(12.dp))

                    Box(
                        modifier = Modifier
                            .size(24.dp)
                            .clip(CircleShape)
                            .background(
                                if (isCollected) MaterialTheme.colorScheme.primary 
                                else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        if (isCollected) {
                            Icon(
                                Icons.Default.CheckCircle, 
                                contentDescription = null, 
                                tint = MaterialTheme.colorScheme.onPrimary,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }

                if (!isArchived && !isCollected) {
                    HorizontalDivider(
                        modifier = Modifier.padding(horizontal = 12.dp),
                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.2f)
                    )
                    
                    Row(
                        modifier = Modifier
                            .padding(horizontal = 8.dp, vertical = 4.dp)
                            .fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            modifier = Modifier.padding(vertical = 4.dp)
                        ) {
                            IconButton(
                                onClick = { onUpdateQty(-1.0) },
                                modifier = Modifier
                                    .size(36.dp)
                                    .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.2f), CircleShape),
                                enabled = item.quantity > 1.0
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Remove, 
                                    contentDescription = "Decrease", 
                                    modifier = Modifier.size(18.dp),
                                    tint = if (item.quantity > 1.0) MaterialTheme.colorScheme.primary 
                                           else MaterialTheme.colorScheme.outlineVariant
                                )
                            }
                            Text(
                                text = item.quantity.toInt().toString(),
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                modifier = Modifier.widthIn(min = 24.dp),
                                textAlign = androidx.compose.ui.text.style.TextAlign.Center
                            )
                            IconButton(
                                onClick = { onUpdateQty(1.0) },
                                modifier = Modifier
                                    .size(36.dp)
                                    .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.1f), CircleShape),
                                enabled = item.quantity < 9999.0
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Add, 
                                    contentDescription = "Increase", 
                                    modifier = Modifier.size(18.dp),
                                    tint = if (item.quantity < 9999.0) MaterialTheme.colorScheme.primary
                                           else MaterialTheme.colorScheme.outlineVariant
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
