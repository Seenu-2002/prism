package dev.seenu.prism.ui.charts.table

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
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
 * Rows are rendered with [LazyColumn] to support large datasets efficiently.
 * Header and row cells share one horizontal scroll state to keep them aligned.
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
            BasicText(text = "No columns available", style = theme.labelStyle)
        }
        return
    }

    val horizontalScrollState = rememberScrollState()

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
                horizontalScrollState = horizontalScrollState,
                isHeader = true,
                scrollTag = TABLE_HEADER_SCROLL_TAG
            )

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(1.dp)
                    .background(theme.gridColor)
            )
        }

        if (page.rows.isEmpty()) {
            item(key = "empty") {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp)
                ) {
                    BasicText(
                        text = "No records found",
                        style = theme.labelStyle,
                        modifier = Modifier.testTag(TABLE_EMPTY_MESSAGE_TAG)
                    )
                }
            }
        }

        itemsIndexed(
            items = page.rows,
            key = { index, _ -> "row-${page.offset + index}" }
        ) { index, row ->
            val values = page.columns.map { column -> row[column] ?: "—" }
            TableRow(
                values = values,
                minCellWidth = minCellWidth,
                theme = theme,
                horizontalScrollState = horizontalScrollState,
                isHeader = false,
                scrollTag = "$TABLE_ROW_SCROLL_TAG_PREFIX$index"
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
    horizontalScrollState: androidx.compose.foundation.ScrollState,
    isHeader: Boolean,
    scrollTag: String?
) {
    var rowModifier = Modifier
        .fillMaxWidth()
        .horizontalScroll(horizontalScrollState)
        .background(theme.backgroundColor)
        .padding(horizontal = 8.dp, vertical = if (isHeader) 10.dp else 8.dp)

    if (scrollTag != null) {
        rowModifier = rowModifier.testTag(scrollTag)
    }

    Row(modifier = rowModifier) {
        values.forEach { value ->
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
internal const val TABLE_HEADER_SCROLL_TAG = "prism_table_header_scroll"
internal const val TABLE_ROW_SCROLL_TAG_PREFIX = "prism_table_row_scroll_"
internal const val TABLE_EMPTY_MESSAGE_TAG = "prism_table_empty_message"
