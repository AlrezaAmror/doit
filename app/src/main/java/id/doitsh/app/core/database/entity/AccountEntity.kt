package id.doitsh.app.core.database.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

enum class AccountType {
    CASH,
    BANK,
    EWALLET
}

@Entity(tableName = "accounts")
data class AccountEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val slug: String,            // e.g. "bca", "gopay", "cash"
    val name: String,            // e.g. "BCA Tahapan", "GoPay", "Tunai"
    val type: AccountType,
    val balanceIdr: Long,        // nominal bulat dalam Rupiah
    val linkedPackageName: String? = null,
    val updatedAtEpochMs: Long = System.currentTimeMillis()
)
