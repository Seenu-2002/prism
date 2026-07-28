package dev.seenu.prism.ui.creator

import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import dev.seenu.prism.core.Prism
import dev.seenu.prism.core.annotations.PrismColumnType
import dev.seenu.prism.core.model.ColumnSchema
import dev.seenu.prism.core.model.TableSchema
import dev.seenu.prism.core.query.Filter
import dev.seenu.prism.core.query.FilterOperator
import dev.seenu.prism.ui.TestPrismFixtures
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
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
class PrismChartCreatorScreenUiTest {

    @get:Rule
    val rule = createComposeRule()

    private val table = TableSchema(
        tableName = "transactions",
        displayName = "Transactions",
        columns = listOf(
            ColumnSchema("category", "Category", PrismColumnType.TEXT),
            ColumnSchema("amount", "Amount", PrismColumnType.NUMBER)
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
    fun creatorScreen_showsGuidedSections_andSelectedStates() {
        val viewModel = ChartCreatorViewModel()
        viewModel.selectTable(table)
        viewModel.selectXColumn(table.columns[0])
        viewModel.selectYColumn(table.columns[1])

        rule.setContent {
            MaterialTheme {
                PrismChartCreatorScreen(
                    onSave = {},
                    onCancel = {},
                    onEditFilters = {},
                    viewModel = viewModel
                )
            }
        }
        rule.waitForIdle()

        rule.onNodeWithText("Basics").assertExists()
        rule.onNodeWithText("Axes & Aggregation").assertExists()

        rule.onNodeWithTag("creator-table-transactions").assertIsSelected()
        rule.onNodeWithTag("creator-x-axis-transactions-category").assertIsSelected()
        rule.onNodeWithTag("creator-y-axis-transactions-amount").assertIsSelected()
        rule.onNodeWithTag("creator-chart-type-bar").assertIsSelected()
        rule.onNodeWithTag("creator-aggregation-count").assertIsSelected()

        rule.onNodeWithText("Selected table: Transactions").assertExists()
        rule.onNodeWithText("Selected X-axis: Category").assertExists()
        rule.onNodeWithText("Selected Y-axis: Amount").assertExists()
        rule.onNodeWithText("Add filters").assertExists()
    }

    @Test
    fun creatorScreen_showsFilterSummaryCard_andEditAction_whenDraftExists() {
        val viewModel = ChartCreatorViewModel()
        viewModel.selectTable(table)
        viewModel.onFilterAction(dev.seenu.prism.ui.creator.filter.FilterDraftAction.AddRule("root"))
        viewModel.onFilterAction(
            dev.seenu.prism.ui.creator.filter.FilterDraftAction.UpdateRule(
                "root/0",
                Filter("category", FilterOperator.EQUALS, "Food")
            )
        )

        rule.setContent {
            MaterialTheme {
                PrismChartCreatorScreen(
                    onSave = {},
                    onCancel = {},
                    onEditFilters = {},
                    viewModel = viewModel
                )
            }
        }
        rule.waitForIdle()

        rule.onNodeWithText("Category = Food").assertExists()
        rule.onNodeWithText("Edit filters").assertExists()
        rule.onNodeWithText("Edit filters").assertIsEnabled()
    }

    @Test
    fun creatorScreen_showsValidationWarning_withSummary_whenDraftIsInvalid() {
        val viewModel = ChartCreatorViewModel()
        viewModel.selectTable(table)
        viewModel.onFilterAction(dev.seenu.prism.ui.creator.filter.FilterDraftAction.AddRule("root"))

        rule.setContent {
            MaterialTheme {
                PrismChartCreatorScreen(
                    onSave = {},
                    onCancel = {},
                    onEditFilters = {},
                    viewModel = viewModel
                )
            }
        }
        rule.waitForIdle()

        rule.onNodeWithText("[Choose column]").assertExists()
        rule.onNodeWithText("Choose a column").assertExists()
        rule.onNodeWithText("Edit filters").assertExists()
    }

    @Test
    fun creatorScreen_showsEmptyFiltersPrompt_whenSelectedTableDisappears() {
        var currentTables = listOf(table)
        Prism.reset()
        Prism.initialize(
            dataSource = TestPrismFixtures.createFakeAnalyticsDataSource(),
            configStore = TestPrismFixtures.createFakeChartConfigStore(),
            schemaProvider = object : dev.seenu.prism.core.contracts.SchemaProvider {
                override suspend fun discoverSchema() =
                    dev.seenu.prism.core.result.PrismResult.Success(currentTables)
            }
        )

        val viewModel = ChartCreatorViewModel()
        viewModel.selectTable(table)
        viewModel.onFilterAction(dev.seenu.prism.ui.creator.filter.FilterDraftAction.AddRule("root"))
        viewModel.onFilterAction(
            dev.seenu.prism.ui.creator.filter.FilterDraftAction.UpdateRule(
                "root/0",
                Filter("category", FilterOperator.EQUALS, "Food")
            )
        )

        rule.setContent {
            MaterialTheme {
                PrismChartCreatorScreen(
                    onSave = {},
                    onCancel = {},
                    onEditFilters = {},
                    viewModel = viewModel
                )
            }
        }
        rule.waitForIdle()

        currentTables = emptyList()
        viewModel.refreshSchema()
        rule.waitForIdle()

        rule.onNodeWithText("Select a table first to configure filters.").assertExists()
        rule.onAllNodesWithText("Edit filters", useUnmergedTree = true).assertCountEquals(0)
    }

    @Test
    fun creatorScreen_showsFiltersPlaceholder_whenNoTableIsSelected() {
        val viewModel = ChartCreatorViewModel()

        rule.setContent {
            MaterialTheme {
                PrismChartCreatorScreen(
                    onSave = {},
                    onCancel = {},
                    onEditFilters = {},
                    viewModel = viewModel
                )
            }
        }
        rule.waitForIdle()

        rule.onNodeWithText("Select a table first to configure filters.").assertExists()
        rule.onAllNodesWithText("Add filters", useUnmergedTree = true).assertCountEquals(0)
        rule.onAllNodesWithText("Edit filters", useUnmergedTree = true).assertCountEquals(0)
    }
}
