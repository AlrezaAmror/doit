package id.doitsh.app.core.database.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "categories")
data class CategoryEntity(
    @PrimaryKey val slug: String,    // e.g. "food", "transport", "bills", "shopping", "income"
    val displayName: String,
    val isDefault: Boolean = false
)

@Entity(
    tableName = "budgets",
    primaryKeys = ["categorySlug", "yearMonth"]
)
data class BudgetEntity(
    val categorySlug: String,
    val yearMonth: String,           // Format "YYYY-MM", contoh: "2026-12"
    val limitIdr: Long,
    val alerted80: Boolean = false,
    val alerted100: Boolean = false
)
