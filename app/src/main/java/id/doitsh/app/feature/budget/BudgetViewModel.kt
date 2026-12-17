package id.doitsh.app.feature.budget

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import id.doitsh.app.core.database.entity.CategoryEntity
import id.doitsh.app.core.database.entity.TransactionType
import id.doitsh.app.core.util.DateTimeUtil
import id.doitsh.app.data.repository.LedgerRepository
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

enum class BudgetAlertLevel { NORMAL, WARNING_80, EXCEEDED_100 }

data class BudgetStatusItem(
    val categorySlug: String,
    val limitIdr: Long,
    val spentIdr: Long,
    val percent: Int,
    val alertLevel: BudgetAlertLevel
)

data class BudgetUiState(
    val yearMonth: String = DateTimeUtil.currentYearMonth(),
    val items: List<BudgetStatusItem> = emptyList(),
    val categories: List<CategoryEntity> = emptyList()
)

@HiltViewModel
class BudgetViewModel @Inject constructor(
    private val ledgerRepository: LedgerRepository
) : ViewModel() {

    val uiState: StateFlow<BudgetUiState> = combine(
        ledgerRepository.observeBudgetsForMonth(),
        ledgerRepository.observeAllTransactions(),
        ledgerRepository.observeCategories()
    ) { budgets, allTx, categories ->
        val monthStart = DateTimeUtil.startOfMonthEpochMs()
        val spentByCat = allTx
            .filter { it.type == TransactionType.EXPENSE && it.timestampEpochMs >= monthStart }
            .groupBy { it.categorySlug.lowercase() }
            .mapValues { (_, list) -> list.sumOf { it.amountIdr } }

        val items = budgets.map { b ->
            val spent = spentByCat[b.categorySlug.lowercase()] ?: 0L
            val pct = if (b.limitIdr > 0L) ((spent * 100.0) / b.limitIdr).toInt() else 0
            val level = when {
                pct >= 100 -> BudgetAlertLevel.EXCEEDED_100
                pct >= 80 -> BudgetAlertLevel.WARNING_80
                else -> BudgetAlertLevel.NORMAL
            }
            BudgetStatusItem(
                categorySlug = b.categorySlug,
                limitIdr = b.limitIdr,
                spentIdr = spent,
                percent = pct,
                alertLevel = level
            )
        }
        BudgetUiState(items = items, categories = categories)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), BudgetUiState())

    fun setBudget(categorySlug: String, limitIdr: Long) {
        viewModelScope.launch {
            ledgerRepository.setMonthlyBudget(categorySlug, limitIdr)
        }
    }
}
