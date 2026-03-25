# Prism LLM Module — Intent Document

> **Status: STUB — Not yet implemented**

## Purpose

The `:llm` module will provide natural language to chart generation capabilities
for Prism. Users will be able to describe a chart in plain English (e.g.,
"Show me monthly expenses by category as a bar chart") and Prism will generate
the appropriate `ChartConfig` automatically.

## Architecture Direction

### Provider-Agnostic Design

The module will define an `LlmProvider` interface in `:core` (following the
contract-first principle) that abstracts over different LLM backends:

```kotlin
interface LlmProvider {
    suspend fun generateChartConfig(
        prompt: String,
        availableSchemas: List<TableSchema>
    ): PrismResult<ChartConfig>
}
```

### API Key Management

- **Developer-provided**: The app developer embeds their API key
- **User-provided**: The app surfaces a settings UI where end-users enter their own key
- Both patterns will be supported from the start

### How It Works

1. User enters a natural language description
2. Prism sends the available `TableSchema` list as tool definitions to the LLM
3. The LLM returns a structured `ChartConfig` (leveraging JSON serialization)
4. The `ChartConfig` is validated and rendered using existing chart composables

### Why ChartConfig Must Be Fully Serializable

The `ChartConfig` model in `:core` is designed to be fully serializable via
`kotlinx.serialization`. This is specifically to support LLM integration — the
LLM needs to output a structured JSON object that maps directly to `ChartConfig`.

### Planned Implementations

- **OpenAI** (GPT-4, GPT-3.5 Turbo) via OpenAI API
- **Anthropic** (Claude) via Messages API
- **Google** (Gemini) via Generative AI SDK
- **Local** (GGUF models via llama.cpp) for fully offline usage

### Dependencies

The `:llm` module will depend on:
- `:core` (for contracts, models, and `ChartConfig`)
- HTTP client (likely Ktor for KMP compatibility)
- `kotlinx-serialization-json` (for API request/response handling)

It will NOT depend on `:db-room`, `:ui-charts`, or `:ui`.

## Timeline

This module is planned for post-MVP development. The current focus is on
building a solid foundation with manual chart creation before adding
AI-assisted generation.
