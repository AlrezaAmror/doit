package id.doitsh.app.feature.transactions

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import id.doitsh.app.core.database.entity.AccountEntity
import id.doitsh.app.core.database.entity.TransactionEntity
import id.doitsh.app.core.database.entity.TransactionSource
import id.doitsh.app.core.database.entity.TransactionType
import id.doitsh.app.core.util.DateTimeUtil
import id.doitsh.app.data.repository.LedgerRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

enum class LsPeriodFilter(val flag: String, val label: String) {
    TODAY("--today", "Hari Ini"),
    WEEK("--week", "Minggu Ini"),
    MONTH("--month", "Bulan Ini"),
    ALL("--all", "Semua")
}

data class TransactionsUiState(
    val period: LsPeriodFilter = LsPeriodFilter.MONTH,
    val categoryFilter: String? = null,
    val searchQuery: String = "",
    val transactions: List<TransactionEntity> = emptyList(),
    val accountsById: Map<Long, AccountEntity> = emptyMap(),
    val totalFilteredExpense: Long = 0L,
    val totalFilteredIncome: Long = 0L
)

@HiltViewModel
class TransactionsViewModel @Inject constructor(
    private val ledgerRepository: LedgerRepository
) : ViewModel() {

    private val periodFlow = MutableStateFlow(LsPeriodFilter.MONTH)
    private val categoryFlow = MutableStateFlow<String?>(null)
    private val searchFlow = MutableStateFlow("")

    val uiState: StateFlow<TransactionsUiState> = combine(
        ledgerRepository.observeAllTransactions(),
        ledgerRepository.observeAccounts(),
        periodFlow,
        categoryFlow,
        searchFlow
    ) { txs, accounts, period, cat, query ->
        val minTime = when (period) {
            LsPeriodFilter.TODAY -> DateTimeUtil.startOfTodayEpochMs()
            LsPeriodFilter.WEEK -> DateTimeUtil.startOfWeekEpochMs()
            LsPeriodFilter.MONTH -> DateTimeUtil.startOfMonthEpochMs()
            LsPeriodFilter.ALL -> 0L
        }
        val q = query.trim().lowercase()
        val filtered = txs.filter { tx ->
            tx.timestampEpochMs >= minTime &&
                (cat == null || tx.categorySlug.equals(cat, ignoreCase = true)) &&
                (q.isEmpty() || tx.merchantOrNote.lowercase().contains(q) || tx.categorySlug.lowercase().contains(q))
        }
        TransactionsUiState(
            period = period,
            categoryFilter = cat,
            searchQuery = query,
            transactions = filtered,
            accountsById = accounts.associateBy { it.id },
            totalFilteredExpense = filtered.filter { it.type == TransactionType.EXPENSE }.sumOf { it.amountIdr },
            totalFilteredIncome = filtered.filter { it.type == TransactionType.INCOME }.sumOf { it.amountIdr }
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), TransactionsUiState())

    fun setPeriod(period: LsPeriodFilter) { periodFlow.value = period }
    fun setCategoryFilter(category: String?) { categoryFlow.value = category }
    fun setSearchQuery(query: String) { searchFlow.value = query }

    fun applyFlag(flag: String?) {
        when (flag?.lowercase()) {
            "--today" -> setPeriod(LsPeriodFilter.TODAY)
            "--week" -> setPeriod(LsPeriodFilter.WEEK)
            "--month" -> setPeriod(LsPeriodFilter.MONTH)
            "--all" -> setPeriod(LsPeriodFilter.ALL)
        }
    }

    fun deleteTransaction(id: Long) {
        viewModelScope.launch { ledgerRepository.deleteTransaction(id) }
    }

    fun addManual(
        accountSlug: String,
        type: TransactionType,
        amountIdr: Long,
        note: String,
        categorySlug: String
    ) {
        viewModelScope.launch {
            ledgerRepository.recordTransaction(
                accountSlug = accountSlug,
                type = type,
                amountIdr = amountIdr,
                merchantOrNote = note,
                categorySlug = categorySlug,
                source = TransactionSource.MANUAL
            )
        }
    }
}
