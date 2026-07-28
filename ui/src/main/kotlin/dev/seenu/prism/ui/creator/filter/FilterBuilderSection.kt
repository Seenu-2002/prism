package dev.seenu.prism.ui.creator.filter

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.ArrowDropUp
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import dev.seenu.prism.core.model.ColumnSchema
import dev.seenu.prism.core.query.Filter
import dev.seenu.prism.core.query.FilterExpression
import dev.seenu.prism.core.query.FilterGroup
import dev.seenu.prism.core.query.FilterGroupOperator
import dev.seenu.prism.core.query.FilterOperator
import dev.seenu.prism.core.annotations.PrismColumnType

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
        when (draft) {
            null -> {
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    TextButton(onClick = { onAction(FilterDraftAction.AddRule(FilterDraftPath.ROOT)) }) {
                        Text(addConditionLabel())
                    }
                    TextButton(onClick = { onAction(FilterDraftAction.AddGroup(FilterDraftPath.ROOT)) }) {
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
    Card(
        modifier = Modifier.fillMaxWidth().padding(start = indent),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow
        ),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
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

            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                TextButton(onClick = { onAction(FilterDraftAction.AddRule(path)) }) {
                    Text(addConditionLabel())
                }
                TextButton(onClick = { onAction(FilterDraftAction.AddGroup(path)) }) {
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
    val needsValue = rule.operator != FilterOperator.IS_NULL && rule.operator != FilterOperator.IS_NOT_NULL

    Surface(
        shape = MaterialTheme.shapes.small,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                var columnMenuExpanded by remember { mutableStateOf(false) }
                ExposedDropdownMenuBox(
                    expanded = columnMenuExpanded,
                    onExpandedChange = { columnMenuExpanded = it },
                    modifier = Modifier.weight(1f)
                ) {
                    CompactDropdownAnchor(
                        label = selectedColumn?.displayName ?: if (rule.column.isBlank()) "Column" else rule.column,
                        hint = "Column",
                        expanded = columnMenuExpanded,
                        modifier = Modifier
                            .fillMaxWidth()
                            .menuAnchor(MenuAnchorType.PrimaryNotEditable)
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
                                    val newOperator = if (rule.operator in newOperators) rule.operator
                                    else newOperators.first()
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
                    CompactDropdownAnchor(
                        label = operatorDisplayLabel(rule.operator),
                        hint = "Operator",
                        expanded = operatorMenuExpanded,
                        modifier = Modifier
                            .fillMaxWidth()
                            .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                    )
                    ExposedDropdownMenu(
                        expanded = operatorMenuExpanded,
                        onDismissRequest = { operatorMenuExpanded = false }
                    ) {
                        allowedOperators.forEach { operator ->
                            DropdownMenuItem(
                                text = { Text(operatorDisplayLabel(operator)) },
                                onClick = {
                                    operatorMenuExpanded = false
                                    onAction(FilterDraftAction.UpdateRule(path, rule.copy(operator = operator)))
                                }
                            )
                        }
                    }
                }

                IconButton(
                    onClick = { onAction(FilterDraftAction.RemoveNode(path)) },
                    modifier = Modifier.size(32.dp)
                ) {
                    Icon(
                        Icons.Filled.Close,
                        contentDescription = "Remove condition",
                        modifier = Modifier.size(18.dp),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            if (needsValue) {
                when (selectedColumn?.type) {
                    PrismColumnType.NUMBER -> {
                        OutlinedTextField(
                            value = rule.value,
                            onValueChange = { onAction(FilterDraftAction.UpdateRule(path, rule.copy(value = it))) },
                            placeholder = { Text("Value") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            textStyle = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    PrismColumnType.DATE -> {
                        DateValueInput(
                            value = rule.value,
                            onValueSelected = { selected ->
                                onAction(FilterDraftAction.UpdateRule(path, rule.copy(value = selected)))
                            },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    PrismColumnType.BOOLEAN -> {
                        BooleanValueInput(
                            value = rule.value,
                            onValueSelected = { selected ->
                                onAction(FilterDraftAction.UpdateRule(path, rule.copy(value = selected)))
                            },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    PrismColumnType.TEXT, PrismColumnType.AUTO, null -> {
                        OutlinedTextField(
                            value = rule.value,
                            onValueChange = { onAction(FilterDraftAction.UpdateRule(path, rule.copy(value = it))) },
                            placeholder = { Text("Value") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Text),
                            textStyle = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }

            errorMessageAt(path, validation)?.let { message ->
                Text(message, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun BooleanValueInput(
    value: String,
    onValueSelected: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    var expanded by remember { mutableStateOf(false) }
    ExposedDropdownMenuBox(
        expanded = expanded,
        onExpandedChange = { expanded = it },
        modifier = modifier
    ) {
        CompactDropdownAnchor(
            label = booleanDisplayLabel(value),
            hint = "Select value",
            expanded = expanded,
            modifier = Modifier
                .fillMaxWidth()
                .menuAnchor(MenuAnchorType.PrimaryNotEditable)
        )
        ExposedDropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false }
        ) {
            DropdownMenuItem(
                text = { Text("True") },
                onClick = {
                    expanded = false
                    onValueSelected("true")
                }
            )
            DropdownMenuItem(
                text = { Text("False") },
                onClick = {
                    expanded = false
                    onValueSelected("false")
                }
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DateValueInput(
    value: String,
    onValueSelected: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    var openDialog by remember { mutableStateOf(false) }
    val selectedDate = value.toDisplayDateOrNull()
    val selectedDateMillis = selectedDate
        ?.atStartOfDay(ZoneId.systemDefault())
        ?.toInstant()
        ?.toEpochMilli()
    val datePickerState = rememberDatePickerState(initialSelectedDateMillis = selectedDateMillis)

    CompactDropdownAnchor(
        label = selectedDate?.format(DateTimeFormatter.ISO_LOCAL_DATE) ?: "Pick date",
        hint = "Pick date",
        expanded = openDialog,
        onClick = { openDialog = true },
        modifier = modifier
    )

    if (openDialog) {
        DatePickerDialog(
            onDismissRequest = { openDialog = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        val millis = datePickerState.selectedDateMillis
                        if (millis != null) {
                            val selected = Instant.ofEpochMilli(millis)
                                .atZone(ZoneId.systemDefault())
                                .toLocalDate()
                                .format(DateTimeFormatter.ISO_LOCAL_DATE)
                            onValueSelected(selected)
                        }
                        openDialog = false
                    }
                ) {
                    Text("OK")
                }
            },
            dismissButton = {
                TextButton(onClick = { openDialog = false }) {
                    Text("Cancel")
                }
            }
        ) {
            DatePicker(state = datePickerState)
        }
    }
}

/**
 * A compact, chip-like dropdown anchor surface that replaces the full [OutlinedTextField]
 * used in [ExposedDropdownMenuBox]. Shows [hint] as muted label when [label] equals the hint,
 * and a down/up arrow that reacts to [expanded].
 */
@Composable
private fun CompactDropdownAnchor(
    label: String,
    hint: String,
    expanded: Boolean,
    onClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val isPlaceholder = label == hint
    Surface(
        shape = MaterialTheme.shapes.small,
        border = BorderStroke(
            1.dp,
            if (expanded) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline
        ),
        color = if (expanded) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.15f)
                else MaterialTheme.colorScheme.surface,
        modifier = if (onClick == null) {
            modifier
        } else {
            modifier.clickable(onClick = onClick)
        }
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.bodyMedium,
                color = if (isPlaceholder) MaterialTheme.colorScheme.onSurfaceVariant
                        else MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            Icon(
                imageVector = if (expanded) Icons.Filled.ArrowDropUp else Icons.Filled.ArrowDropDown,
                contentDescription = null,
                modifier = Modifier.size(18.dp),
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

/** Returns a concise, human-readable label for a [FilterOperator]. */
internal fun operatorDisplayLabel(operator: FilterOperator): String = when (operator) {
    FilterOperator.EQUALS -> "equals"
    FilterOperator.NOT_EQUALS -> "≠ not equal"
    FilterOperator.GREATER_THAN -> "> greater than"
    FilterOperator.GREATER_THAN_OR_EQUAL -> "≥ at least"
    FilterOperator.LESS_THAN -> "< less than"
    FilterOperator.LESS_THAN_OR_EQUAL -> "≤ at most"
    FilterOperator.CONTAINS -> "contains"
    FilterOperator.NOT_CONTAINS -> "doesn't contain"
    FilterOperator.IS_NULL -> "is empty"
    FilterOperator.IS_NOT_NULL -> "is not empty"
}

private fun booleanDisplayLabel(value: String): String = when (value.trim().lowercase()) {
    "true", "1" -> "True"
    "false", "0" -> "False"
    else -> "Select value"
}

private fun String.toDisplayDateOrNull(): LocalDate? {
    val trimmed = trim()
    if (trimmed.isBlank()) return null
    trimmed.toLongOrNull()?.let { millis ->
        return Instant.ofEpochMilli(millis).atZone(ZoneId.systemDefault()).toLocalDate()
    }
    return runCatching { LocalDate.parse(trimmed) }.getOrNull()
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
