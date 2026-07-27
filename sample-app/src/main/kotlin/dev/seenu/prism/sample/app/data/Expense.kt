package dev.seenu.prism.sample.app.data

import androidx.room.Entity
import androidx.room.PrimaryKey
import dev.seenu.prism.core.annotations.PrismColumn
import dev.seenu.prism.core.annotations.PrismColumnType
import dev.seenu.prism.core.annotations.PrismEntity

/**
 * Sample expense entity demonstrating @PrismEntity annotation usage.
 */
@PrismEntity(displayName = "Expenses")
@Entity(tableName = "expenses")
data class Expense(
    @PrimaryKey(autoGenerate = true)
    @PrismColumn(displayName = "ID")
    val id: Long = 0,

    @PrismColumn(displayName = "Category")
    val category: String,

    @PrismColumn(displayName = "Amount", type = PrismColumnType.NUMBER)
    val amount: Double,

    @PrismColumn(displayName = "Description")
    val description: String,

    @PrismColumn(displayName = "Date", type = PrismColumnType.DATE)
    val date: Long,

    @PrismColumn(displayName = "Payment Method")
    val paymentMethod: String
)
