package dev.seenu.prism.core.query

import kotlinx.serialization.json.Json

/**
 * Shared JSON configuration for serializing and deserializing [FilterExpression]
 * trees (and any model containing them, such as `ChartConfig`).
 *
 * Using a single, shared [json] instance guarantees a stable polymorphic
 * discriminator (`"type"`, with values `"rule"` and `"group"`) across every
 * module that reads or writes persisted filter trees, so `:db-room` and `:ui`
 * never need to re-derive their own (de)serialization rules.
 */
object FilterTreeJson {

    /**
     * The shared [Json] instance for (de)serializing [FilterExpression] trees.
     *
     * - `classDiscriminator = "type"` — stable discriminator key for the
     *   polymorphic [FilterExpression] hierarchy (`"rule"` for [Filter],
     *   `"group"` for [FilterGroup]).
     * - `ignoreUnknownKeys = true` — tolerates additive, forward-compatible
     *   schema changes in persisted payloads.
     * - `encodeDefaults = true` — ensures default property values are
     *   persisted explicitly, keeping stored payloads self-describing.
     */
    val json: Json = Json {
        classDiscriminator = "type"
        ignoreUnknownKeys = true
        encodeDefaults = true
    }
}
