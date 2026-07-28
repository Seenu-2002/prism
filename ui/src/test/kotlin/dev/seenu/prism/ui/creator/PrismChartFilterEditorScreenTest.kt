package dev.seenu.prism.ui.creator

import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import dev.seenu.prism.core.Prism
import dev.seenu.prism.core.annotations.PrismColumnType
import dev.seenu.prism.core.model.ColumnSchema
import dev.seenu.prism.core.model.TableSchema
import dev.seenu.prism.core.query.Filter
import dev.seenu.prism.core.query.FilterOperator
import dev.seenu.prism.ui.TestPrismFixtures
import dev.seenu.prism.ui.creator.filter.FilterDraftAction
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34])
class PrismChartFilterEditorScreenTest {

    @get:Rule
    val rule = createComposeRule()

    private val table = TableSchema(
        tableName = "transactions",
        displayName = "Transactions",
        columns = listOf(
            ColumnSchema("category", "Category", PrismColumnType.TEXT),
            ColumnSchema("amount", "Amount", PrismColumnType.NUMBER),
            ColumnSchema("createdAt", "Created At", PrismColumnType.DATE),
            ColumnSchema("isRefund", "Is Refund", PrismColumnType.BOOLEAN)
        )
    )

    @Before
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        Prism.reset()
        Prism.initialize(
            dataSource = TestPrismFixtures.createFakeAnalyticsDataSource(),
            configStore = TestPrismFixtures.createFakeChartConfigStore(),
            schemaProvider = TestPrismFixtures.createFakeSchemaProvider(tables = listOf(table))
        )
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
        Prism.reset()
    }

    @Test
    fun filterEditorScreen_showsCurrentDraftWhenOpened() {
        val viewModel = ChartCreatorViewModel()
        viewModel.selectTable(table)
        viewModel.onFilterAction(FilterDraftAction.AddRule("root"))
        viewModel.onFilterAction(
            FilterDraftAction.UpdateRule(
                "root/0",
                Filter("category", FilterOperator.EQUALS, "Food")
            )
        )

        rule.setContent {
            MaterialTheme {
                PrismChartFilterEditorScreen(
                    onBack = {},
                    viewModel = viewModel
                )
            }
        }
        rule.waitForIdle()

        rule.onNodeWithText("Edit Filters").assertExists()
        rule.onNodeWithText("Food").assertExists()
        rule.onNodeWithText("Category").assertExists()
    }

    @Test
    fun filterEditorScreen_doneOnValidDraft_closesEditor() {
        val viewModel = ChartCreatorViewModel()
        viewModel.selectTable(table)
        viewModel.onFilterAction(FilterDraftAction.AddRule("root"))
        viewModel.onFilterAction(
            FilterDraftAction.UpdateRule(
                "root/0",
                Filter("category", FilterOperator.EQUALS, "Food")
            )
        )

        var backCalls = 0
        rule.setContent {
            MaterialTheme {
                PrismChartFilterEditorScreen(
                    onBack = { backCalls += 1 },
                    viewModel = viewModel
                )
            }
        }
        rule.waitForIdle()

        rule.onNodeWithText("Done").assertIsDisplayed().performClick()
        rule.waitForIdle()

        assertEquals(1, backCalls)
        assertNotNull(viewModel.uiState.value.filterDraft)
    }

    @Test
    fun filterEditorScreen_doneOnInvalidDraft_keepsEditorOpenAndShowsErrors() {
        val viewModel = ChartCreatorViewModel()
        viewModel.selectTable(table)
        viewModel.onFilterAction(FilterDraftAction.AddRule("root"))

        var backCalls = 0
        rule.setContent {
            MaterialTheme {
                PrismChartFilterEditorScreen(
                    onBack = { backCalls += 1 },
                    viewModel = viewModel
                )
            }
        }
        rule.waitForIdle()

        rule.onNodeWithText("Choose a column").assertExists()
        rule.onNodeWithText("Done").performClick()
        rule.waitForIdle()

        assertEquals(0, backCalls)
        rule.onNodeWithText("Choose a column").assertExists()
    }

    @Test
    fun filterEditorScreen_backButton_closesWithoutMutatingDraft() {
        val viewModel = ChartCreatorViewModel()
        viewModel.selectTable(table)
        viewModel.onFilterAction(FilterDraftAction.AddRule("root"))
        viewModel.onFilterAction(
            FilterDraftAction.UpdateRule(
                "root/0",
                Filter("category", FilterOperator.EQUALS, "Food")
            )
        )

        var backCalls = 0
        rule.setContent {
            MaterialTheme {
                PrismChartFilterEditorScreen(
                    onBack = { backCalls += 1 },
                    viewModel = viewModel
                )
            }
        }
        rule.waitForIdle()

        rule.onNodeWithContentDescription("Back").performClick()
        rule.waitForIdle()

        assertEquals(1, backCalls)
        assertNotNull(viewModel.uiState.value.filterDraft)
    }

    @Test
    fun filterEditorScreen_showsPlaceholder_whenNoTableIsSelected() {
        val viewModel = ChartCreatorViewModel()

        rule.setContent {
            MaterialTheme {
                PrismChartFilterEditorScreen(
                    onBack = {},
                    viewModel = viewModel
                )
            }
        }
        rule.waitForIdle()

        rule.onNodeWithText("Select a table first to configure filters.").assertExists()
    }

    @Test
    fun filterEditorScreen_usesDatePickerInput_forDateColumn() {
        val viewModel = ChartCreatorViewModel()
        viewModel.selectTable(table)
        viewModel.onFilterAction(FilterDraftAction.AddRule("root"))
        viewModel.onFilterAction(
            FilterDraftAction.UpdateRule(
                "root/0",
                Filter("createdAt", FilterOperator.EQUALS, "")
            )
        )

        rule.setContent {
            MaterialTheme {
                PrismChartFilterEditorScreen(
                    onBack = {},
                    viewModel = viewModel
                )
            }
        }
        rule.waitForIdle()

        rule.onNodeWithText("Pick date").assertExists()
        rule.onAllNodesWithText("Value", useUnmergedTree = true).assertCountEquals(0)
    }

    @Test
    fun filterEditorScreen_usesBooleanDropdown_forBooleanColumn() {
        val viewModel = ChartCreatorViewModel()
        viewModel.selectTable(table)
        viewModel.onFilterAction(FilterDraftAction.AddRule("root"))
        viewModel.onFilterAction(
            FilterDraftAction.UpdateRule(
                "root/0",
                Filter("isRefund", FilterOperator.EQUALS, "")
            )
        )

        rule.setContent {
            MaterialTheme {
                PrismChartFilterEditorScreen(
                    onBack = {},
                    viewModel = viewModel
                )
            }
        }
        rule.waitForIdle()

        rule.onNodeWithText("Select value").performClick()
        rule.onNodeWithText("True").assertExists()
        rule.onNodeWithText("False").assertExists()
        rule.onNodeWithText("True").performClick()
        rule.waitForIdle()

        rule.onAllNodesWithText("True", useUnmergedTree = true).assertCountEquals(1)
    }
}
