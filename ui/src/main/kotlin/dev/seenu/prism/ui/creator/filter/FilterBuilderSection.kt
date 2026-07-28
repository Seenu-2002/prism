package dev.seenu.prism.ui.creator.filter

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Card
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import dev.seenu.prism.core.model.ColumnSchema
import dev.seenu.prism.core.query.Filter
import dev.seenu.prism.core.query.FilterExpression
import dev.seenu.prism.core.query.FilterGroup
import dev.seenu.prism.core.query.FilterGroupOperator
import dev.seenu.prism.core.query.FilterOperator

/**
 * Stateless nested AND/OR filter builder for the chart creator.
 *
 * Renders [draft] (or an empty "add filter" state when it is `null`) and reports every
 * user interaction through [onAction] as a single [FilterDraftAction]; it never mutates
 * the tree itself — [dev.seenu.prism.ui.creator.ChartCreatorViewModel] owns the draft and
 * applies actions via [addRule]/[addGroup]/[updateRule]/[updateGroupOperator]/[removeNode].
 * Inline error text from [validation] is shown next to the group or rule it targets.
 *
 * @param draft The current draft [FilterExpression] tree, or `null` for no filtering.
 * @param columns The columns of the currently selected table, used to populate column
 *   pickers and resolve allowed operators.
 * @param validation The current [FilterTreeValidationState] for [draft].
 * @param onAction Callback invoked with every [FilterDraftAction] the user triggers.
 * @param modifier [Modifier] for layout customization.
 */
@Composable
fun FilterBuilderSection(
    draft: FilterExpression?,
    columns: List<ColumnSchema>,
    validation: FilterTreeValidationState,
    onAction: (FilterDraftAction) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("Filters", style = MaterialTheme.typography.titleSmall)

        when (draft) {
            null -> {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = { onAction(FilterDraftAction.AddRule(FilterDraftPath.ROOT)) }) {
                        Text(addConditionLabel())
                    }
                    OutlinedButton(onClick = { onAction(FilterDraftAction.AddGroup(FilterDraftPath.ROOT)) }) {
                        Text(addGroupLabel())
                    }
                }
            }
            is FilterGroup -> {
                FilterGroupCard(
                    group = draft,
                    path = FilterDraftPath.ROOT,
                    isRoot = true,
                    columns = columns,
                    validation = validation,
                    onAction = onAction
                )
            }
            // Canonical draft roots are always null or FilterGroup; see FilterDraftPath.addChild.
            is Filter -> Unit
        }
    }
}

@Composable
private fun FilterGroupCard(
    group: FilterGroup,
    path: String,
    isRoot: Boolean,
    columns: List<ColumnSchema>,
    validation: FilterTreeValidationState,
    onAction: (FilterDraftAction) -> Unit
) {
    val depth = FilterDraftPath.parse(path).size
    val indent = (depth.coerceAtMost(3) * 12).dp
    Card(modifier = Modifier.fillMaxWidth().padding(start = indent)) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            FilterGroupHeaderRow(
                title = if (isRoot) "Root group" else "Nested group",
                operator = group.operator,
                isRoot = isRoot,
                onOperatorChanged = { operator ->
                    onAction(FilterDraftAction.UpdateGroupOperator(path, operator))
                },
                onRemove = { onAction(FilterDraftAction.RemoveNode(path)) }
            )

            errorMessageAt(path, validation)?.let { message ->
                Text(message, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
            }

            group.children.forEachIndexed { index, child ->
                val childPath = FilterDraftPath.child(path, index)
                when (child) {
                    is Filter -> FilterRuleRow(
                        rule = child,
                        path = childPath,
                        columns = columns,
                        validation = validation,
                        onAction = onAction
                    )
                    is FilterGroup -> FilterGroupCard(
                        group = child,
                        path = childPath,
                        isRoot = false,
                        columns = columns,
                        validation = validation,
                        onAction = onAction
                    )
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = { onAction(FilterDraftAction.AddRule(path)) }) {
                    Text(addConditionLabel())
                }
                OutlinedButton(onClick = { onAction(FilterDraftAction.AddGroup(path)) }) {
                    Text(addGroupLabel())
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun FilterRuleRow(
    rule: Filter,
    path: String,
    columns: List<ColumnSchema>,
    validation: FilterTreeValidationState,
    onAction: (FilterDraftAction) -> Unit
) {
    val selectedColumn = columns.find { it.columnName == rule.column }
    val allowedOperators = allowedOperatorsFor(selectedColumn?.type).toList()

    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            var columnMenuExpanded by remember { mutableStateOf(false) }
            ExposedDropdownMenuBox(
                expanded = columnMenuExpanded,
                onExpandedChange = { columnMenuExpanded = it },
                modifier = Modifier.weight(1f)
            ) {
                OutlinedTextField(
                    value = selectedColumn?.displayName ?: rule.column,
                    onValueChange = {},
                    readOnly = true,
                    label = { Text("Column") },
                    trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = columnMenuExpanded) },
                    modifier = Modifier.menuAnchor(MenuAnchorType.PrimaryNotEditable)
                )
                ExposedDropdownMenu(
                    expanded = columnMenuExpanded,
                    onDismissRequest = { columnMenuExpanded = false }
                ) {
                    columns.forEach { column ->
                        DropdownMenuItem(
                            text = { Text(column.displayName) },
                            onClick = {
                                columnMenuExpanded = false
                                val newOperators = allowedOperatorsFor(column.type)
                                val newOperator = if (rule.operator in newOperators) {
                                    rule.operator
                                } else {
                                    newOperators.first()
                                }
                                onAction(
                                    FilterDraftAction.UpdateRule(
                                        path,
                                        rule.copy(column = column.columnName, operator = newOperator)
                                    )
                                )
                            }
                        )
                    }
                }
            }

            var operatorMenuExpanded by remember { mutableStateOf(false) }
            ExposedDropdownMenuBox(
                expanded = operatorMenuExpanded,
                onExpandedChange = { operatorMenuExpanded = it },
                modifier = Modifier.weight(1f)
            ) {
                OutlinedTextField(
                    value = rule.operator.name,
                    onValueChange = {},
                    readOnly = true,
                    label = { Text("Operator") },
                    trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = operatorMenuExpanded) },
                    modifier = Modifier.menuAnchor(MenuAnchorType.PrimaryNotEditable)
                )
                ExposedDropdownMenu(
                    expanded = operatorMenuExpanded,
                    onDismissRequest = { operatorMenuExpanded = false }
                ) {
                    allowedOperators.forEach { operator ->
                        DropdownMenuItem(
                            text = { Text(operator.name) },
                            onClick = {
                                operatorMenuExpanded = false
                                onAction(FilterDraftAction.UpdateRule(path, rule.copy(operator = operator)))
                            }
                        )
                    }
                }
            }

            IconButton(onClick = { onAction(FilterDraftAction.RemoveNode(path)) }) {
                Icon(Icons.Filled.Close, contentDescription = "Remove rule")
            }
        }

        if (rule.operator != FilterOperator.IS_NULL && rule.operator != FilterOperator.IS_NOT_NULL) {
            OutlinedTextField(
                value = rule.value,
                onValueChange = { onAction(FilterDraftAction.UpdateRule(path, rule.copy(value = it))) },
                label = { Text("Value") },
                modifier = Modifier.fillMaxWidth()
            )
        }

        errorMessageAt(path, validation)?.let { message ->
            Text(message, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
        }
    }
}

/**
 * Resolves the human-readable error message for the node at [path] in [validation], or
 * `null` if that node currently has no validation error.
 */
internal fun errorMessageAt(path: String, validation: FilterTreeValidationState): String? {
    val error = (validation as? FilterTreeValidationState.Invalid)
        ?.errors
        ?.firstOrNull { it.path == path }
        ?: return null
    return errorMessageFor(error)
}

/** Renders a human-readable message for a single [FilterTreeValidationError]. */
internal fun errorMessageFor(error: FilterTreeValidationError): String = when (error) {
    is FilterTreeValidationError.EmptyGroup -> "Add at least one rule or group"
    is FilterTreeValidationError.MissingColumn -> "Choose a column"
    is FilterTreeValidationError.MissingValue -> "Enter a value"
    is FilterTreeValidationError.UnsupportedOperator ->
        "${error.operator.name} is not supported for this column"
    is FilterTreeValidationError.StaleColumn -> "Column '${error.column}' no longer exists"
    is FilterTreeValidationError.InvalidValue -> error.reason
}
