package dev.seenu.prism.db.room.internal

import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * Internal Room entity for persisting serialized chart configurations.
 *
 * This entity lives in Prism's own internal database, NOT in the host
 * application's database.
 */
@Entity(tableName = "prism_chart_configs")
internal data class ChartConfigEntity(
    @PrimaryKey
    val id: String,
    val configJson: String,
    val updatedAt: Long
)
