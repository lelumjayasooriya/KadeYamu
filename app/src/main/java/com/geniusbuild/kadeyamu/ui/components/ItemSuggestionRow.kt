package com.geniusbuild.kadeyamu.ui.components

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.SuggestionChipDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.geniusbuild.kadeyamu.data.model.GroceryItem
import com.geniusbuild.kadeyamu.utils.EmojiSuggester

/** How many suggestions to offer at once — enough to be useful, few enough to stay scannable. */
private const val MAX_SUGGESTIONS = 5

/**
 * Chips for previously-bought items matching [query], newest input first. Renders nothing until
 * the user starts typing, so it never takes up space in the idle state.
 *
 * Tapping a chip calls [onPick] to fill the caller's input fields rather than committing the item,
 * matching how the favourite-store chips behave in the create screen.
 */
@Composable
fun ItemSuggestionRow(
    query: String,
    suggestions: List<GroceryItem>,
    onPick: (GroceryItem) -> Unit,
    modifier: Modifier = Modifier
) {
    val matches = remember(query, suggestions) {
        val trimmed = query.trim()
        if (trimmed.isEmpty()) {
            emptyList()
        } else {
            suggestions
                .filter { it.itemName.contains(trimmed, ignoreCase = true) }
                // An exact match is already typed out — offering it back adds nothing.
                .filterNot { it.itemName.equals(trimmed, ignoreCase = true) }
                .take(MAX_SUGGESTIONS)
        }
    }

    if (matches.isEmpty()) return

    Row(
        modifier = modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        matches.forEach { item ->
            SuggestionChip(
                onClick = { onPick(item) },
                label = {
                    Text("${item.emoji.ifBlank { EmojiSuggester.suggest(item.itemName) }} ${item.itemName}")
                },
                colors = SuggestionChipDefaults.suggestionChipColors(
                    containerColor = Color.Transparent,
                    labelColor = MaterialTheme.colorScheme.onSurfaceVariant
                ),
                border = SuggestionChipDefaults.suggestionChipBorder(
                    enabled = true,
                    borderColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
                ),
                shape = RoundedCornerShape(12.dp)
            )
        }
    }
}
