package dev.seenu.prism.ui.creator

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import dev.seenu.prism.core.model.ChartConfig
import dev.seenu.prism.core.model.ChartType
import dev.seenu.prism.core.query.Aggregation
import dev.seenu.prism.ui.charts.bar.PrismBarChart
import dev.seenu.prism.ui.charts.line.PrismLineChart
import dev.seenu.prism.ui.charts.pie.PrismPieChart
import dev.seenu.prism.ui.theme.LocalPrismChartTheme

/**
 * Chart creator screen composable for building new chart configurations.
 *
 * Guides the user through selecting a table, mapping columns, choosing a
 * chart type and aggregation, previewing the result, and saving.
 *
 * @param modifier [Modifier] for layout customization.
 * @param onSave Callback when the chart is saved, receiving the [ChartConfig].
 * @param onCancel Callback when the user cancels chart creation.
 * @param viewModel The [ChartCreatorViewModel] instance.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PrismChartCreatorScreen(
    modifier: Modifier = Modifier,
    onSave: (ChartConfig) -> Unit = {},
    onCancel: () -> Unit = {},
    viewModel: ChartCreatorViewModel = viewModel()
) {
    val uiState by viewModel.uiState.collectAsState()
    val chartTheme = LocalPrismChartTheme.current

    Scaffold(
        modifier = modifier,
        topBar = {
            TopAppBar(title = { Text("Create Chart") })
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(16.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Title
            OutlinedTextField(
                value = uiState.title,
                onValueChange = { viewModel.setTitle(it) },
                label = { Text("Chart Title") },
                modifier = Modifier.fillMaxWidth()
            )

            // Table selection
            Text("Select Table", style = MaterialTheme.typography.titleSmall)
            uiState.availableTables.forEach { table ->
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { viewModel.selectTable(table) }
                ) {
                    Text(
                        text = table.displayName,
                        modifier = Modifier.padding(16.dp),
                        style = if (uiState.selectedTable == table) {
                            MaterialTheme.typography.bodyLarge
                        } else {
                            MaterialTheme.typography.bodyMedium
                        }
                    )
                }
            }

            // Column selection (shown when table is selected)
            uiState.selectedTable?.let { table ->
                Text("X-Axis Column", style = MaterialTheme.typography.titleSmall)
                table.columns.forEach { column ->
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { viewModel.selectXColumn(column) }
                    ) {
                        Text(
                            text = column.displayName,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                }

                Text("Y-Axis Column", style = MaterialTheme.typography.titleSmall)
                table.columns.forEach { column ->
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { viewModel.selectYColumn(column) }
                    ) {
                        Text(
                            text = column.displayName,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                }
            }

            // Chart type selection
            Text("Chart Type", style = MaterialTheme.typography.titleSmall)
            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                ChartType.entries.forEachIndexed { index, type ->
                    SegmentedButton(
                        selected = uiState.chartType == type,
                        onClick = { viewModel.setChartType(type) },
                        shape = SegmentedButtonDefaults.itemShape(index, ChartType.entries.size)
                    ) {
                        Text(type.name)
                    }
                }
            }

            // Aggregation selection
            Text("Aggregation", style = MaterialTheme.typography.titleSmall)
            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                val aggregations = listOf(Aggregation.COUNT, Aggregation.SUM, Aggregation.AVG)
                aggregations.forEachIndexed { index, agg ->
                    SegmentedButton(
                        selected = uiState.aggregation == agg,
                        onClick = { viewModel.setAggregation(agg) },
                        shape = SegmentedButtonDefaults.itemShape(index, aggregations.size)
                    ) {
                        Text(agg.name)
                    }
                }
            }

            // Preview and Save buttons
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(onClick = { viewModel.preview() }, modifier = Modifier.weight(1f)) {
                    Text("Preview")
                }
                Button(onClick = { viewModel.save(onSave) }, modifier = Modifier.weight(1f)) {
                    Text("Save")
                }
            }

            // Preview chart
            uiState.previewData?.let { data ->
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(16f / 9f)
                ) {
                    Box(modifier = Modifier.padding(8.dp)) {
                        when (uiState.chartType) {
                            ChartType.LINE -> PrismLineChart(data = data, theme = chartTheme)
                            ChartType.BAR -> PrismBarChart(data = data, theme = chartTheme)
                            ChartType.PIE -> PrismPieChart(data = data, theme = chartTheme)
                        }
                    }
                }
            }

            // Cancel button
            OutlinedButton(onClick = onCancel, modifier = Modifier.fillMaxWidth()) {
                Text("Cancel")
            }

            Spacer(modifier = Modifier.height(32.dp))
        }
    }
}
