package dev.seenu.prism.core.annotations

/**
 * Marks a Room entity as available for Prism analytics.
 *
 * Only entities annotated with [PrismEntity] are discoverable by the Prism library.
 * When applied, the entity's table becomes available for chart creation, querying,
 * and dashboard display within the Prism analytics UI.
 *
 * @property displayName Optional human-readable name for this entity. If empty,
 *   the class name is used with camelCase-to-title conversion applied automatically.
 *
 * @sample dev.seenu.prism.core.annotations.PrismEntitySample
 */
@Target(AnnotationTarget.CLASS)
@Retention(AnnotationRetention.RUNTIME)
annotation class PrismEntity(
    val displayName: String = ""
)
