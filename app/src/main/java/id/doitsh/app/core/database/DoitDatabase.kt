package id.doitsh.app.core.database

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import id.doitsh.app.core.database.dao.AccountDao
import id.doitsh.app.core.database.dao.BudgetAndCategoryDao
import id.doitsh.app.core.database.dao.NotificationInboxDao
import id.doitsh.app.core.database.dao.RulesDao
import id.doitsh.app.core.database.dao.TransactionDao
import id.doitsh.app.core.database.entity.AccountEntity
import id.doitsh.app.core.database.entity.BudgetEntity
import id.doitsh.app.core.database.entity.CategoryEntity
import id.doitsh.app.core.database.entity.MerchantCategoryRuleEntity
import id.doitsh.app.core.database.entity.ParserRuleEntity
import id.doitsh.app.core.database.entity.PendingNotificationEntity
import id.doitsh.app.core.database.entity.TransactionEntity
import id.doitsh.app.core.database.entity.UnparsedLogEntity
import id.doitsh.app.core.database.entity.WhitelistedPackageEntity

@Database(
    entities = [
        AccountEntity::class,
        TransactionEntity::class,
        CategoryEntity::class,
        BudgetEntity::class,
        ParserRuleEntity::class,
        MerchantCategoryRuleEntity::class,
        PendingNotificationEntity::class,
        UnparsedLogEntity::class,
        WhitelistedPackageEntity::class
    ],
    version = 1,
    exportSchema = true
)
@TypeConverters(Converters::class)
abstract class DoitDatabase : RoomDatabase() {
    abstract fun accountDao(): AccountDao
    abstract fun transactionDao(): TransactionDao
    abstract fun budgetAndCategoryDao(): BudgetAndCategoryDao
    abstract fun rulesDao(): RulesDao
    abstract fun notificationInboxDao(): NotificationInboxDao
}
