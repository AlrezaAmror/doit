package id.doitsh.app.data.repository

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import androidx.core.app.NotificationCompat
import androidx.room.withTransaction
import dagger.hilt.android.qualifiers.ApplicationContext
import id.doitsh.app.core.database.DoitDatabase
import id.doitsh.app.core.database.entity.AccountEntity
import id.doitsh.app.core.database.entity.AccountType
import id.doitsh.app.core.database.entity.BudgetEntity
import id.doitsh.app.core.database.entity.PendingNotificationEntity
import id.doitsh.app.core.database.entity.PendingStatus
import id.doitsh.app.core.database.entity.TransactionEntity
import id.doitsh.app.core.database.entity.TransactionSource
import id.doitsh.app.core.database.entity.TransactionType
import id.doitsh.app.core.util.CurrencyFormatter
import id.doitsh.app.core.util.DateTimeUtil
import kotlinx.coroutines.flow.Flow
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class LedgerRepository @Inject constructor(
    @ApplicationContext private val context: Context,
    private val db: DoitDatabase
) {
    private val accountDao = db.accountDao()
    private val transactionDao = db.transactionDao()
    private val budgetDao = db.budgetAndCategoryDao()
    private val inboxDao = db.notificationInboxDao()

    fun observeAccounts(): Flow<List<AccountEntity>> = accountDao.observeAll()
    fun observeAllTransactions(): Flow<List<TransactionEntity>> = transactionDao.observeAll()
    fun observeRecentTransactions(limit: Int = 8): Flow<List<TransactionEntity>> = transactionDao.observeRecent(limit)
    fun observeCategories() = budgetDao.observeCategories()
    fun observeBudgetsForMonth(yearMonth: String = DateTimeUtil.currentYearMonth()) =
        budgetDao.observeBudgetsForMonth(yearMonth)

    fun observePendingNotifications() = inboxDao.observePending()
    fun observePendingCount() = inboxDao.observePendingCount()
    fun observeUnparsedLogs() = inboxDao.observeUnparsedLogs()

    suspend fun getAccountsOnce(): List<AccountEntity> = accountDao.getAllOnce()
    suspend fun getAllTransactionsOnce(): List<TransactionEntity> = transactionDao.getAllOnce()
    suspend fun getBudgetsForMonthOnce(yearMonth: String = DateTimeUtil.currentYearMonth()): List<BudgetEntity> =
        budgetDao.getBudgetsForMonthOnce(yearMonth)
    suspend fun getPendingCountOnce(): Int = inboxDao.getPendingCountOnce()

    suspend fun recordTransaction(
        accountSlug: String,
        type: TransactionType,
        amountIdr: Long,
        merchantOrNote: String,
        categorySlug: String,
        tagsCsv: String = "",
        source: TransactionSource,
        sourcePackage: String? = null,
        exactBalanceOverrideIdr: Long? = null,
        timestampEpochMs: Long = System.currentTimeMillis()
    ): Long {
        var insertedId = 0L
        db.withTransaction {
            insertedId = insertTransactionAndUpdateBalance(
                accountSlug = accountSlug,
                type = type,
                amountIdr = amountIdr,
                merchantOrNote = merchantOrNote,
                categorySlug = categorySlug,
                tagsCsv = tagsCsv,
                source = source,
                sourcePackage = sourcePackage,
                exactBalanceOverrideIdr = exactBalanceOverrideIdr,
                timestampEpochMs = timestampEpochMs
            )
        }

        if (type == TransactionType.EXPENSE) {
            checkBudgetThreshold(categorySlug)
        }
        return insertedId
    }

    private suspend fun insertTransactionAndUpdateBalance(
        accountSlug: String,
        type: TransactionType,
        amountIdr: Long,
        merchantOrNote: String,
        categorySlug: String,
        tagsCsv: String,
        source: TransactionSource,
        sourcePackage: String?,
        exactBalanceOverrideIdr: Long?,
        timestampEpochMs: Long
    ): Long {
        val account = accountDao.findBySlug(accountSlug)
            ?: accountDao.findBySlug("cash")
            ?: accountDao.getAllOnce().firstOrNull()
            ?: run {
                val fallback = AccountEntity(
                    slug = "cash",
                    name = "Dompet Tunai",
                    type = AccountType.CASH,
                    balanceIdr = 0L
                )
                val newId = accountDao.insert(fallback)
                fallback.copy(id = newId)
            }

        val insertedId = transactionDao.insert(
            TransactionEntity(
                accountId = account.id,
                type = type,
                amountIdr = amountIdr,
                merchantOrNote = merchantOrNote,
                categorySlug = categorySlug,
                tagsCsv = tagsCsv,
                source = source,
                sourcePackage = sourcePackage,
                timestampEpochMs = timestampEpochMs
            )
        )

        if (exactBalanceOverrideIdr != null) {
            accountDao.setExactBalance(account.id, exactBalanceOverrideIdr, timestampEpochMs)
        } else {
            val delta = if (type == TransactionType.INCOME) amountIdr else -amountIdr
            accountDao.adjustBalance(account.id, delta, timestampEpochMs)
        }
        return insertedId
    }

    suspend fun deleteTransaction(transactionId: Long): Boolean {
        var removed = false
        db.withTransaction {
            val tx = transactionDao.findById(transactionId) ?: return@withTransaction
            val count = transactionDao.deleteById(transactionId)
            if (count > 0) {
                val reverseDelta = if (tx.type == TransactionType.INCOME) -tx.amountIdr else tx.amountIdr
                accountDao.adjustBalance(tx.accountId, reverseDelta)
                removed = true
            }
        }
        return removed
    }

    suspend fun approvePendingNotification(
        pending: PendingNotificationEntity,
        editedAmountIdr: Long = pending.parsedAmountIdr,
        editedCategorySlug: String = pending.suggestedCategorySlug,
        editedAccountSlug: String = pending.suggestedAccountSlug,
        editedMerchant: String = pending.parsedMerchant
    ) {
        var approved = false
        db.withTransaction {
            val updatedRows = inboxDao.updateStatusIfMatch(
                id = pending.id,
                expectedStatus = PendingStatus.PENDING,
                newStatus = PendingStatus.APPROVED
            )
            if (updatedRows == 0) return@withTransaction

            insertTransactionAndUpdateBalance(
                accountSlug = editedAccountSlug,
                type = pending.parsedType,
                amountIdr = editedAmountIdr,
                merchantOrNote = editedMerchant,
                categorySlug = editedCategorySlug,
                tagsCsv = "",
                source = TransactionSource.NOTIFICATION,
                sourcePackage = pending.packageName,
                exactBalanceOverrideIdr = pending.parsedBalanceIdr,
                timestampEpochMs = pending.receivedAtEpochMs
            )
            approved = true
        }
        if (approved && pending.parsedType == TransactionType.EXPENSE) {
            checkBudgetThreshold(editedCategorySlug)
        }
    }

    suspend fun rejectPendingNotification(pendingId: Long) {
        inboxDao.updateStatus(pendingId, PendingStatus.REJECTED)
    }

    suspend fun setMonthlyBudget(categorySlug: String, limitIdr: Long, yearMonth: String = DateTimeUtil.currentYearMonth()) {
        budgetDao.upsertBudget(
            BudgetEntity(
                categorySlug = categorySlug.lowercase(),
                yearMonth = yearMonth,
                limitIdr = limitIdr,
                alerted80 = false,
                alerted100 = false
            )
        )
    }

    private suspend fun checkBudgetThreshold(categorySlug: String) {
        val ym = DateTimeUtil.currentYearMonth()
        val budget = budgetDao.getBudget(categorySlug, ym) ?: return
        if (budget.limitIdr <= 0L) return

        val spent = transactionDao.getCategoryTotalBetween(
            type = TransactionType.EXPENSE,
            categorySlug = categorySlug,
            startMs = DateTimeUtil.startOfMonthEpochMs(),
            endMs = System.currentTimeMillis()
        )
        val pct = (spent.toDouble() / budget.limitIdr.toDouble()) * 100.0

        if (pct >= 100.0 && !budget.alerted100) {
            budgetDao.upsertBudget(budget.copy(alerted100 = true, alerted80 = true))
            postLocalBudgetAlert(
                title = "[ALERT 100%] Budget #$categorySlug terlampaui",
                message = "Terpakai ${CurrencyFormatter.formatIdr(spent)} dari limit ${CurrencyFormatter.formatIdr(budget.limitIdr)}"
            )
        } else if (pct >= 80.0 && !budget.alerted80) {
            budgetDao.upsertBudget(budget.copy(alerted80 = true))
            postLocalBudgetAlert(
                title = "[WARN 80%] Budget #$categorySlug mendekati batas",
                message = "Terpakai ${pct.toInt()}% (${CurrencyFormatter.formatIdr(spent)} / ${CurrencyFormatter.formatIdr(budget.limitIdr)})"
            )
        }
    }

    private fun postLocalBudgetAlert(title: String, message: String) {
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val channelId = "doitsh_budget_alerts"
        val channel = NotificationChannel(
            channelId,
            "Budget Warnings",
            NotificationManager.IMPORTANCE_DEFAULT
        )
        manager.createNotificationChannel(channel)

        val notif = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .setContentTitle(title)
            .setContentText(message)
            .setAutoCancel(true)
            .build()

        manager.notify((System.currentTimeMillis() % 10_000).toInt(), notif)
    }

    /**
     * Menghapus seluruh pencatatan (transaksi, budget, inbox pending, log unparsed, aturan custom)
     * dan mereset seluruh saldo dompet/rekening menjadi Rp 0 (Net Worth = Rp 0).
     */
    suspend fun resetAllData() {
        db.withTransaction {
            transactionDao.deleteAll()
            budgetDao.deleteAllBudgets()
            inboxDao.deleteAllPending()
            inboxDao.deleteAllUnparsedLogs()
            db.rulesDao().deleteCustomParserRules()
            accountDao.resetAllBalances()
        }
    }
}
