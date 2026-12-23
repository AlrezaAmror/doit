package id.doitsh.app.core.database.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import id.doitsh.app.core.database.entity.PendingNotificationEntity
import id.doitsh.app.core.database.entity.PendingStatus
import id.doitsh.app.core.database.entity.UnparsedLogEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface NotificationInboxDao {
    @Query("SELECT * FROM pending_notifications WHERE status = 'PENDING' ORDER BY receivedAtEpochMs DESC")
    fun observePending(): Flow<List<PendingNotificationEntity>>

    @Query("SELECT COUNT(*) FROM pending_notifications WHERE status = 'PENDING'")
    fun observePendingCount(): Flow<Int>

    @Query("SELECT COUNT(*) FROM pending_notifications WHERE status = 'PENDING'")
    suspend fun getPendingCountOnce(): Int

    @Query("SELECT * FROM pending_notifications WHERE id = :id LIMIT 1")
    suspend fun findPendingById(id: Long): PendingNotificationEntity?

    @Query("SELECT EXISTS(SELECT 1 FROM pending_notifications WHERE dedupHash = :hash)")
    suspend fun existsByDedupHash(hash: String): Boolean

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertPending(entity: PendingNotificationEntity): Long

    @Update
    suspend fun updatePending(entity: PendingNotificationEntity)

    @Query("UPDATE pending_notifications SET status = :status WHERE id = :id")
    suspend fun updateStatus(id: Long, status: PendingStatus)

    @Query("UPDATE pending_notifications SET status = :newStatus WHERE id = :id AND status = :expectedStatus")
    suspend fun updateStatusIfMatch(
        id: Long,
        expectedStatus: PendingStatus,
        newStatus: PendingStatus
    ): Int

    // Privasi: hapus teks mentah notifikasi yang lebih tua dari batas retensi (maks 7 hari)
    @Query(
        """
        UPDATE pending_notifications 
        SET rawTitle = '[redacted]', rawText = '[redacted by retention policy]'
        WHERE receivedAtEpochMs < :cutoffEpochMs AND rawText != '[redacted by retention policy]'
        """
    )
    suspend fun redactOldRawTexts(cutoffEpochMs: Long)

    @Query("DELETE FROM pending_notifications WHERE status != 'PENDING' AND receivedAtEpochMs < :cutoffEpochMs")
    suspend fun purgeOldResolved(cutoffEpochMs: Long)

    // Unparsed logs
    @Query("SELECT * FROM unparsed_logs ORDER BY receivedAtEpochMs DESC LIMIT 100")
    fun observeUnparsedLogs(): Flow<List<UnparsedLogEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertUnparsedLog(log: UnparsedLogEntity): Long

    @Query("DELETE FROM unparsed_logs WHERE id = :id")
    suspend fun deleteUnparsedLog(id: Long)

    @Query("DELETE FROM unparsed_logs WHERE receivedAtEpochMs < :cutoffEpochMs")
    suspend fun purgeOldUnparsedLogs(cutoffEpochMs: Long)

    @Query("DELETE FROM pending_notifications")
    suspend fun deleteAllPending()

    @Query("DELETE FROM unparsed_logs")
    suspend fun deleteAllUnparsedLogs()
}
