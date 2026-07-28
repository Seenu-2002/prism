package dev.seenu.prism.ui.navigation

import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.performClick
import dev.seenu.prism.core.Prism
import dev.seenu.prism.core.annotations.PrismColumnType
import dev.seenu.prism.core.model.ColumnSchema
import dev.seenu.prism.core.model.TableSchema
import dev.seenu.prism.ui.TestPrismFixtures
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import androidx.navigation.NavHostController
import androidx.navigation.compose.rememberNavController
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
class PrismNavHostTest {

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
    fun creatorAndEditorShareTheSameFilterDraft() {
        lateinit var navController: NavHostController
        rule.setContent {
            MaterialTheme {
                navController = rememberNavController()
                PrismNavHost(navController = navController)
            }
        }
        rule.waitForIdle()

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

        rule.onNodeWithText("Done").performClick()
        rule.waitForIdle()

        rule.onNodeWithText("Current filters: 1 condition").assertExists()
    }
}
