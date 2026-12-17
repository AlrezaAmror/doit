package id.doitsh.app.feature.settings

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import id.doitsh.app.core.datastore.AppSettings
import id.doitsh.app.core.datastore.SecureApiKeyStore
import id.doitsh.app.core.datastore.SettingsDataStore
import id.doitsh.app.data.backup.BackupAndCsvManager
import id.doitsh.app.data.repository.LedgerRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val settingsDataStore: SettingsDataStore,
    private val secureApiKeyStore: SecureApiKeyStore,
    private val ledgerRepository: LedgerRepository,
    private val backupManager: BackupAndCsvManager
) : ViewModel() {

    val settings: StateFlow<AppSettings> = settingsDataStore.settingsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), AppSettings())

    val customApiKey: StateFlow<String> = secureApiKeyStore.customApiKey

    private val _statusMessage = MutableStateFlow<String?>(null)
    val statusMessage: StateFlow<String?> = _statusMessage.asStateFlow()

    private val _exportedCsvUri = MutableStateFlow<Uri?>(null)
    val exportedCsvUri: StateFlow<Uri?> = _exportedCsvUri.asStateFlow()

    fun setScanlineEnabled(enabled: Boolean) {
        viewModelScope.launch { settingsDataStore.setScanlineEnabled(enabled) }
    }

    fun setTypewriterBootEnabled(enabled: Boolean) {
        viewModelScope.launch { settingsDataStore.setTypewriterBootEnabled(enabled) }
    }

    fun setRawRetentionDays(days: Int) {
        viewModelScope.launch { settingsDataStore.setRawRetentionDays(days) }
    }

    fun setBiometricLockEnabled(enabled: Boolean) {
        viewModelScope.launch { settingsDataStore.setBiometricLockEnabled(enabled) }
    }

    fun setPin(pin: String?) {
        viewModelScope.launch {
            settingsDataStore.setPin(pin)
            _statusMessage.value = if (pin.isNullOrBlank()) "PIN dihapus." else "PIN keamanan disimpan."
        }
    }

    fun setOnboardingCompleted(done: Boolean) {
        viewModelScope.launch { settingsDataStore.setOnboardingCompleted(done) }
    }

    fun setDisplayName(name: String) {
        viewModelScope.launch {
            settingsDataStore.setDisplayName(name)
            _statusMessage.value = "Nama profil diperbarui."
        }
    }

    fun setHideNetWorth(hidden: Boolean) {
        viewModelScope.launch { settingsDataStore.setHideNetWorth(hidden) }
    }

    fun saveDeepSeekApiKey(rawKey: String) {
        val cleaned = rawKey.trim()
        if (cleaned.isBlank()) {
            _statusMessage.value = "API key tidak boleh kosong."
            return
        }
        secureApiKeyStore.saveDeepSeekApiKey(cleaned)
        _statusMessage.value = "DeepSeek API key disimpan terenkripsi di perangkat."
    }

    fun clearDeepSeekApiKey() {
        secureApiKeyStore.clearDeepSeekApiKey()
        _statusMessage.value = "DeepSeek API key dihapus dari perangkat."
    }

    fun resetAllDataAndSettings() {
        viewModelScope.launch {
            runCatching {
                ledgerRepository.resetAllData()
                settingsDataStore.resetAllSettings()
                secureApiKeyStore.clearDeepSeekApiKey()
            }.onSuccess {
                _statusMessage.value = "Semua pencatatan, net worth (Rp 0), dan pengaturan telah direset."
            }.onFailure { err ->
                _statusMessage.value = "Gagal mereset data: ${err.message}"
            }
        }
    }

    fun exportCsv() {
        viewModelScope.launch {
            runCatching { backupManager.exportCsvToUri() }
                .onSuccess { uri ->
                    _exportedCsvUri.value = uri
                    _statusMessage.value = "CSV siap dibagikan/disimpan."
                }
                .onFailure { _statusMessage.value = "Gagal ekspor CSV: ${it.message}" }
        }
    }

    fun importCsv(csvText: String) {
        viewModelScope.launch {
            runCatching { backupManager.importCsv(csvText) }
                .onSuccess { count -> _statusMessage.value = "$count transaksi berhasil diimpor dari CSV." }
                .onFailure { _statusMessage.value = "Gagal impor CSV: ${it.message}" }
        }
    }

    fun createEncryptedBackup(passphrase: String) {
        if (passphrase.length < 6) {
            _statusMessage.value = "Passphrase minimal 6 karakter."
            return
        }
        viewModelScope.launch {
            runCatching { backupManager.createEncryptedBackup(passphrase) }
                .onSuccess { file -> _statusMessage.value = "Backup AES-256 tersimpan: ${file.name}" }
                .onFailure { _statusMessage.value = "Gagal membuat backup: ${it.message}" }
        }
    }

    fun clearMessage() { _statusMessage.value = null }
    fun clearExportUri() { _exportedCsvUri.value = null }
}
