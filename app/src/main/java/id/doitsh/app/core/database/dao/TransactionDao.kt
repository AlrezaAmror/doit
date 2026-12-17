package id.doitsh.app.core.database.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import id.doitsh.app.core.database.entity.TransactionEntity
import id.doitsh.app.core.database.entity.TransactionType
import kotlinx.coroutines.flow.Flow

data class CategorySpendingRow(
    val categorySlug: String,
    val totalIdr: Long
)

@Dao
interface TransactionDao {
    @Query("SELECT * FROM transactions ORDER BY timestampEpochMs DESC, id DESC")
    fun observeAll(): Flow<List<TransactionEntity>>

    @Query("SELECT * FROM transactions ORDER BY timestampEpochMs DESC, id DESC LIMIT :limit")
    fun observeRecent(limit: Int): Flow<List<TransactionEntity>>

    @Query(
        """
        SELECT * FROM transactions 
        WHERE timestampEpochMs BETWEEN :startMs AND :endMs
        ORDER BY timestampEpochMs DESC, id DESC
        """
    )
    fun observeBetween(startMs: Long, endMs: Long): Flow<List<TransactionEntity>>

    @Query("SELECT * FROM transactions ORDER BY timestampEpochMs DESC, id DESC")
    suspend fun getAllOnce(): List<TransactionEntity>

    @Query("SELECT * FROM transactions WHERE id = :id LIMIT 1")
    suspend fun findById(id: Long): TransactionEntity?

    @Query(
        """
        SELECT categorySlug, COALESCE(SUM(amountIdr), 0) AS totalIdr
        FROM transactions
        WHERE type = :type AND timestampEpochMs BETWEEN :startMs AND :endMs
        GROUP BY categorySlug
        ORDER BY totalIdr DESC
        """
    )
    fun observeCategoryTotals(
        type: TransactionType,
        startMs: Long,
        endMs: Long
    ): Flow<List<CategorySpendingRow>>

    @Query(
        """
        SELECT COALESCE(SUM(amountIdr), 0)
        FROM transactions
        WHERE type = :type AND categorySlug = :categorySlug AND timestampEpochMs BETWEEN :startMs AND :endMs
        """
    )
    suspend fun getCategoryTotalBetween(
        type: TransactionType,
        categorySlug: String,
        startMs: Long,
        endMs: Long
    ): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(tx: TransactionEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(txs: List<TransactionEntity>)

    @Update
    suspend fun update(tx: TransactionEntity)

    @Query("DELETE FROM transactions WHERE id = :id")
    suspend fun deleteById(id: Long): Int

    @Query("DELETE FROM transactions")
    suspend fun deleteAll()
}
