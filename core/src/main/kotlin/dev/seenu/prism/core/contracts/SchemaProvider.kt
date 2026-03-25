package dev.seenu.prism.core.contracts

import dev.seenu.prism.core.model.TableSchema
import dev.seenu.prism.core.result.PrismResult

/**
 * Contract for runtime schema discovery.
 *
 * The [SchemaProvider] discovers which tables and columns are available
 * in the host application's database at runtime. This powers the chart
 * creation UI by telling Prism what data is available to visualize.
 *
 * Implementations typically use database introspection (e.g., PRAGMA table_info
 * for SQLite/Room) combined with annotation metadata to build the schema.
 *
 * @see dev.seenu.prism.db.room.RoomSchemaProvider for the Room implementation
 */
interface SchemaProvider {

    /**
     * Discovers and returns schemas for all Prism-registered tables.
     *
     * @return A [PrismResult] containing the list of discovered [TableSchema] entries
     *   on success, or a [PrismResult.Error] if discovery fails.
     */
    suspend fun discoverSchema(): PrismResult<List<TableSchema>>
}
