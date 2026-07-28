package dev.seenu.prism.ui.creator

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import dev.seenu.prism.core.model.ColumnSchema
import dev.seenu.prism.ui.common.SelectableCardSurface

/**
 * Reusable Compose section for selecting x/y axis columns with label mapping support.
 *
 * Renders labeled column pickers for selecting chart axes, with optional display label mapping.
 * Display labels are resolved via [columnLabel], while raw column names are preserved for callbacks.
 *
 * @param tableName The table name for context (used for stable test tags).
 * @param columns Available columns to choose from.
 * @param selectedXColumn Currently selected x-axis column (or null).
 * @param selectedYColumn Currently selected y-axis column (or null).
 * @param onXColumnSelected Callback when x-axis column is selected (receives raw column).
 * @param onYColumnSelected Callback when y-axis column is selected (receives raw column).
 * @param columnLabel Function to map raw column names to display labels (defaults to identity function).
 */
@Composable
internal fun CreatorColumnPickerSection(
    tableName: String,
    columns: List<ColumnSchema>,
    selectedXColumn: ColumnSchema?,
    selectedYColumn: ColumnSchema?,
    onXColumnSelected: (ColumnSchema) -> Unit,
    onYColumnSelected: (ColumnSchema) -> Unit,
    columnLabel: (String) -> String = { it }
) {
    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("X-Axis Column", style = MaterialTheme.typography.titleSmall)
            CreatorSelectionSummary(
                label = "Selected X-axis",
                value = selectedXColumn?.let { columnLabel(it.columnName) }
            )
            columns.forEach { column ->
                val selected = selectedXColumn == column
                SelectableCardSurface(
                    selected = selected,
                    onClick = { onXColumnSelected(column) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("creator-x-axis-${tableName}-${column.columnName}")
                ) {
                    Column(modifier = Modifier.padding(vertical = 2.dp)) {
                        Text(
                            text = columnLabel(column.columnName),
                            style = if (selected) {
                                MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.SemiBold)
                            } else {
                                MaterialTheme.typography.bodyMedium
                            }
                        )
                        Text(
                            text = column.columnName,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("Y-Axis Column", style = MaterialTheme.typography.titleSmall)
            CreatorSelectionSummary(
                label = "Selected Y-axis",
                value = selectedYColumn?.let { columnLabel(it.columnName) }
            )
            columns.forEach { column ->
                val selected = selectedYColumn == column
                SelectableCardSurface(
                    selected = selected,
                    onClick = { onYColumnSelected(column) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("creator-y-axis-${tableName}-${column.columnName}")
                ) {
                    Column(modifier = Modifier.padding(vertical = 2.dp)) {
                        Text(
                            text = columnLabel(column.columnName),
                            style = if (selected) {
                                MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.SemiBold)
                            } else {
                                MaterialTheme.typography.bodyMedium
                            }
                        )
                        Text(
                            text = column.columnName,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}
