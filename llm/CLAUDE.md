# :llm — Natural Language Chart Generation (STUB)

## Single Responsibility

Future module for generating chart configurations from natural language prompts. Currently a stub with only a README describing the intended architecture.

## Status

**STUB** — Not yet implemented. Intended for future releases after core analytics and dashboard features are stable.

## Dependencies

- `:core` (for `ChartConfig`, `PrismResult` models)
- (Future) LLM API client library (e.g., OpenAI SDK, Anthropic SDK)
- (Future) JSON schema validation for generated configs

## Dependents

- Will be optional dependency of `:ui` (for "Ask AI" feature in chart creator)

## Intended Purpose

Allow users to describe charts in natural language:

```
User: "Show me monthly sales trends for the last year"
LLM: Generates ChartConfig(
    tableName = "sales",
    xColumn = "month",
    yColumn = "revenue",
    chartType = ChartType.LINE,
    aggregation = Aggregation.SUM,
    // ...
)
```

## Future Interface (Planned)

```kotlin
/**
 * Generates a chart configuration from a natural language prompt.
 *
 * @param prompt Natural language description of desired chart
 * @param schemaContext Available tables/columns for disambiguation
 * @return PrismResult<ChartConfig> containing generated config or error
 */
interface LlmProvider {
    suspend fun generateChartConfig(
        prompt: String,
        schemaContext: List<TableSchema>
    ): PrismResult<ChartConfig>
}
```

## What's Currently in This Module

- `README.md` — High-level architecture and use cases
- No implementation code

## What MUST NOT be in This Module (Until Implementation)

- No real LLM integration (save for future)
- No API key handling
- No network requests
- No implementation of `LlmProvider` interface yet

## Future Implementation Notes

When implementing this module:

1. **Do NOT expose API keys** — Use app context or secure configuration
2. **Cache generated configs** — Don't re-query LLM for same prompt
3. **Validate generated configs** — Ensure all required fields are present
4. **Handle ambiguity gracefully** — Suggest clarifications if prompt is ambiguous
5. **Support multiple LLM providers** — Abstract the API behind `LlmProvider`
6. **Add timeout/limits** — Prevent hanging on slow LLM responses

## Integration with `:ui`

When ready, the chart creator screen will have an optional "AI" button:

```kotlin
// In PrismChartCreatorScreen (future)
Column {
    if (Prism.llmProvider != null) {
        Button(onClick = { showAiPromptDialog = true }) {
            Text("Ask AI")
        }
    }
    // ... rest of manual chart creation
}

if (showAiPromptDialog) {
    AiPromptDialog(
        onGenerate = { prompt ->
            val result = Prism.llmProvider!!.generateChartConfig(
                prompt = prompt,
                schemaContext = allTables
            )
            // Apply generated config
        },
        onDismiss = { showAiPromptDialog = false }
    )
}
```

## Testing Strategy (For Future Implementation)

```kotlin
@Test
fun `generateChartConfig parses simple request`() = runTest {
    val provider = MockLlmProvider()  // Mock for testing

    val result = provider.generateChartConfig(
        prompt = "Show me total sales by month",
        schemaContext = listOf(salesTableSchema)
    )

    result.shouldBeInstanceOf<PrismResult.Success>()
    result.data.chartType shouldBe ChartType.BAR
    result.data.xColumn shouldBe "month"
    result.data.yColumn shouldBe "sales"
}
```

## Code Organization (Stub)

```
llm/
├── CLAUDE.md (this file)
├── README.md
└── build.gradle.kts (not published)
```

Once implemented:

```
llm/
├── CLAUDE.md
├── README.md
├── build.gradle.kts
└── src/
    ├── main/kotlin/dev/seenu/prism/llm/
    │   ├── LlmProvider.kt              # Interface (will be in :core)
    │   ├── OpenAiChartGenerator.kt     # OpenAI implementation
    │   ├── AnthropicChartGenerator.kt  # Anthropic implementation
    │   ├── config/
    │   │   ├── LlmConfig.kt            # Config model
    │   │   └── LlmKeyProvider.kt       # Secure key handling
    │   ├── validation/
    │   │   └── GeneratedConfigValidator.kt
    │   └── cache/
    │       └── LlmResponseCache.kt     # Cache to avoid re-queries
    └── test/kotlin/dev/seenu/prism/llm/
        ├── OpenAiChartGeneratorTest.kt
        └── ConfigValidatorTest.kt
```

## Why It's a Stub

1. **Not core functionality** — Analytics and dashboards work without LLM
2. **Requires external service** — Adds infrastructure dependency (LLM API)
3. **Security considerations** — API key management, prompt injection risks
4. **Cost implications** — LLM API calls have usage costs
5. **User preference** — Some users prefer explicit chart creation

It will be added as an **optional feature** after the core library is stable.

## Links

- Architecture: `docs/architecture.md`
- Root CLAUDE.md: `../CLAUDE.md`
- See also: `README.md` in this directory for detailed use case descriptions
