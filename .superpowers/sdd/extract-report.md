# ChartWithLegend Extraction Report

## Helper Signature

```kotlin
// ui-charts/src/main/kotlin/dev/seenu/prism/ui/charts/legend/ChartWithLegend.kt
@Composable
internal fun ChartWithLegend(
    theme: ChartTheme,
    modifier: Modifier,
    entries: List<LegendEntry>,
    onLegendItemClick: ((String) -> Unit)?,
    plot: @Composable () -> Unit,
)
```

`legendCellModifier` moved here as a file-private `@Composable` fun. Foundation-only layout (Column/Row/Box).

## Three Call Sites

| Chart | entries expression | call |
|---|---|---|
| `PrismLineChart` | `if (data.series.isNotEmpty()) legendEntriesFor(...) else listOf(LegendEntry(data.label, theme.colors[0]))` | `ChartWithLegend(theme, modifier, entries, onLegendItemClick) { plot() }` |
| `PrismBarChart` | `legendEntriesFor(data, theme, hiddenSeries)` | `ChartWithLegend(theme, modifier, entries, onLegendItemClick) { plot() }` |
| `PrismPieChart` | `legendEntriesFor(data, theme, hiddenSeries)` | `ChartWithLegend(theme, modifier, entries, onLegendItemClick) { plot() }` |

## Verify Result

- **Goldens identical:** yes — `verifyPaparazziDebug` passed, BUILD SUCCESSFUL, 0 failures
- **Compile clean:** yes — `sample-charts:compileDebugKotlin` clean
- **Unit tests:** `testDebugUnitTest` passed (all existing tests green)

## Files Changed

- **Created:** `ui-charts/src/main/kotlin/dev/seenu/prism/ui/charts/legend/ChartWithLegend.kt`
- **Modified:** `ui-charts/src/main/kotlin/dev/seenu/prism/ui/charts/line/PrismLineChart.kt`
- **Modified:** `ui-charts/src/main/kotlin/dev/seenu/prism/ui/charts/bar/PrismBarChart.kt`
- **Modified:** `ui-charts/src/main/kotlin/dev/seenu/prism/ui/charts/pie/PrismPieChart.kt`

Removed per-file `legendCellModifier` private funs and the `if (theme.showLegend) { when (...) { ... } } else Box { ... }` blocks from all three charts.
Removed now-unused imports (`Column`, `heightIn`, `widthIn`, `LegendPosition`, `PrismChartLegend`) where no longer needed.
