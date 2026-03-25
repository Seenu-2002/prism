# Prism — Agent Entry Point

Prism is an open-source Android library that gives any Room-based app in-app analytics and dashboards with zero backend dependency. Contract-first architecture enables multiple database backends and maintains strict separation of concerns across layers.

## Module Map

| Module | Artifact | Purpose |
|---|---|---|
| `:core` | `prism-core` | Pure Kotlin contracts, annotations, models, sealed results. Zero Android imports. |
| `:core:processor` | `prism-core-processor` | KSP annotation processor generating schema metadata from @PrismEntity. |
| `:db-room` | `prism-db-room` | Room implementation of core contracts. Reads host DB, manages internal config DB. |
| `:ui-charts` | `prism-ui-charts` | Stateless Compose Canvas chart composables (Line, Bar, Pie). No Material3. |
| `:ui` | `prism-ui` | Full dashboard, chart creator, and detail screens. Material3. ViewModels. |
| `:llm` | `prism-llm` | STUB — future natural language → ChartConfig generation. |
| `:sample-app` | — | Full demo app with Room DB, dashboard, and all features. |
| `:sample-charts` | — | Isolated chart component testing app. |

## Routing Table

| Task | Read |
|---|---|
| Understand architecture & dependency rules | `docs/architecture.md` |
| Add a new chart type | `docs/adding-chart-type.md` |
| Add a new DB backend (e.g. SQLDelight) | `docs/adding-db-backend.md` |
| Public API standards & naming | `docs/api-design-rules.md` |
| Writing tests for any module | `docs/testing-guidelines.md` |
| Releasing / publishing | `docs/versioning-publishing.md` |
| Working on a specific module | `<module>/CLAUDE.md` |

## Non-Negotiable Rules

1. **SRP everywhere** — every module, class, function has one reason to change.
2. **Data flows upward from source of truth** — `:db-room` is source of truth, data flows up through `:core` contracts.
3. **No upward dependencies** — `:core` knows nothing about `:db-room` or `:ui`. Dependency graph is strictly downward.
4. **Android-first, KMP-ready core** — `:core` has zero Android imports.
5. **Contract-first** — all cross-module interaction via interfaces in `:core`.
6. **KDoc on every public API** — no exceptions.
7. **Coroutines + Flow everywhere** — no blocking calls, no callbacks.
8. **Sealed results for errors** — all fallible ops return `PrismResult<T>`, never throw across boundaries.

## Key Interfaces (in `:core`)

- `AnalyticsDataSource` — query host DB for chart data
- `ChartConfigStore` — persist/retrieve saved chart configs
- `SchemaProvider` — runtime table/column discovery
- `PrismResult<T>` — sealed success/error wrapper
- `ChartConfig` — serializable chart definition (connects UI ↔ data)
- `ChartData` — immutable query result with axes and points
- `ChartTheme` — color/font/dimension configuration for rendering

## Key Entry Points

- `Prism.init(database: RoomDatabase)` — initialize with Room (extension in `:db-room`)
- `Prism.initSqlDelight(database)` — initialize with SQLDelight (extension in custom backend)
- `PrismDashboardScreen()` — drop-in dashboard composable (`:ui`)
- `PrismChartCreatorScreen()` — chart builder composable (`:ui`)
- `PrismLineChart()` / `PrismBarChart()` / `PrismPieChart()` — individual charts (`:ui-charts`)

## Group ID & Versioning

- **Group:** `dev.seenu.prism`
- **Artifacts:** `prism-core`, `prism-core-processor`, `prism-db-room`, `prism-ui-charts`, `prism-ui`, `prism-llm`
- **Single version:** `gradle/libs.versions.toml` under `prism-version`
- **Semantic versioning:** MAJOR.MINOR.PATCH (see `docs/versioning-publishing.md`)
- **Maven Central:** https://mvnrepository.com/artifact/dev.seenu.prism

## Layer Architecture

```
┌─────────────────────────────────┐
│  :ui (Dashboard, Creator, Detail)
│  Material3 • ViewModels • State │
└──────────────┬──────────────────┘
               │
      ┌────────┴────────┐
      │                 │
┌─────▼─────┐    ┌──────▼────────┐
│ :ui-charts│    │ :db-room      │
│ Stateless │    │ Room Query    │
│ Composables   │ Config Store  │
└─────┬─────┘    └──────┬────────┘
      │                 │
      └────────┬────────┘
               │
         ┌─────▼─────┐
         │  :core    │
         │Contracts &│
         │  Models   │
         └───────────┘
```

Data flows **upward from source of truth** (`:db-room` reading host DB) through contracts to stateless rendering.
