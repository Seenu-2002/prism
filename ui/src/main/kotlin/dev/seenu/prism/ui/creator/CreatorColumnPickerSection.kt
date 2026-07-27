package dev.seenu.prism.ui.creator

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import dev.seenu.prism.core.model.ColumnSchema

/**
 * Reusable Compose section for selecting x/y axis columns with label mapping support.
 *
 * Renders labeled column pickers for selecting chart axes, with optional display label mapping.
 * Display labels are resolved via [columnLabel], while raw column names are preserved for callbacks.
 *
 * @param tableName The table name for context (informational, not currently used for resolution).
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
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("X-Axis Column", style = MaterialTheme.typography.titleSmall)
        columns.forEach { column ->
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onXColumnSelected(column) }
            ) {
                Text(
                    text = columnLabel(column.columnName),
                    modifier = Modifier.padding(12.dp)
                )
            }
        }

        Text("Y-Axis Column", style = MaterialTheme.typography.titleSmall)
        columns.forEach { column ->
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onYColumnSelected(column) }
            ) {
                Text(
                    text = columnLabel(column.columnName),
                    modifier = Modifier.padding(12.dp)
                )
            }
        }
    }
}
