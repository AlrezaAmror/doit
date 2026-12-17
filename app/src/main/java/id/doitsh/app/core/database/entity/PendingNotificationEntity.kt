package id.doitsh.app.core.database.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

enum class PendingStatus {
    PENDING,
    APPROVED,
    REJECTED
}

@Entity(
    tableName = "pending_notifications",
    indices = [
        Index(value = ["dedupHash"], unique = true),
        Index(value = ["status"]),
        Index(value = ["receivedAtEpochMs"])
    ]
)
data class PendingNotificationEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val packageName: String,
    val appLabel: String,
    val rawTitle: String,
    val rawText: String,                 // Dihapus/redacted otomatis setelah > retentionDays (maks 7 hari)
    val dedupHash: String,               // SHA-256(package + normalizedText + 2minBucket)
    val parsedType: TransactionType,
    val parsedAmountIdr: Long,
    val parsedMerchant: String,
    val parsedBalanceIdr: Long? = null,
    val suggestedCategorySlug: String,
    val suggestedAccountSlug: String,
    val matchedRuleId: Long,
    val status: PendingStatus = PendingStatus.PENDING,
    val receivedAtEpochMs: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "unparsed_logs",
    indices = [Index(value = ["receivedAtEpochMs"])]
)
data class UnparsedLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val packageName: String,
    val rawTitle: String,
    val rawText: String,
    val reason: String,
    val receivedAtEpochMs: Long = System.currentTimeMillis()
)
