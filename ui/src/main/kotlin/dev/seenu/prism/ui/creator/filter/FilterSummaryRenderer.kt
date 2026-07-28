package dev.seenu.prism.ui.creator.filter

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import dev.seenu.prism.core.annotations.PrismColumnType
import dev.seenu.prism.core.model.ColumnSchema
import dev.seenu.prism.core.model.TableSchema
import dev.seenu.prism.core.query.Filter
import dev.seenu.prism.core.query.FilterExpression
import dev.seenu.prism.core.query.FilterGroup
import dev.seenu.prism.core.query.FilterGroupOperator
import dev.seenu.prism.core.query.FilterOperator
import dev.seenu.prism.ui.formatting.UiDisplayValueResolver

/**
 * Renders the creator-page filter summary card and exposes deterministic summary text helpers.
 */
@Composable
internal fun FilterSummaryRenderer(
    draft: FilterExpression,
    tableName: String,
    columns: List<ColumnSchema>,
    validation: FilterTreeValidationState,
    onEditFilters: () -> Unit,
    modifier: Modifier = Modifier
) {
    Card(modifier = modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = renderFilterSummary(draft, tableName, columns),
                style = MaterialTheme.typography.bodyMedium
            )

            firstFilterValidationWarning(validation)?.let { warning ->
                Text(
                    text = warning,
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodySmall
                )
            }

            OutlinedButton(
                onClick = onEditFilters,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Edit filters")
            }
        }
    }
}

internal fun renderFilterSummary(
    draft: FilterExpression,
    tableName: String,
    columns: List<ColumnSchema>
): String {
    val columnsByName = columns.associateBy { it.columnName }
    return renderFilterSummaryNode(draft, tableName, columnsByName, isRoot = true)
}

internal fun firstFilterValidationWarning(validation: FilterTreeValidationState): String? {
    return (validation as? FilterTreeValidationState.Invalid)
        ?.errors
        ?.firstOrNull()
        ?.let(::errorMessageFor)
}

private fun renderFilterSummaryNode(
    node: FilterExpression,
    tableName: String,
    columnsByName: Map<String, ColumnSchema>,
    isRoot: Boolean
): String = when (node) {
    is Filter -> renderFilterRule(node, tableName, columnsByName)
    is FilterGroup -> renderFilterGroup(node, tableName, columnsByName, isRoot)
}

private fun renderFilterGroup(
    group: FilterGroup,
    tableName: String,
    columnsByName: Map<String, ColumnSchema>,
    isRoot: Boolean
): String {
    val children = group.children.map { child ->
        renderFilterSummaryNode(child, tableName, columnsByName, isRoot = false)
    }

    if (children.isEmpty()) {
        return "Empty group"
    }

    if (isRoot && group.operator == FilterGroupOperator.AND && children.size == 1) {
        return children.single()
    }

    val joinedChildren = children.joinToString(" ${groupJoiner(group.operator)} ")
    return if (isRoot) joinedChildren else "($joinedChildren)"
}

private fun renderFilterRule(
    rule: Filter,
    tableName: String,
    columnsByName: Map<String, ColumnSchema>
): String {
    if (rule.column.isBlank()) {
        return "[Choose column]"
    }

    val columnSchema = columnsByName[rule.column] ?: return "Column no longer exists"
    val column = columnSchema.displayName.takeIf { it.isNotBlank() } ?: rule.column

    val operatorLabel = filterOperatorLabel(rule.operator)
    if (rule.operator == FilterOperator.IS_NULL || rule.operator == FilterOperator.IS_NOT_NULL) {
        return "$column $operatorLabel"
    }

    val canonicalValue = canonicalRuleValueOrNull(columnSchema.type, rule.value)
        ?: return "$column $operatorLabel [Enter value]"

    val displayValue = when (columnSchema.type) {
        PrismColumnType.DATE -> {
            val schema = TableSchema(
                tableName = tableName,
                displayName = tableName,
                columns = columnsByName.values.toList()
            )
            UiDisplayValueResolver.resolveDisplayValue(
                schemas = listOf(schema),
                tableName = tableName,
                columnName = rule.column,
                rawValue = canonicalValue
            ) ?: canonicalValue
        }
        else -> canonicalValue
    }

    return "$column $operatorLabel $displayValue"
}

private fun filterOperatorLabel(operator: FilterOperator): String = when (operator) {
    FilterOperator.EQUALS -> "="
    FilterOperator.NOT_EQUALS -> "!="
    FilterOperator.GREATER_THAN -> ">"
    FilterOperator.GREATER_THAN_OR_EQUAL -> ">="
    FilterOperator.LESS_THAN -> "<"
    FilterOperator.LESS_THAN_OR_EQUAL -> "<="
    FilterOperator.CONTAINS -> "contains"
    FilterOperator.NOT_CONTAINS -> "does not contain"
    FilterOperator.IS_NULL -> "is empty"
    FilterOperator.IS_NOT_NULL -> "is not empty"
}

private fun groupJoiner(operator: FilterGroupOperator): String = when (operator) {
    FilterGroupOperator.AND -> "AND"
    FilterGroupOperator.OR -> "OR"
}
