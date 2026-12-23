package id.doitsh.app.core.database.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import id.doitsh.app.core.database.entity.BudgetEntity
import id.doitsh.app.core.database.entity.CategoryEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface BudgetAndCategoryDao {
    @Query("SELECT * FROM categories ORDER BY slug ASC")
    fun observeCategories(): Flow<List<CategoryEntity>>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertCategories(categories: List<CategoryEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertCategory(category: CategoryEntity)

    @Query("SELECT * FROM budgets WHERE yearMonth = :yearMonth ORDER BY categorySlug ASC")
    fun observeBudgetsForMonth(yearMonth: String): Flow<List<BudgetEntity>>

    @Query("SELECT * FROM budgets WHERE yearMonth = :yearMonth ORDER BY categorySlug ASC")
    suspend fun getBudgetsForMonthOnce(yearMonth: String): List<BudgetEntity>

    @Query("SELECT * FROM budgets WHERE categorySlug = :categorySlug AND yearMonth = :yearMonth LIMIT 1")
    suspend fun getBudget(categorySlug: String, yearMonth: String): BudgetEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertBudget(budget: BudgetEntity)

    @Query("DELETE FROM budgets WHERE categorySlug = :categorySlug AND yearMonth = :yearMonth")
    suspend fun deleteBudget(categorySlug: String, yearMonth: String)

    @Query("DELETE FROM budgets")
    suspend fun deleteAllBudgets()
}
