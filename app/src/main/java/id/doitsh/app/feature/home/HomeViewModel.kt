package id.doitsh.app.feature.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import id.doitsh.app.core.database.entity.AccountEntity
import id.doitsh.app.core.database.entity.TransactionEntity
import id.doitsh.app.core.database.entity.TransactionSource
import id.doitsh.app.core.database.entity.TransactionType
import id.doitsh.app.core.datastore.SettingsDataStore
import id.doitsh.app.core.util.CurrencyFormatter
import id.doitsh.app.core.util.DateTimeUtil
import id.doitsh.app.data.remote.DeepSeekClient
import id.doitsh.app.data.remote.DoitChatMessage
import id.doitsh.app.data.repository.LedgerRepository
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
            content = "Halo! Saya doit.ai. Tanyakan ringkasan pengeluaran bulan ini, cek saldo dompet, atau minta tips hemat berdasarkan ledger Anda."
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
        _chatState.update {
            it.copy(
                messages = updatedHistory,
                isLoading = true,
                errorMessage = null
            )
        }

        val snapshot = uiState.value
        val ledgerSummary = buildString {
            appendLine("Total Net Worth: ${CurrencyFormatter.formatIdr(snapshot.totalNetWorthIdr)}")
            appendLine("Pemasukan Bulan Ini: ${CurrencyFormatter.formatIdr(snapshot.monthIncomeIdr)}")
            appendLine("Pengeluaran Bulan Ini: ${CurrencyFormatter.formatIdr(snapshot.monthExpenseIdr)}")
            appendLine("Notifikasi Pending di Inbox: ${snapshot.pendingNotificationCount}")
            appendLine("Saldo Akun:")
            snapshot.accounts.forEach { acc ->
                appendLine("- @${acc.slug} (${acc.name}): ${CurrencyFormatter.formatIdr(acc.balanceIdr)}")
            }
            appendLine("Transaksi Terbaru:")
            snapshot.recentTransactions.forEach { tx ->
                val sign = if (tx.type == TransactionType.INCOME) "+" else "-"
                appendLine("- $sign${CurrencyFormatter.formatIdr(tx.amountIdr)} | ${tx.merchantOrNote} | #${tx.categorySlug}")
            }
        }

        viewModelScope.launch {
            deepSeekClient.chatWithDoitAi(updatedHistory, ledgerSummary)
                .onSuccess { reply ->
                    _chatState.update {
                        it.copy(
                            isLoading = false,
                            messages = it.messages + DoitChatMessage("assistant", reply)
                        )
                    }
                }
                .onFailure { err ->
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
