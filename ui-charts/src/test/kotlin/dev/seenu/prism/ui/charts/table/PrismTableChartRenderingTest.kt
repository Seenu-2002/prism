package dev.seenu.prism.ui.charts.table

import androidx.compose.foundation.layout.size
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeLeft
import androidx.compose.ui.unit.dp
import dev.seenu.prism.core.model.RecordTablePage
import dev.seenu.prism.ui.charts.theme.DefaultPrismChartTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34])
class PrismTableChartRenderingTest {

    @get:Rule
    val rule = createComposeRule()

    @Test
    fun renders_headers_and_row_cells() {
        val page = RecordTablePage(
            columns = listOf("name", "amount", "status"),
            rows = listOf(
                mapOf("name" to "Rent", "amount" to "1200", "status" to "paid"),
                mapOf("name" to "Water", "amount" to null, "status" to "pending")
            ),
            limit = 20,
            offset = 0,
            hasMore = false
        )

        rule.setContent {
            PrismTableChart(
                page = page,
                modifier = Modifier.size(360.dp, 220.dp),
                theme = DefaultPrismChartTheme()
            )
        }

        rule.onNodeWithText("name").assertIsDisplayed()
        rule.onNodeWithText("amount").assertIsDisplayed()
        rule.onNodeWithText("status").assertIsDisplayed()

        rule.onNodeWithText("Rent").assertIsDisplayed()
        rule.onNodeWithText("1200").assertIsDisplayed()
        rule.onNodeWithText("pending").assertIsDisplayed()
        rule.onNodeWithText("—").assertIsDisplayed()
    }

    @Test
    fun renders_empty_message_when_rows_are_empty() {
        val page = RecordTablePage(
            columns = listOf("name", "amount"),
            rows = emptyList(),
            limit = 20,
            offset = 0,
            hasMore = false
        )

        rule.setContent {
            PrismTableChart(
                page = page,
                modifier = Modifier.size(360.dp, 220.dp),
                theme = DefaultPrismChartTheme()
            )
        }

        rule.onNodeWithTag(TABLE_EMPTY_MESSAGE_TAG).assertIsDisplayed()
        rule.onNodeWithText("No records found").assertIsDisplayed()
    }

    @Test
    fun header_and_rows_share_horizontal_scroll_state() {
        val columns = listOf(
            "c1",
            "c2",
            "c3",
            "c4",
            "c5",
            "c6",
            "c7",
            "last_col"
        )
        val page = RecordTablePage(
            columns = columns,
            rows = listOf(columns.associateWith { "value_$it" }),
            limit = 20,
            offset = 0,
            hasMore = false
        )

        rule.setContent {
            PrismTableChart(
                page = page,
                modifier = Modifier.size(280.dp, 220.dp),
                minCellWidth = 140.dp,
                theme = DefaultPrismChartTheme()
            )
        }

        rule.onNodeWithText("value_c1").assertIsDisplayed()

        rule.onNodeWithTag(TABLE_HEADER_SCROLL_TAG).performTouchInput { swipeLeft() }
        rule.onNodeWithTag(TABLE_HEADER_SCROLL_TAG).performTouchInput { swipeLeft() }

        rule.onNodeWithText("value_c1").assertIsNotDisplayed()
        rule.onNodeWithText("last_col").assertIsDisplayed()
        rule.onNodeWithText("value_last_col").assertIsDisplayed()
    }

    @Test
    fun lazy_row_list_scales_and_scrolls_to_distant_rows() {
        val page = RecordTablePage(
            columns = listOf("id", "value"),
            rows = (0 until 300).map { index ->
                mapOf("id" to "row-$index", "value" to "value-$index")
            },
            limit = 300,
            offset = 0,
            hasMore = false
        )

        rule.setContent {
            PrismTableChart(
                page = page,
                modifier = Modifier.size(360.dp, 220.dp),
                theme = DefaultPrismChartTheme()
            )
        }

        rule.onAllNodesWithText("row-250").assertCountEquals(0)

        rule.onNodeWithTag(TABLE_ROWS_TAG).performScrollToIndex(250)

        rule.onNodeWithText("row-250").assertIsDisplayed()
    }

    @Test
    fun renders_mapped_column_labels_when_provided() {
        val page = RecordTablePage(
            columns = listOf("transaction_date", "payment_status"),
            rows = listOf(
                mapOf("transaction_date" to "2024-01-15", "payment_status" to "completed"),
                mapOf("transaction_date" to "2024-01-16", "payment_status" to "pending")
            ),
            limit = 20,
            offset = 0,
            hasMore = false
        )

        rule.setContent {
            PrismTableChart(
                page = page,
                modifier = Modifier.size(360.dp, 220.dp),
                columnLabel = { it.uppercase() },
                theme = DefaultPrismChartTheme()
            )
        }

        rule.onNodeWithText("TRANSACTION_DATE").assertIsDisplayed()
        rule.onNodeWithText("PAYMENT_STATUS").assertIsDisplayed()
        // Data rows should still be raw
        rule.onNodeWithText("2024-01-15").assertIsDisplayed()
        rule.onNodeWithText("completed").assertIsDisplayed()
    }

    @Test
    fun renders_raw_column_names_when_label_not_provided() {
        val page = RecordTablePage(
            columns = listOf("transaction_date", "payment_status"),
            rows = listOf(
                mapOf("transaction_date" to "2024-01-15", "payment_status" to "completed")
            ),
            limit = 20,
            offset = 0,
            hasMore = false
        )

        rule.setContent {
            PrismTableChart(
                page = page,
                modifier = Modifier.size(360.dp, 220.dp),
                theme = DefaultPrismChartTheme()
                // columnLabel omitted, defaults to identity { it }
            )
        }

        rule.onNodeWithText("transaction_date").assertIsDisplayed()
        rule.onNodeWithText("payment_status").assertIsDisplayed()
    }

    @Test
    fun cellValue_lambda_transforms_raw_value_to_display_text() {
        val epochMillisString = "1705276800000" // 2024-01-15 00:00:00 UTC
        val formattedDateText = "Jan 15, 2024"
        
        val page = RecordTablePage(
            columns = listOf("date_column", "name"),
            rows = listOf(
                mapOf("date_column" to epochMillisString, "name" to "Transaction A"),
                mapOf("date_column" to null, "name" to "Transaction B")
            ),
            limit = 20,
            offset = 0,
            hasMore = false
        )

        rule.setContent {
            PrismTableChart(
                page = page,
                modifier = Modifier.size(360.dp, 220.dp),
                cellValue = { column, rawValue ->
                    when {
                        column == "date_column" && rawValue == epochMillisString -> formattedDateText
                        else -> rawValue
                    }
                },
                theme = DefaultPrismChartTheme()
            )
        }

        // Cell with transformed value should show formatted text
        rule.onNodeWithText(formattedDateText).assertIsDisplayed()
        // Raw epoch value should NOT be displayed
        rule.onAllNodesWithText(epochMillisString).assertCountEquals(0)
        // Null cell should still render placeholder
        rule.onNodeWithText("—").assertIsDisplayed()
        // Non-transformed value should still render raw
        rule.onNodeWithText("Transaction A").assertIsDisplayed()
    }
}
