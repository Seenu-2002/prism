# Multi-series Legend — Phase 5 Implementation Plan (Demos)

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development.

**Goal:** Add an interactive multi-series + legend demo to `:sample-charts` exercising grouped/stacked bars, legend position, and tap-to-hide.

**Tech Stack:** Kotlin, Compose + Material3 (allowed in `:sample-charts`).

## Global Constraints
- `:sample-charts` is demo-only (Material3 allowed). No library changes.
- `./gradlew` (Gradle 8.11.1) exists but UNTRACKED — never stage/commit `gradlew`, `gradlew.bat`, `gradle/wrapper/gradle-wrapper.jar`.
- Verify: `./gradlew :sample-charts:compileDebugKotlin` BUILD SUCCESSFUL.

## Context
`sample-charts/.../ChartsSampleScreen.kt` is a scrollable `Column` of `ChartSection { }` blocks; it already has an interactive tap-tolerance section using `var ... by remember { mutableStateOf(...) }`, `Slider`, `Switch`, `Row`. `PrismLineChart`/`PrismBarChart` now accept `hiddenSeries: Set<String>` + `onLegendItemClick: ((String)->Unit)?`; `DefaultPrismChartTheme` accepts `barGrouping: BarGrouping`, `legendPosition: LegendPosition`, `showLegend`. `ChartData` supports `series: List<DataSeries>`.

---

### Task 1: Multi-series + legend interactive demo section

**Files:**
- Modify: `sample-charts/src/main/kotlin/dev/seenu/prism/sample/charts/ChartsSampleScreen.kt`

- [ ] **Step 1: Add the demo section**

Add imports: `import dev.seenu.prism.core.model.DataSeries`, `import dev.seenu.prism.ui.charts.contract.BarGrouping`, `import dev.seenu.prism.ui.charts.contract.LegendPosition`, `import dev.seenu.prism.ui.charts.theme.DefaultPrismChartTheme` (if not already imported), `import androidx.compose.material3.Button`, `import androidx.compose.material3.OutlinedButton`.

Add state near the other interactive state (after `tooltipEnabled`):

```kotlin
    val multiSeriesData = ChartData(
        label = "Regional Sales",
        series = listOf(
            DataSeries("North", listOf(DataPoint("Q1", 120.0), DataPoint("Q2", 150.0), DataPoint("Q3", 90.0), DataPoint("Q4", 170.0))),
            DataSeries("South", listOf(DataPoint("Q1", 80.0), DataPoint("Q2", 110.0), DataPoint("Q3", 140.0), DataPoint("Q4", 100.0))),
            DataSeries("East", listOf(DataPoint("Q1", 60.0), DataPoint("Q2", 70.0), DataPoint("Q3", 130.0), DataPoint("Q4", 120.0)))
        )
    )
    var grouping by remember { mutableStateOf(BarGrouping.Grouped) }
    var legendPos by remember { mutableStateOf(LegendPosition.Bottom) }
    var hidden by remember { mutableStateOf(emptySet<String>()) }
    fun toggleHidden(name: String) { hidden = if (name in hidden) hidden - name else hidden + name }
```

Add this section inside the `Column` (e.g. just before the existing "Interactive — Tap Tolerance" section):

```kotlin
        // Multi-series + Legend (interactive)
        Text("Multi-series + Legend (tap legend to toggle)", style = MaterialTheme.typography.titleLarge)
        Card(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text("Bar grouping", style = MaterialTheme.typography.bodyMedium)
                Row {
                    BarGrouping.entries.forEach { g ->
                        if (g == grouping) Button(onClick = { grouping = g }) { Text(g.name) }
                        else OutlinedButton(onClick = { grouping = g }) { Text(g.name) }
                        Spacer(Modifier.width(8.dp))
                    }
                }
                Spacer(Modifier.height(8.dp))
                Text("Legend position", style = MaterialTheme.typography.bodyMedium)
                Row {
                    LegendPosition.entries.forEach { p ->
                        if (p == legendPos) Button(onClick = { legendPos = p }) { Text(p.name) }
                        else OutlinedButton(onClick = { legendPos = p }) { Text(p.name) }
                        Spacer(Modifier.width(8.dp))
                    }
                }
                if (hidden.isNotEmpty()) Text("Hidden: ${hidden.joinToString()}", style = MaterialTheme.typography.bodySmall)
                Spacer(Modifier.height(12.dp))

                val msTheme = DefaultPrismChartTheme(
                    showLegend = true,
                    legendPosition = legendPos,
                    barGrouping = grouping
                )

                Text("Line", style = MaterialTheme.typography.labelLarge)
                Box(modifier = Modifier.fillMaxWidth().aspectRatio(16f / 9f)) {
                    PrismLineChart(
                        data = multiSeriesData,
                        theme = msTheme,
                        hiddenSeries = hidden,
                        onLegendItemClick = { toggleHidden(it) }
                    )
                }
                Spacer(Modifier.height(16.dp))
                Text("Bar (${grouping.name})", style = MaterialTheme.typography.labelLarge)
                Box(modifier = Modifier.fillMaxWidth().aspectRatio(16f / 9f)) {
                    PrismBarChart(
                        data = multiSeriesData,
                        theme = msTheme,
                        hiddenSeries = hidden,
                        onLegendItemClick = { toggleHidden(it) }
                    )
                }
            }
        }
```

(`Button`/`OutlinedButton` are Material3 — fine in `:sample-charts`. `BarGrouping.entries`/`LegendPosition.entries` are the Kotlin enum entries list.)

- [ ] **Step 2: Verify it compiles**

Run: `./gradlew :sample-charts:compileDebugKotlin`
Expected: BUILD SUCCESSFUL.

- [ ] **Step 3: Commit**

```bash
git add sample-charts/src/main/kotlin/dev/seenu/prism/sample/charts/ChartsSampleScreen.kt
git commit -m "docs(sample-charts): interactive multi-series + legend demo (grouping, position, hide)"
```

---

## Self-Review
- Demonstrates multi-series (line + bar), grouped/stacked toggle, legend-position selector, and tap-to-hide via `hiddenSeries` + `onLegendItemClick` → Component 5. ✅
- Sample-only; no library change; compile-verified. ✅
- No placeholders. Types: `BarGrouping`/`LegendPosition` enums, `hiddenSeries: Set<String>`, `onLegendItemClick: (String)->Unit` match the library APIs from Phases 2-4.
