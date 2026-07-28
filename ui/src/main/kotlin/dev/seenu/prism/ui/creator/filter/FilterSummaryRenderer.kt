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
import dev.seenu.prism.core.model.ColumnSchema
import dev.seenu.prism.core.query.Filter
import dev.seenu.prism.core.query.FilterExpression
import dev.seenu.prism.core.query.FilterGroup
import dev.seenu.prism.core.query.FilterGroupOperator
import dev.seenu.prism.core.query.FilterOperator

/**
 * Renders the creator-page filter summary card and exposes deterministic summary text helpers.
 *
 * The summary text is intentionally compact and canonical: it uses resolved column display
 * names when available, canonicalized values from the draft model, and a stable fallback
 * string for stale or incomplete rules.
 */
@Composable
internal fun FilterSummaryRenderer(
    draft: FilterExpression,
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
                text = renderFilterSummary(draft, columns),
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
    columns: List<ColumnSchema>
): String {
    val columnsByName = columns.associateBy { it.columnName }
    return renderFilterSummaryNode(draft, columnsByName, isRoot = true)
}

internal fun firstFilterValidationWarning(validation: FilterTreeValidationState): String? {
    return (validation as? FilterTreeValidationState.Invalid)
        ?.errors
        ?.firstOrNull()
        ?.let(::errorMessageFor)
}

private fun renderFilterSummaryNode(
    node: FilterExpression,
    columnsByName: Map<String, ColumnSchema>,
    isRoot: Boolean
): String = when (node) {
    is Filter -> renderFilterRule(node, columnsByName)
    is FilterGroup -> renderFilterGroup(node, columnsByName, isRoot)
}

private fun renderFilterGroup(
    group: FilterGroup,
    columnsByName: Map<String, ColumnSchema>,
    isRoot: Boolean
): String {
    val children = group.children.map { child ->
        renderFilterSummaryNode(child, columnsByName, isRoot = false)
    }

    if (children.isEmpty()) {
        return "${groupOperatorLabel(group.operator)}(<empty group>)"
    }

    if (isRoot && group.operator == FilterGroupOperator.AND && children.size == 1) {
        return children.single()
    }

    return "${groupOperatorLabel(group.operator)}(${children.joinToString(", ")})"
}

private fun renderFilterRule(
    rule: Filter,
    columnsByName: Map<String, ColumnSchema>
): String {
    val column = columnsByName[rule.column]?.displayName?.takeIf { it.isNotBlank() }
        ?: return "Column no longer exists"

    val operatorLabel = filterOperatorLabel(rule.operator)
    if (rule.operator == FilterOperator.IS_NULL || rule.operator == FilterOperator.IS_NOT_NULL) {
        return "$column $operatorLabel"
    }

    val canonicalValue = canonicalRuleValueOrNull(columnsByName.getValue(rule.column).type, rule.value)
        ?: "<missing value>"
    return "$column $operatorLabel $canonicalValue"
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
    FilterOperator.IS_NULL -> "is null"
    FilterOperator.IS_NOT_NULL -> "is not null"
}
