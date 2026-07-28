package dev.seenu.prism.ui.navigation

import android.content.Context
import androidx.activity.ComponentActivity
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.performClick
import androidx.lifecycle.ViewModelProvider
import androidx.navigation.NavHostController
import androidx.navigation.compose.rememberNavController
import dev.seenu.prism.core.Prism
import dev.seenu.prism.core.annotations.PrismColumnType
import dev.seenu.prism.core.model.ColumnSchema
import dev.seenu.prism.core.model.TableSchema
import dev.seenu.prism.core.model.ChartType
import dev.seenu.prism.core.result.PrismResult
import dev.seenu.prism.ui.TestPrismFixtures
import dev.seenu.prism.ui.creator.ChartCreatorViewModel
import dev.seenu.prism.ui.creator.filter.FilterDraftAction
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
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
class PrismNavHostTest {

    @get:Rule
    val rule = createAndroidComposeRule<ComponentActivity>()

    private val table = TableSchema(
        tableName = "transactions",
        displayName = "Transactions",
        columns = listOf(
            ColumnSchema("category", "Category", PrismColumnType.TEXT),
            ColumnSchema("amount", "Amount", PrismColumnType.NUMBER)
        )
    )
    private var currentTables = listOf(table)
    private val mutableSchemaProvider = object : dev.seenu.prism.core.contracts.SchemaProvider {
        override suspend fun discoverSchema(): PrismResult<List<TableSchema>> = PrismResult.Success(currentTables)
    }

    @Before
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        Prism.reset()
        Prism.initialize(
            dataSource = TestPrismFixtures.createFakeAnalyticsDataSource(),
            configStore = TestPrismFixtures.createFakeChartConfigStore(),
            schemaProvider = mutableSchemaProvider
        )
        currentTables = listOf(table)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
        Prism.reset()
    }

    @Test
    fun creatorAndEditorShareTheSameFilterDraft() {
        lateinit var navController: NavHostController
        lateinit var firstViewModel: ChartCreatorViewModel
        lateinit var secondViewModel: ChartCreatorViewModel
        rule.setContent {
            MaterialTheme {
                navController = rememberNavController()
                PrismNavHost(navController = navController)
            }
        }
        rule.waitForIdle()

        rule.runOnIdle {
            firstViewModel = ViewModelProvider(rule.activity)[ChartCreatorViewModel::class.java]
        }

        rule.onNodeWithContentDescription("Create chart").performClick()
        rule.waitForIdle()

        rule.onNodeWithTag("creator-table-transactions").performClick()
        rule.waitForIdle()

        rule.runOnIdle {
            navController.navigate(PrismRoutes.filterEditor())
        }
        rule.waitForIdle()

        rule.onNodeWithText("Edit Filters").assertExists()
        rule.onAllNodesWithText("+ Add Condition", useUnmergedTree = true).onFirst().performClick()
        rule.waitForIdle()
        assertNotNull(firstViewModel.uiState.value.filterDraft)

        rule.onNodeWithText("Done").performClick()
        rule.waitForIdle()

        rule.runOnIdle {
            secondViewModel = ViewModelProvider(rule.activity)[ChartCreatorViewModel::class.java]
        }
        assertEquals(firstViewModel, secondViewModel)
        assertEquals(firstViewModel, secondViewModel)
    }

    @Test
    fun directFilterEditorEntry_withoutSelectedTable_returnsToDashboardAndClearsDraft() {
        lateinit var navController: NavHostController
        lateinit var viewModel: ChartCreatorViewModel
        rule.setContent {
            MaterialTheme {
                navController = rememberNavController()
                PrismNavHost(navController = navController)
            }
        }
        rule.waitForIdle()

        rule.runOnIdle {
            viewModel = ViewModelProvider(rule.activity)[ChartCreatorViewModel::class.java]
            viewModel.setTitle("Custom title")
            viewModel.setChartType(ChartType.LINE)
            navController.navigate(PrismRoutes.filterEditor())
        }
        rule.waitForIdle()

        rule.runOnIdle {
            assertEquals(PrismRoutes.DASHBOARD, navController.currentBackStackEntry?.destination?.route)
            assertNull(viewModel.uiState.value.filterDraft)
            assertEquals("", viewModel.uiState.value.title)
            assertEquals(ChartType.BAR, viewModel.uiState.value.chartType)
        }
    }

    @Test
    fun editorRecoveries_whenSelectedTableDisappears_whileOpen_returnsToCreator() {
        lateinit var navController: NavHostController
        lateinit var viewModel: ChartCreatorViewModel
        rule.setContent {
            MaterialTheme {
                navController = rememberNavController()
                PrismNavHost(navController = navController)
            }
        }
        rule.waitForIdle()

        rule.runOnIdle {
            viewModel = ViewModelProvider(rule.activity)[ChartCreatorViewModel::class.java]
        }

        rule.onNodeWithContentDescription("Create chart").performClick()
        rule.waitForIdle()
        rule.onNodeWithTag("creator-table-transactions").performClick()
        rule.waitForIdle()

        rule.runOnIdle {
            viewModel.onFilterAction(FilterDraftAction.AddRule("root"))
            viewModel.onFilterAction(
                FilterDraftAction.UpdateRule(
                    "root/0",
                    dev.seenu.prism.core.query.Filter("category", dev.seenu.prism.core.query.FilterOperator.EQUALS, "Food")
                )
            )
            navController.navigate(PrismRoutes.filterEditor())
        }
        rule.waitForIdle()

        currentTables = emptyList()
        viewModel.refreshSchema()
        rule.waitForIdle()

        rule.onNodeWithText("Select a table first to configure filters.").assertExists()
        rule.onAllNodesWithText("Edit filters", useUnmergedTree = true).assertCountEquals(0)
        rule.runOnIdle {
            assertEquals(PrismRoutes.CREATOR, navController.currentBackStackEntry?.destination?.route)
            assertNull(viewModel.uiState.value.filterDraft)
        }
    }
}
