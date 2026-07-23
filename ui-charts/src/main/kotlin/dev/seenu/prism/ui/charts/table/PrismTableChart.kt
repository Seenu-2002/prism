package dev.seenu.prism.ui.charts.table

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import dev.seenu.prism.core.model.RecordTablePage
import dev.seenu.prism.ui.charts.contract.ChartTheme
import dev.seenu.prism.ui.charts.theme.DefaultPrismChartTheme

/**
 * Renders a stateless, scrollable table chart from a [RecordTablePage].
 *
 * Rows are rendered with [LazyColumn] to support large datasets efficiently,
 * while each row uses [LazyRow] so wide tables can scroll horizontally.
 *
 * @param page Paged record result to render.
 * @param modifier Optional modifier for sizing and positioning.
 * @param theme Visual theme used for text and colors.
 * @param minCellWidth Minimum width of each table cell.
 */
@Composable
fun PrismTableChart(
    page: RecordTablePage,
    modifier: Modifier = Modifier,
    theme: ChartTheme = DefaultPrismChartTheme(),
    minCellWidth: Dp = 120.dp
) {
    if (page.columns.isEmpty()) {
        Box(
            modifier = modifier
                .fillMaxSize()
                .background(theme.backgroundColor)
                .padding(16.dp)
        ) {
            BasicText(text = "No columns", style = theme.labelStyle)
        }
        return
    }

    LazyColumn(
        modifier = modifier
            .background(theme.backgroundColor)
            .testTag(TABLE_ROWS_TAG)
    ) {
        item(key = "header") {
            TableRow(
                values = page.columns,
                minCellWidth = minCellWidth,
                theme = theme,
                isHeader = true
            )

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(1.dp)
                    .background(theme.gridColor)
            )
        }

        itemsIndexed(
            items = page.rows,
            key = { index, _ -> "row-${page.offset + index}" }
        ) { _, row ->
            val values = page.columns.map { column -> row[column] ?: "—" }
            TableRow(
                values = values,
                minCellWidth = minCellWidth,
                theme = theme,
                isHeader = false
            )

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(1.dp)
                    .background(theme.gridColor.copy(alpha = 0.5f))
            )
        }
    }
}

@Composable
private fun TableRow(
    values: List<String>,
    minCellWidth: Dp,
    theme: ChartTheme,
    isHeader: Boolean
) {
    LazyRow(
        modifier = Modifier
            .fillMaxWidth()
            .background(theme.backgroundColor)
            .padding(horizontal = 8.dp, vertical = if (isHeader) 10.dp else 8.dp)
    ) {
        items(values) { value ->
            BasicText(
                text = value,
                style = if (isHeader) theme.titleStyle else theme.labelStyle,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .widthIn(min = minCellWidth)
                    .padding(horizontal = 8.dp)
            )
        }
    }
}

internal const val TABLE_ROWS_TAG = "prism_table_rows"
