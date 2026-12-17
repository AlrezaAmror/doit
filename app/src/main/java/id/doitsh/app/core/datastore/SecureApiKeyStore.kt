package id.doitsh.app.core.datastore

import android.content.Context
import android.content.SharedPreferences
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import dagger.hilt.android.qualifiers.ApplicationContext
import id.doitsh.app.BuildConfig
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Menyimpan DeepSeek API key milik masing-masing pengguna secara lokal & terenkripsi di perangkat
 * menggunakan EncryptedSharedPreferences (AES-256-GCM / Android Keystore).
 */
@Singleton
class SecureApiKeyStore @Inject constructor(
    @ApplicationContext private val context: Context
) {
    private val prefs: SharedPreferences by lazy {
        runCatching {
            val masterKey = MasterKey.Builder(context)
                .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
                .build()
            EncryptedSharedPreferences.create(
                context,
                PREFS_NAME,
                masterKey,
                EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
                EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
            )
        }.getOrElse {
            context.getSharedPreferences(FALLBACK_PREFS_NAME, Context.MODE_PRIVATE)
        }
    }

    private val _customApiKey = MutableStateFlow(loadStoredKey())
    val customApiKey: StateFlow<String> = _customApiKey.asStateFlow()

    private fun loadStoredKey(): String {
        return prefs.getString(KEY_DEEPSEEK_API, "").orEmpty().trim()
    }

    fun getEffectiveApiKey(): String {
        val custom = _customApiKey.value.trim()
        return if (custom.isNotBlank()) custom else BuildConfig.DEEPSEEK_API_KEY.trim()
    }

    fun isConfigured(): Boolean = getEffectiveApiKey().isNotBlank()

    fun saveDeepSeekApiKey(rawKey: String) {
        val cleaned = rawKey.trim()
        prefs.edit().putString(KEY_DEEPSEEK_API, cleaned).apply()
        _customApiKey.value = cleaned
    }

    fun clearDeepSeekApiKey() {
        prefs.edit().remove(KEY_DEEPSEEK_API).apply()
        _customApiKey.value = ""
    }

    companion object {
        private const val PREFS_NAME = "doitsh_secure_keys"
        private const val FALLBACK_PREFS_NAME = "doitsh_secure_keys_fallback"
        private const val KEY_DEEPSEEK_API = "deepseek_api_key"
    }
}
