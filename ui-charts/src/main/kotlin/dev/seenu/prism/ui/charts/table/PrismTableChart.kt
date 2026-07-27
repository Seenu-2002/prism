package dev.seenu.prism.ui.charts.table

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
// widthIn removed — fixed-width cells via width() prevent header/cell drift on scroll
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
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
 * When [onRowClick] is provided each data row becomes tappable; the clicked row
 * is highlighted with [ChartTheme.tableSelectedRowBackgroundColor].
 *
 * @param page          Paged record result to render.
 * @param modifier      Optional modifier for sizing and positioning.
 * @param theme         Visual theme used for text and colors.
 * @param minCellWidth  Minimum width of each table cell.
 * @param columnLabel   Optional function to map column names for display in headers.
 *                      Defaults to identity (no transformation). The mapping only
 *                      affects header display; data rows always show raw column values.
 * @param cellValue     Optional function to transform raw cell values for display.
 *                      Receives (columnName, rawValue) and returns display text.
 *                      Defaults to identity (no transformation). Null raw values bypass
 *                      this function; the placeholder "—" is applied by the table UI.
 * @param selectedRow   The currently-selected row (must be referentially equal to the
 *                      map object returned via [onRowClick] to receive the highlight).
 * @param onRowClick    Optional callback invoked when the user taps a data row.
 *                      Receives the raw row map (column → value). When `null` rows
 *                      are not interactive.
 */
@Composable
fun PrismTableChart(
    page: RecordTablePage,
    modifier: Modifier = Modifier,
    theme: ChartTheme = DefaultPrismChartTheme(),
    minCellWidth: Dp = 120.dp,
    columnLabel: (String) -> String = { it },
    cellValue: (columnName: String, rawValue: String?) -> String? = { _, value -> value },
    selectedRow: Map<String, String?>? = null,
    onRowClick: ((row: Map<String, String?>) -> Unit)? = null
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
            .border(1.dp, theme.tableHeaderBorderColor)
            .background(theme.backgroundColor)
            .testTag(TABLE_ROWS_TAG)
    ) {
        item(key = "header") {
            TableHeaderRow(
                columns = page.columns,
                minCellWidth = minCellWidth,
                theme = theme,
                columnLabel = columnLabel,
                horizontalScrollState = horizontalScrollState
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
            val isSelected = selectedRow != null && selectedRow === row
            val isAlt = index % 2 != 0
            val rowBackground = when {
                isSelected -> theme.tableSelectedRowBackgroundColor
                isAlt -> theme.tableRowAltBackgroundColor
                else -> theme.backgroundColor
            }

            val values = page.columns.map { column -> 
                val rawValue = row[column]
                val displayValue = cellValue(column, rawValue)
                displayValue ?: "—"
            }
            var rowModifier: Modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(horizontalScrollState)
                .background(rowBackground)
                .testTag("$TABLE_ROW_SCROLL_TAG_PREFIX$index")

            if (onRowClick != null) {
                rowModifier = rowModifier.clickable { onRowClick(row) }
            }

            Row(modifier = rowModifier.height(IntrinsicSize.Min)) {
                values.forEachIndexed { cellIndex, value ->
                    if (cellIndex > 0) {
                        VerticalCellDivider(theme = theme)
                    }
                    BasicText(
                        text = value,
                        style = theme.labelStyle,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier
                            .width(minCellWidth)
                            .padding(horizontal = 12.dp, vertical = 10.dp)
                    )
                }
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(1.dp)
                    .background(theme.tableCellBorderColor)
            )
        }
    }
}

@Composable
private fun TableHeaderRow(
    columns: List<String>,
    minCellWidth: Dp,
    theme: ChartTheme,
    columnLabel: (String) -> String,
    horizontalScrollState: androidx.compose.foundation.ScrollState
) {
    val headerTextStyle = theme.titleStyle.merge(
        TextStyle(fontWeight = FontWeight.Bold)
    )

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(horizontalScrollState)
            .background(theme.tableHeaderBackgroundColor)
            .height(IntrinsicSize.Min)
            .testTag(TABLE_HEADER_SCROLL_TAG)
    ) {
        columns.forEachIndexed { index, column ->
            if (index > 0) {
                VerticalCellDivider(theme = theme)
            }
            BasicText(
                text = columnLabel(column),
                style = headerTextStyle,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .width(minCellWidth)
                    .padding(horizontal = 12.dp, vertical = 12.dp)
            )
        }
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(2.dp)
            .background(theme.tableHeaderBorderColor)
    )
}

@Composable
private fun VerticalCellDivider(theme: ChartTheme) {
    Box(
        modifier = Modifier
            .width(1.dp)
            .fillMaxHeight()
            .background(theme.tableCellBorderColor)
    )
}

internal const val TABLE_ROWS_TAG = "prism_table_rows"
internal const val TABLE_HEADER_SCROLL_TAG = "prism_table_header_scroll"
internal const val TABLE_ROW_SCROLL_TAG_PREFIX = "prism_table_row_scroll_"
internal const val TABLE_EMPTY_MESSAGE_TAG = "prism_table_empty_message"
