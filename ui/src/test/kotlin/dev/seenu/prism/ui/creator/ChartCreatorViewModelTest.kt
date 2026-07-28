package dev.seenu.prism.ui.creator

import dev.seenu.prism.core.Prism
import dev.seenu.prism.core.annotations.PrismColumnType
import dev.seenu.prism.core.model.ChartConfig
import dev.seenu.prism.core.model.ChartData
import dev.seenu.prism.core.model.ColumnSchema
import dev.seenu.prism.core.model.TableSchema
import dev.seenu.prism.core.query.Aggregation
import dev.seenu.prism.core.query.Filter
import dev.seenu.prism.core.query.FilterGroup
import dev.seenu.prism.core.query.FilterGroupOperator
import dev.seenu.prism.core.query.FilterOperator
import dev.seenu.prism.core.model.ChartType
import dev.seenu.prism.core.result.PrismResult
import dev.seenu.prism.core.result.PrismException
import dev.seenu.prism.ui.TestPrismFixtures
import dev.seenu.prism.ui.creator.filter.FilterDraftAction
import dev.seenu.prism.ui.creator.filter.FilterDraftPath
import dev.seenu.prism.ui.creator.filter.FilterTreeValidationError
import dev.seenu.prism.ui.creator.filter.FilterTreeValidationState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class ChartCreatorViewModelTest {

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
    fun initialState_hasNullFilterDraft_andValidValidation() {
        val viewModel = ChartCreatorViewModel()

        assertNull(viewModel.uiState.value.filterDraft)
        assertEquals(FilterTreeValidationState.Valid, viewModel.uiState.value.filterValidation)
    }

    @Test
    fun onFilterAction_addRule_createsRootGroupWithEmptyRule() {
        val viewModel = ChartCreatorViewModel()
        viewModel.selectTable(table)

        viewModel.onFilterAction(FilterDraftAction.AddRule(FilterDraftPath.ROOT))

        val draft = viewModel.uiState.value.filterDraft as FilterGroup
        assertEquals(FilterGroupOperator.AND, draft.operator)
        assertEquals(1, draft.children.size)
        assertEquals(Filter("", FilterOperator.EQUALS, ""), draft.children.single())
    }

    @Test
    fun onFilterAction_addRule_makesValidationInvalid_withMissingColumn() {
        val viewModel = ChartCreatorViewModel()
        viewModel.selectTable(table)

        viewModel.onFilterAction(FilterDraftAction.AddRule(FilterDraftPath.ROOT))

        val validation = viewModel.uiState.value.filterValidation as FilterTreeValidationState.Invalid
        assertEquals(listOf(FilterTreeValidationError.MissingColumn("root/0")), validation.errors)
    }

    @Test
    fun onFilterAction_updateRule_toValidRule_makesValidationValid() {
        val viewModel = ChartCreatorViewModel()
        viewModel.selectTable(table)
        viewModel.onFilterAction(FilterDraftAction.AddRule(FilterDraftPath.ROOT))

        viewModel.onFilterAction(
            FilterDraftAction.UpdateRule("root/0", Filter("category", FilterOperator.EQUALS, "Food"))
        )

        assertEquals(FilterTreeValidationState.Valid, viewModel.uiState.value.filterValidation)
    }

    @Test
    fun onFilterAction_removeLastRule_collapsesDraftBackToNull() {
        val viewModel = ChartCreatorViewModel()
        viewModel.selectTable(table)
        viewModel.onFilterAction(FilterDraftAction.AddRule(FilterDraftPath.ROOT))

        viewModel.onFilterAction(FilterDraftAction.RemoveNode("root/0"))

        assertNull(viewModel.uiState.value.filterDraft)
        assertEquals(FilterTreeValidationState.Valid, viewModel.uiState.value.filterValidation)
    }

    @Test
    fun onFilterAction_addGroup_thenAddRuleInsideIt_nestsCorrectly() {
        val viewModel = ChartCreatorViewModel()
        viewModel.selectTable(table)

        viewModel.onFilterAction(FilterDraftAction.AddGroup(FilterDraftPath.ROOT))
        viewModel.onFilterAction(FilterDraftAction.AddRule("root/0"))

        val root = viewModel.uiState.value.filterDraft as FilterGroup
        val nestedGroup = root.children.single() as FilterGroup
        assertEquals(1, nestedGroup.children.size)
        assertTrue(nestedGroup.children.single() is Filter)
    }

    @Test
    fun selectTable_resetsFilterDraft_andValidation() {
        val viewModel = ChartCreatorViewModel()
        viewModel.selectTable(table)
        viewModel.onFilterAction(FilterDraftAction.AddRule(FilterDraftPath.ROOT))
        assertTrue(viewModel.uiState.value.filterDraft != null)

        val otherTable = table.copy(tableName = "events", displayName = "Events")
        viewModel.selectTable(otherTable)

        assertNull(viewModel.uiState.value.filterDraft)
        assertEquals(FilterTreeValidationState.Valid, viewModel.uiState.value.filterValidation)
    }

    @Test
    fun refreshSchema_whenSelectedTableDisappears_clearsDraftAndSelection() {
        var currentTables = listOf(table)
        Prism.reset()
        Prism.initialize(
            dataSource = TestPrismFixtures.createFakeAnalyticsDataSource(),
            configStore = TestPrismFixtures.createFakeChartConfigStore(),
            schemaProvider = object : dev.seenu.prism.core.contracts.SchemaProvider {
                override suspend fun discoverSchema() = PrismResult.Success(currentTables)
            }
        )

        val viewModel = ChartCreatorViewModel()
        viewModel.selectTable(table)
        viewModel.onFilterAction(FilterDraftAction.AddRule(FilterDraftPath.ROOT))

        currentTables = emptyList()
        viewModel.refreshSchema()

        val state = viewModel.uiState.value
        assertNull(state.selectedTable)
        assertNull(state.selectedXColumn)
        assertNull(state.selectedYColumn)
        assertNull(state.filterDraft)
        assertEquals(FilterTreeValidationState.Valid, state.filterValidation)
    }

    @Test
    fun refreshSchema_whenColumnsChange_revalidatesDraftInPlace() {
        var currentTables = listOf(table)
        Prism.reset()
        Prism.initialize(
            dataSource = TestPrismFixtures.createFakeAnalyticsDataSource(),
            configStore = TestPrismFixtures.createFakeChartConfigStore(),
            schemaProvider = object : dev.seenu.prism.core.contracts.SchemaProvider {
                override suspend fun discoverSchema() = PrismResult.Success(currentTables)
            }
        )

        val viewModel = ChartCreatorViewModel()
        viewModel.selectTable(table)
        viewModel.onFilterAction(FilterDraftAction.AddRule(FilterDraftPath.ROOT))
        viewModel.onFilterAction(
            FilterDraftAction.UpdateRule(
                "root/0",
                Filter("amount", FilterOperator.GREATER_THAN, "100")
            )
        )

        currentTables = listOf(
            table.copy(
                columns = listOf(
                    ColumnSchema("category", "Category", PrismColumnType.TEXT),
                    ColumnSchema("region", "Region", PrismColumnType.TEXT)
                )
            )
        )
        viewModel.refreshSchema()

        val state = viewModel.uiState.value
        assertEquals("transactions", state.selectedTable?.tableName)
        assertEquals(2, state.selectedTable?.columns?.size)
        val validation = state.filterValidation as FilterTreeValidationState.Invalid
        assertEquals(listOf(FilterTreeValidationError.StaleColumn("root/0", "amount")), validation.errors)
    }

    @Test
    fun reset_restoresDefaults_andKeepsAvailableTables() {
        Prism.reset()
        Prism.initialize(
            dataSource = object : dev.seenu.prism.core.contracts.AnalyticsDataSource by TestPrismFixtures.createFakeAnalyticsDataSource() {
                override suspend fun executeQuery(config: ChartConfig): PrismResult<ChartData> {
                    return PrismResult.Error(PrismException.QueryException("boom"))
                }
            },
            configStore = TestPrismFixtures.createFakeChartConfigStore(),
            schemaProvider = TestPrismFixtures.createFakeSchemaProvider(tables = listOf(table))
        )

        val viewModel = ChartCreatorViewModel()
        viewModel.selectTable(table)
        viewModel.selectXColumn(table.columns[0])
        viewModel.selectYColumn(table.columns[1])
        viewModel.setChartType(ChartType.LINE)
        viewModel.setAggregation(Aggregation.SUM)
        viewModel.setTitle("Custom title")
        viewModel.onFilterAction(FilterDraftAction.AddRule(FilterDraftPath.ROOT))
        viewModel.onFilterAction(
            FilterDraftAction.UpdateRule("root/0", Filter("category", FilterOperator.EQUALS, "Food"))
        )
        viewModel.preview()

        assertEquals("boom", viewModel.uiState.value.error)

        viewModel.reset()

        val state = viewModel.uiState.value
        assertEquals(listOf(table), state.availableTables)
        assertNull(state.selectedTable)
        assertNull(state.selectedXColumn)
        assertNull(state.selectedYColumn)
        assertEquals(ChartType.BAR, state.chartType)
        assertEquals(Aggregation.COUNT, state.aggregation)
        assertEquals("", state.title)
        assertNull(state.previewData)
        assertNull(state.error)
        assertNull(state.filterDraft)
        assertEquals(FilterTreeValidationState.Valid, state.filterValidation)
        assertEquals(false, state.isLoading)
    }

    @Test
    fun onFilterAction_updateGroupOperator_changesRootOperator() {
        val viewModel = ChartCreatorViewModel()
        viewModel.selectTable(table)
        viewModel.onFilterAction(FilterDraftAction.AddRule(FilterDraftPath.ROOT))

        viewModel.onFilterAction(FilterDraftAction.UpdateGroupOperator(FilterDraftPath.ROOT, FilterGroupOperator.OR))

        val draft = viewModel.uiState.value.filterDraft as FilterGroup
        assertEquals(FilterGroupOperator.OR, draft.operator)
    }

    @Test
    fun onFilterAction_clear_resetsDraftToNull() {
        val viewModel = ChartCreatorViewModel()
        viewModel.selectTable(table)
        viewModel.onFilterAction(FilterDraftAction.AddRule(FilterDraftPath.ROOT))

        viewModel.onFilterAction(FilterDraftAction.Clear)

        assertNull(viewModel.uiState.value.filterDraft)
        assertEquals(FilterTreeValidationState.Valid, viewModel.uiState.value.filterValidation)
    }

    @Test
    fun preview_withInvalidFilterDraft_abortsWithoutCallingDataSource() {
        var executeQueryCallCount = 0
        Prism.reset()
        Prism.initialize(
            dataSource = object : dev.seenu.prism.core.contracts.AnalyticsDataSource by TestPrismFixtures.createFakeAnalyticsDataSource() {
                override suspend fun executeQuery(config: dev.seenu.prism.core.model.ChartConfig) =
                    TestPrismFixtures.createFakeAnalyticsDataSource().executeQuery(config).also { executeQueryCallCount++ }
            },
            configStore = TestPrismFixtures.createFakeChartConfigStore(),
            schemaProvider = TestPrismFixtures.createFakeSchemaProvider(tables = listOf(table))
        )

        val viewModel = ChartCreatorViewModel()
        viewModel.selectTable(table)
        viewModel.selectXColumn(table.columns[0])
        viewModel.selectYColumn(table.columns[1])
        viewModel.onFilterAction(FilterDraftAction.AddRule(FilterDraftPath.ROOT))

        viewModel.preview()

        assertEquals(0, executeQueryCallCount)
        assertNull(viewModel.uiState.value.previewData)
    }

    @Test
    fun save_withInvalidFilterDraft_abortsWithoutCallingConfigStore() {
        var saveCallCount = 0
        Prism.reset()
        Prism.initialize(
            dataSource = TestPrismFixtures.createFakeAnalyticsDataSource(),
            configStore = object : dev.seenu.prism.core.contracts.ChartConfigStore by TestPrismFixtures.createFakeChartConfigStore() {
                override suspend fun saveChartConfig(config: dev.seenu.prism.core.model.ChartConfig) =
                    TestPrismFixtures.createFakeChartConfigStore().saveChartConfig(config).also { saveCallCount++ }
            },
            schemaProvider = TestPrismFixtures.createFakeSchemaProvider(tables = listOf(table))
        )

        val viewModel = ChartCreatorViewModel()
        viewModel.selectTable(table)
        viewModel.selectXColumn(table.columns[0])
        viewModel.selectYColumn(table.columns[1])
        viewModel.onFilterAction(FilterDraftAction.AddRule(FilterDraftPath.ROOT))

        var savedConfig: dev.seenu.prism.core.model.ChartConfig? = null
        viewModel.save { savedConfig = it }

        assertEquals(0, saveCallCount)
        assertNull(savedConfig)
    }

    @Test
    fun save_withValidFlatAndFilters_mirrorsIntoLegacyFiltersAndFilterExpression() {
        var savedConfig: dev.seenu.prism.core.model.ChartConfig? = null
        val viewModel = ChartCreatorViewModel()
        viewModel.selectTable(table)
        viewModel.selectXColumn(table.columns[0])
        viewModel.selectYColumn(table.columns[1])
        viewModel.onFilterAction(FilterDraftAction.AddRule(FilterDraftPath.ROOT))
        viewModel.onFilterAction(
            FilterDraftAction.UpdateRule("root/0", Filter("category", FilterOperator.EQUALS, "Food"))
        )

        viewModel.save { savedConfig = it }

        val config = requireNotNull(savedConfig)
        assertEquals(listOf(Filter("category", FilterOperator.EQUALS, "Food")), config.filters)
        assertEquals(
            FilterGroup(FilterGroupOperator.AND, listOf(Filter("category", FilterOperator.EQUALS, "Food"))),
            config.filterExpression
        )
    }

    @Test
    fun save_withNestedOrGroup_setsFilterExpression_withoutMirroringToLegacyFilters() {
        var savedConfig: dev.seenu.prism.core.model.ChartConfig? = null
        val viewModel = ChartCreatorViewModel()
        viewModel.selectTable(table)
        viewModel.selectXColumn(table.columns[0])
        viewModel.selectYColumn(table.columns[1])
        viewModel.onFilterAction(FilterDraftAction.AddGroup(FilterDraftPath.ROOT))
        viewModel.onFilterAction(FilterDraftAction.UpdateGroupOperator("root/0", FilterGroupOperator.OR))
        viewModel.onFilterAction(FilterDraftAction.AddRule("root/0"))
        viewModel.onFilterAction(
            FilterDraftAction.UpdateRule("root/0/0", Filter("category", FilterOperator.EQUALS, "Food"))
        )

        viewModel.save { savedConfig = it }

        val config = requireNotNull(savedConfig)
        assertTrue(config.filters.isEmpty())
        val expression = config.filterExpression as FilterGroup
        assertEquals(FilterGroupOperator.AND, expression.operator)
        val nested = expression.children.single() as FilterGroup
        assertEquals(FilterGroupOperator.OR, nested.operator)
    }
}
