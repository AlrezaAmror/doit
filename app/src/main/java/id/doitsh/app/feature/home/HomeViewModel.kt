package id.doitsh.app.feature.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import id.doitsh.app.core.database.entity.AccountEntity
import id.doitsh.app.core.database.entity.TransactionEntity
import id.doitsh.app.core.database.entity.TransactionSource
import id.doitsh.app.core.database.entity.TransactionType
import id.doitsh.app.core.datastore.SettingsDataStore
import id.doitsh.app.core.util.DateTimeUtil
import id.doitsh.app.data.remote.DeepSeekClient
import id.doitsh.app.data.remote.DoitChatMessage
import id.doitsh.app.data.repository.LedgerRepository
import id.doitsh.app.domain.ai.DoitAiContextBuilder
import id.doitsh.app.domain.ai.DoitAiGuardrail
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class HomeUiState(
    val accounts: List<AccountEntity> = emptyList(),
    val totalNetWorthIdr: Long = 0L,
    val monthIncomeIdr: Long = 0L,
    val monthExpenseIdr: Long = 0L,
    val recentTransactions: List<TransactionEntity> = emptyList(),
    val pendingNotificationCount: Int = 0,
    val hideNetWorth: Boolean = false
)

data class DoitAiChatState(
    val isConfigured: Boolean = false,
    val isLoading: Boolean = false,
    val messages: List<DoitChatMessage> = listOf(
        DoitChatMessage(
            role = "assistant",
            content = "Halo! Saya doit.ai, asisten khusus keuangan pribadi Anda. Tanyakan ringkasan keuangan hari ini atau bulan ini, cek saldo dompet, budget, atau minta tips hemat berdasarkan ledger Anda."
        )
    ),
    val errorMessage: String? = null
)

@HiltViewModel
class HomeViewModel @Inject constructor(
    private val ledgerRepository: LedgerRepository,
    private val settingsDataStore: SettingsDataStore,
    private val deepSeekClient: DeepSeekClient
) : ViewModel() {

    val uiState: StateFlow<HomeUiState> = combine(
        ledgerRepository.observeAccounts(),
        ledgerRepository.observeAllTransactions(),
        ledgerRepository.observePendingCount(),
        settingsDataStore.settingsFlow
    ) { accounts, allTx, pendingCount, settings ->
        val monthStart = DateTimeUtil.startOfMonthEpochMs()
        val monthTx = allTx.filter { it.timestampEpochMs >= monthStart }
        val monthIncome = monthTx.filter { it.type == TransactionType.INCOME }.sumOf { it.amountIdr }
        val monthExpense = monthTx.filter { it.type == TransactionType.EXPENSE }.sumOf { it.amountIdr }

        HomeUiState(
            accounts = accounts,
            totalNetWorthIdr = accounts.sumOf { it.balanceIdr },
            monthIncomeIdr = monthIncome,
            monthExpenseIdr = monthExpense,
            recentTransactions = allTx.take(6),
            pendingNotificationCount = pendingCount,
            hideNetWorth = settings.hideNetWorth
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), HomeUiState())

    private val _chatState = MutableStateFlow(
        DoitAiChatState(isConfigured = deepSeekClient.isConfigured)
    )
    val chatState: StateFlow<DoitAiChatState> = _chatState.asStateFlow()

    init {
        viewModelScope.launch {
            deepSeekClient.isConfiguredFlow.collect { configured ->
                _chatState.update { it.copy(isConfigured = configured) }
            }
        }
    }

    fun toggleHideNetWorth() {
        viewModelScope.launch {
            settingsDataStore.setHideNetWorth(!uiState.value.hideNetWorth)
        }
    }

    fun addManualTransaction(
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

    fun sendChatMessage(rawText: String) {
        val trimmed = rawText.trim()
        if (trimmed.isBlank() || _chatState.value.isLoading) return

        val updatedHistory = _chatState.value.messages + DoitChatMessage("user", trimmed)
        val localRefusal = DoitAiGuardrail.getLocalRefusalOrNull(trimmed)
        if (localRefusal != null) {
            _chatState.update {
                it.copy(
                    messages = updatedHistory + DoitChatMessage("assistant", localRefusal),
                    isLoading = false,
                    errorMessage = null
                )
            }
            return
        }

        _chatState.update {
            it.copy(
                messages = updatedHistory,
                isLoading = true,
                errorMessage = null
            )
        }

        viewModelScope.launch {
            try {
                val nowMs = System.currentTimeMillis()
                val accounts = ledgerRepository.getAccountsOnce()
                val allTransactions = ledgerRepository.getAllTransactionsOnce()
                val monthBudgets = ledgerRepository.getBudgetsForMonthOnce(DateTimeUtil.currentYearMonth())
                val pendingCount = ledgerRepository.getPendingCountOnce()

                val ledgerSummary = DoitAiContextBuilder.buildLedgerSummary(
                    nowMs = nowMs,
                    accounts = accounts,
                    allTransactions = allTransactions,
                    monthBudgets = monthBudgets,
                    pendingNotificationCount = pendingCount
                )

                val reply = deepSeekClient.chatWithDoitAi(updatedHistory, ledgerSummary).getOrThrow()
                _chatState.update {
                    it.copy(
                        isLoading = false,
                        messages = it.messages + DoitChatMessage("assistant", reply)
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (err: Exception) {
                _chatState.update {
                    it.copy(
                        isLoading = false,
                        errorMessage = err.message ?: "Gagal menghubungi doit.ai"
                    )
                }
            }
        }
    }

    fun clearChat() {
        _chatState.value = DoitAiChatState(isConfigured = deepSeekClient.isConfigured)
    }
}
