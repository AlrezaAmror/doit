package id.doitsh.app.core.database.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import id.doitsh.app.core.database.entity.AccountEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface AccountDao {
    @Query("SELECT * FROM accounts ORDER BY id ASC")
    fun observeAll(): Flow<List<AccountEntity>>

    @Query("SELECT * FROM accounts ORDER BY id ASC")
    suspend fun getAllOnce(): List<AccountEntity>

    @Query("SELECT * FROM accounts WHERE slug = :slug LIMIT 1")
    suspend fun findBySlug(slug: String): AccountEntity?

    @Query("SELECT * FROM accounts WHERE id = :id LIMIT 1")
    suspend fun findById(id: Long): AccountEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(accounts: List<AccountEntity>)

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(account: AccountEntity): Long

    @Update
    suspend fun update(account: AccountEntity)

    @Query("UPDATE accounts SET balanceIdr = balanceIdr + :deltaIdr, updatedAtEpochMs = :updatedAt WHERE id = :accountId")
    suspend fun adjustBalance(accountId: Long, deltaIdr: Long, updatedAt: Long = System.currentTimeMillis())

    @Query("UPDATE accounts SET balanceIdr = :newBalanceIdr, updatedAtEpochMs = :updatedAt WHERE id = :accountId")
    suspend fun setExactBalance(accountId: Long, newBalanceIdr: Long, updatedAt: Long = System.currentTimeMillis())

    @Query("UPDATE accounts SET balanceIdr = 0, updatedAtEpochMs = :updatedAt")
    suspend fun resetAllBalances(updatedAt: Long = System.currentTimeMillis())
}
