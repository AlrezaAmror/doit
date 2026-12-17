package id.doitsh.app.core.database.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "parser_rules")
data class ParserRuleEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val name: String,                    // e.g. "BCA Mobile - QRIS / Transfer Keluar"
    val packageName: String,             // e.g. "com.bca"
    val defaultAccountSlug: String,      // e.g. "bca"
    val transactionType: TransactionType,
    val titleFilterRegex: String? = null,
    val bodyRegex: String,               // Wajib memiliki named/indexed group atau konfigurasi group
    val amountGroupIndex: Int = 1,
    val merchantGroupIndex: Int? = 2,
    val balanceGroupIndex: Int? = null,
    val priority: Int = 10,
    val isEnabled: Boolean = true,
    val autoApprove: Boolean = false,    // Auto-approve langsung ke ledger tanpa review
    val isBuiltIn: Boolean = false
)

@Entity(tableName = "merchant_category_rules")
data class MerchantCategoryRuleEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val keyword: String,                 // case-insensitive substring, e.g. "gojek", "pln", "indomaret"
    val categorySlug: String,
    val priority: Int = 10
)
