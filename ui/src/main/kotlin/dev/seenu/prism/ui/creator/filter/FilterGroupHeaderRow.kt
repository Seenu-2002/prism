package dev.seenu.prism.ui.creator.filter

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import dev.seenu.prism.core.query.FilterGroupOperator

/**
 * Shared header row for a filter group, showing the group label, AND/OR selector, and remove
 * action with wording that depends on whether the group is the root draft node.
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
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        SingleChoiceSegmentedButtonRow {
            FilterGroupOperator.entries.forEachIndexed { index, candidate ->
                SegmentedButton(
                    selected = operator == candidate,
                    onClick = { onOperatorChanged(candidate) },
                    shape = SegmentedButtonDefaults.itemShape(index, FilterGroupOperator.entries.size)
                ) {
                    Text(groupOperatorLabel(candidate))
                }
            }
        }

        IconButton(onClick = onRemove) {
            Icon(
                Icons.Filled.Close,
                contentDescription = groupRemoveContentDescription(isRoot)
            )
        }
    }

    Text(title, style = MaterialTheme.typography.titleSmall)
}

/** Returns the guided label for a filter group operator. */
internal fun groupOperatorLabel(operator: FilterGroupOperator): String = when (operator) {
    FilterGroupOperator.AND -> "Match ALL (AND)"
    FilterGroupOperator.OR -> "Match ANY (OR)"
}

/** Returns the remove action label for a filter group. */
internal fun groupRemoveContentDescription(isRoot: Boolean): String =
    if (isRoot) "Clear filters" else "Remove group"

/** Returns the add-condition action label shown in a group. */
internal fun addConditionLabel(): String = "+ Add Condition"

/** Returns the add-group action label shown in a group. */
internal fun addGroupLabel(): String = "+ Add Group"
