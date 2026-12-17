package id.doitsh.app.core.database.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

enum class TransactionType {
    EXPENSE,
    INCOME
}

enum class TransactionSource {
    MANUAL,
    CLI,
    NOTIFICATION
}

@Entity(
    tableName = "transactions",
    foreignKeys = [
        ForeignKey(
            entity = AccountEntity::class,
            parentColumns = ["id"],
            childColumns = ["accountId"],
            onDelete = ForeignKey.RESTRICT
        )
    ],
    indices = [
        Index(value = ["accountId"]),
        Index(value = ["categorySlug"]),
        Index(value = ["timestampEpochMs"])
    ]
)
data class TransactionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val accountId: Long,
    val type: TransactionType,
    val amountIdr: Long,
    val merchantOrNote: String,
    val categorySlug: String,
    val tagsCsv: String = "",
    val source: TransactionSource,
    val sourcePackage: String? = null,
    val timestampEpochMs: Long = System.currentTimeMillis()
)
