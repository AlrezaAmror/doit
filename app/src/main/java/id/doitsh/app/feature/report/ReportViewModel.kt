package id.doitsh.app.feature.report

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import id.doitsh.app.core.database.entity.TransactionType
import id.doitsh.app.core.util.DateTimeUtil
import id.doitsh.app.data.repository.LedgerRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject

enum class ReportPeriod(val flag: String, val label: String) {
    DAILY("--day", "Harian"),
    WEEKLY("--week", "Mingguan"),
    MONTHLY("--month", "Bulanan")
}

data class CategoryBreakdown(
    val categorySlug: String,
    val totalIdr: Long,
    val sharePercent: Int
)

data class ReportUiState(
    val period: ReportPeriod = ReportPeriod.MONTHLY,
    val totalIncomeIdr: Long = 0L,
    val totalExpenseIdr: Long = 0L,
    val netSavingsIdr: Long = 0L,
    val categoryBreakdowns: List<CategoryBreakdown> = emptyList()
)

@HiltViewModel
class ReportViewModel @Inject constructor(
    ledgerRepository: LedgerRepository
) : ViewModel() {

    private val periodFlow = MutableStateFlow(ReportPeriod.MONTHLY)

    val uiState: StateFlow<ReportUiState> = combine(
        ledgerRepository.observeAllTransactions(),
        periodFlow
    ) { allTx, period ->
        val minTime = when (period) {
            ReportPeriod.DAILY -> DateTimeUtil.startOfTodayEpochMs()
            ReportPeriod.WEEKLY -> DateTimeUtil.startOfWeekEpochMs()
            ReportPeriod.MONTHLY -> DateTimeUtil.startOfMonthEpochMs()
        }
        val txs = allTx.filter { it.timestampEpochMs >= minTime }
        val income = txs.filter { it.type == TransactionType.INCOME }.sumOf { it.amountIdr }
        val expenses = txs.filter { it.type == TransactionType.EXPENSE }
        val totalExpense = expenses.sumOf { it.amountIdr }

        val grouped = expenses
            .groupBy { it.categorySlug }
            .map { (cat, list) ->
                val sum = list.sumOf { it.amountIdr }
                val pct = if (totalExpense > 0L) ((sum * 100.0) / totalExpense).toInt() else 0
                CategoryBreakdown(cat, sum, pct)
            }
            .sortedByDescending { it.totalIdr }

        ReportUiState(
            period = period,
            totalIncomeIdr = income,
            totalExpenseIdr = totalExpense,
            netSavingsIdr = income - totalExpense,
            categoryBreakdowns = grouped
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), ReportUiState())

    fun setPeriod(period: ReportPeriod) { periodFlow.value = period }

    fun applyFlag(flag: String?) {
        when (flag?.lowercase()) {
            "--day", "--today" -> setPeriod(ReportPeriod.DAILY)
            "--week" -> setPeriod(ReportPeriod.WEEKLY)
            "--month" -> setPeriod(ReportPeriod.MONTHLY)
        }
    }
}
