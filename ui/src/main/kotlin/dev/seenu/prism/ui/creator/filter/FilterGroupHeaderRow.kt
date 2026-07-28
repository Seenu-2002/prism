package dev.seenu.prism.ui.creator.filter

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import dev.seenu.prism.core.query.FilterGroupOperator

/**
 * Shared header row for a filter group, showing the AND/OR selector and remove action.
 * Wording depends on whether the group is the root draft node.
 */
@Composable
internal fun FilterGroupHeaderRow(
    title: String,
    operator: FilterGroupOperator,
    isRoot: Boolean,
    onOperatorChanged: (FilterGroupOperator) -> Unit,
    onRemove: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            "Match",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        FilterChip(
            selected = operator == FilterGroupOperator.AND,
            onClick = { onOperatorChanged(FilterGroupOperator.AND) },
            label = { Text("ALL") }
        )
        FilterChip(
            selected = operator == FilterGroupOperator.OR,
            onClick = { onOperatorChanged(FilterGroupOperator.OR) },
            label = { Text("ANY") }
        )
        Text(
            "conditions",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(1f)
        )
        IconButton(onClick = onRemove) {
            Icon(
                Icons.Filled.Close,
                contentDescription = groupRemoveContentDescription(isRoot),
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

/** Returns the remove action label for a filter group. */
internal fun groupRemoveContentDescription(isRoot: Boolean): String =
    if (isRoot) "Clear filters" else "Remove group"

/** Returns the add-condition action label shown in a group. */
internal fun addConditionLabel(): String = "+ Add condition"

/** Returns the add-group action label shown in a group. */
internal fun addGroupLabel(): String = "+ Add group"
