package id.doitsh.app.core.di

import android.content.Context
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.withTransaction
import androidx.sqlite.db.SupportSQLiteDatabase
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import id.doitsh.app.core.database.DoitDatabase
import id.doitsh.app.core.database.dao.AccountDao
import id.doitsh.app.core.database.dao.BudgetAndCategoryDao
import id.doitsh.app.core.database.dao.NotificationInboxDao
import id.doitsh.app.core.database.dao.RulesDao
import id.doitsh.app.core.database.dao.TransactionDao
import id.doitsh.app.domain.parser.DefaultSeedData
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import javax.inject.Provider
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object DatabaseModule {

    @Provides
    @Singleton
    fun provideDatabase(
        @ApplicationContext context: Context,
        dbProvider: Provider<DoitDatabase>
    ): DoitDatabase {
        return Room.databaseBuilder(
            context,
            DoitDatabase::class.java,
            "doitsh_ledger.db"
        )
            .addCallback(object : RoomDatabase.Callback() {
                override fun onCreate(db: SupportSQLiteDatabase) {
                    super.onCreate(db)
                    CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
                        val database = dbProvider.get()
                        val existingSlugs = database.accountDao().getAllOnce().map { it.slug }.toSet()
                        val missingAccounts = DefaultSeedData.defaultAccounts().filter { it.slug !in existingSlugs }
                        if (missingAccounts.isNotEmpty()) {
                            database.accountDao().insertAll(missingAccounts)
                        }
                        database.budgetAndCategoryDao().insertCategories(DefaultSeedData.defaultCategories())
                        database.rulesDao().insertWhitelistedPackages(DefaultSeedData.defaultWhitelistedPackages())
                        database.rulesDao().insertMerchantRules(DefaultSeedData.defaultMerchantRules())
                    }
                }

                // Dipanggil juga setelah onCreate, jadi parser rule bawaan di-seed/diperbarui di sini saja.
                override fun onOpen(db: SupportSQLiteDatabase) {
                    super.onOpen(db)
                    CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
                        syncBuiltInParserRules(dbProvider.get())
                    }
                }
            })
            .build()
    }

    /**
     * Menyamakan parser rule bawaan dengan [DefaultSeedData] (dicocokkan via packageName + name)
     * agar perbaikan regex ikut terpasang di instalasi lama. Status isEnabled/autoApprove milik user dipertahankan.
     */
    private suspend fun syncBuiltInParserRules(database: DoitDatabase) {
        database.withTransaction {
            val rulesDao = database.rulesDao()
            val existing = rulesDao.getBuiltInParserRulesOnce()
                .associateBy { it.packageName to it.name }
            val merged = DefaultSeedData.defaultParserRules().map { def ->
                val current = existing[def.packageName to def.name]
                if (current == null) {
                    def
                } else {
                    def.copy(
                        id = current.id,
                        isEnabled = current.isEnabled,
                        autoApprove = current.autoApprove
                    )
                }
            }
            rulesDao.insertParserRules(merged)
        }
    }

    @Provides fun provideAccountDao(db: DoitDatabase): AccountDao = db.accountDao()
    @Provides fun provideTransactionDao(db: DoitDatabase): TransactionDao = db.transactionDao()
    @Provides fun provideBudgetAndCategoryDao(db: DoitDatabase): BudgetAndCategoryDao = db.budgetAndCategoryDao()
    @Provides fun provideRulesDao(db: DoitDatabase): RulesDao = db.rulesDao()
    @Provides fun provideNotificationInboxDao(db: DoitDatabase): NotificationInboxDao = db.notificationInboxDao()
}
