package com.geniusbuild.kadeyamu.ui.components

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.geniusbuild.kadeyamu.R
import androidx.compose.ui.res.stringResource

private val QUICK_EMOJI_OPTIONS = listOf(
    "🛒", "🥛", "🧀", "🥚", "🍞", "🍗", "🥩", "🐟",
    "🍎", "🍌", "🍊", "🍇", "🍅", "🥔", "🥕", "🧅",
    "🥦", "🥬", "🍚", "🍝", "🧃", "☕", "🍵", "🥤",
    "🧂", "🧻", "🧼", "🧴", "💊", "🐾", "📦", "🎁"
)

/** Small tappable circle showing the current/suggested emoji; opens [EmojiPickerDialog] on tap. */
@Composable
fun EmojiPreviewButton(
    emoji: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val description = stringResource(R.string.action_choose_emoji)
    Surface(
        onClick = onClick,
        modifier = modifier.size(48.dp).semantics { contentDescription = description },
        shape = CircleShape,
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(emoji, fontSize = 20.sp)
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun EmojiPickerDialog(
    onDismiss: () -> Unit,
    onSelect: (String) -> Unit
) {
    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surfaceContainerHighest
        ) {
            Column(modifier = Modifier.padding(20.dp)) {
                Text(
                    stringResource(R.string.emoji_picker_title),
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                )
                androidx.compose.foundation.layout.Spacer(modifier = Modifier.height(16.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    QUICK_EMOJI_OPTIONS.forEach { emoji ->
                        Surface(
                            onClick = { onSelect(emoji) },
                            modifier = Modifier.size(44.dp),
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(emoji, fontSize = 18.sp)
                            }
                        }
                    }
                }
            }
        }
    }
}
