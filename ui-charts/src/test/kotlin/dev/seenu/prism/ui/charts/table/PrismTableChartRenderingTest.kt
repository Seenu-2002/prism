package dev.seenu.prism.ui.charts.table

import androidx.compose.foundation.layout.size
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performScrollToIndex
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
}
