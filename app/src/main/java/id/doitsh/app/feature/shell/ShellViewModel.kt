package id.doitsh.app.feature.shell

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import id.doitsh.app.core.database.entity.TransactionSource
import id.doitsh.app.core.datastore.AppSettings
import id.doitsh.app.core.datastore.SettingsDataStore
import id.doitsh.app.core.util.CurrencyFormatter
import id.doitsh.app.data.repository.LedgerRepository
import id.doitsh.app.domain.command.CliAction
import id.doitsh.app.domain.command.CliCommandParser
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class ConsoleLine(
    val text: String,
    val isError: Boolean = false,
    val isCommand: Boolean = false
)

sealed interface ShellEvent {
    data class Navigate(val route: String, val filterArg: String? = null) : ShellEvent
}

@HiltViewModel
class ShellViewModel @Inject constructor(
    private val ledgerRepository: LedgerRepository,
    private val settingsDataStore: SettingsDataStore
) : ViewModel() {

    val settingsOrNull: StateFlow<AppSettings?> = settingsDataStore.settingsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    val settings: StateFlow<AppSettings> = settingsOrNull
        .map { it ?: AppSettings() }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), AppSettings())

    val pendingCount: StateFlow<Int> = ledgerRepository.observePendingCount()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), 0)

    private val _consoleOutput = MutableStateFlow<List<ConsoleLine>>(emptyList())
    val consoleOutput: StateFlow<List<ConsoleLine>> = _consoleOutput.asStateFlow()

    private val _events = MutableSharedFlow<ShellEvent>()
    val events = _events.asSharedFlow()

    fun executeCommand(rawInput: String) {
        val trimmed = rawInput.trim()
        if (trimmed.isEmpty()) return

        appendLine("${settings.value.shellHandle}@ledger:~$ $trimmed", isCommand = true)

        when (val action = CliCommandParser.parse(trimmed)) {
            is CliAction.ShowHelp -> {
                appendLine(CliCommandParser.HELP_TEXT)
            }
            is CliAction.ClearConsole -> {
                _consoleOutput.value = emptyList()
            }
            is CliAction.Navigate -> {
                viewModelScope.launch {
                    _events.emit(ShellEvent.Navigate(action.route, action.filterArg))
                }
            }
            is CliAction.AddTransaction -> {
                viewModelScope.launch {
                    val currentSettings = settingsDataStore.settingsFlow.first()
                    val accountSlug = action.accountSlug ?: currentSettings.defaultAccountSlug
                    val id = ledgerRepository.recordTransaction(
                        accountSlug = accountSlug,
                        type = action.type,
                        amountIdr = action.amountIdr,
                        merchantOrNote = action.note,
                        categorySlug = action.categorySlug,
                        source = TransactionSource.CLI
                    )
                    val formatted = CurrencyFormatter.formatIdr(action.amountIdr)
                    appendLine("[OK #$id] ${action.type.name} $formatted (${action.note}) #${action.categorySlug} @$accountSlug")
                }
            }
            is CliAction.RemoveTransaction -> {
                viewModelScope.launch {
                    val deleted = ledgerRepository.deleteTransaction(action.id)
                    if (deleted) {
                        appendLine("[OK] Transaksi #${action.id} dihapus & saldo akun dikembalikan.")
                    } else {
                        appendLine("[ERR] Transaksi #${action.id} tidak ditemukan.", isError = true)
                    }
                }
            }
            is CliAction.SetBudget -> {
                viewModelScope.launch {
                    ledgerRepository.setMonthlyBudget(action.categorySlug, action.limitIdr)
                    appendLine("[OK] Budget #${action.categorySlug} diset ke ${CurrencyFormatter.formatIdr(action.limitIdr)}/bulan.")
                }
            }
            is CliAction.Unknown -> {
                appendLine("[ERR] ${action.hint}", isError = true)
            }
        }
    }

    fun dismissConsole() {
        _consoleOutput.value = emptyList()
    }

    private fun appendLine(text: String, isError: Boolean = false, isCommand: Boolean = false) {
        _consoleOutput.update { prev ->
            (prev + ConsoleLine(text = text, isError = isError, isCommand = isCommand)).takeLast(40)
        }
    }
}
