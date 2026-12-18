package id.doitsh.app.core.datastore

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec
import javax.inject.Inject
import javax.inject.Singleton

object PinHasher {
    private const val PREFIX = "pbkdf2:"
    private const val ITERATIONS = 65_536
    private const val KEY_LENGTH_BITS = 256
    private const val SALT_BYTES = 16

    fun hash(pin: String): String {
        val salt = ByteArray(SALT_BYTES).also { SecureRandom().nextBytes(it) }
        val derived = derivePbkdf2(pin, salt)
        return "$PREFIX${salt.toHex()}:${derived.toHex()}"
    }

    fun verify(rawPin: String, storedHash: String?): Boolean {
        if (storedHash.isNullOrBlank()) return false
        return if (storedHash.startsWith(PREFIX)) {
            val parts = storedHash.removePrefix(PREFIX).split(":")
            if (parts.size != 2) return false
            val salt = parts[0].hexToBytesOrNull() ?: return false
            val expected = parts[1].hexToBytesOrNull() ?: return false
            val actual = derivePbkdf2(rawPin, salt)
            MessageDigest.isEqual(actual, expected)
        } else {
            // Kompatibilitas mundur dengan format hash SHA-256 lama
            val legacyActual = legacySha256(rawPin).toByteArray(Charsets.UTF_8)
            val legacyExpected = storedHash.toByteArray(Charsets.UTF_8)
            MessageDigest.isEqual(legacyActual, legacyExpected)
        }
    }

    internal fun legacySha256(pin: String): String {
        val digest = MessageDigest.getInstance("SHA-256")
            .digest("doitsh_salt_$pin".toByteArray(Charsets.UTF_8))
        return digest.toHex()
    }

    private fun derivePbkdf2(pin: String, salt: ByteArray): ByteArray {
        val factory = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
        val spec = PBEKeySpec(pin.toCharArray(), salt, ITERATIONS, KEY_LENGTH_BITS)
        return try {
            factory.generateSecret(spec).encoded
        } finally {
            spec.clearPassword()
        }
    }

    private fun ByteArray.toHex(): String = joinToString("") { "%02x".format(it) }

    private fun String.hexToBytesOrNull(): ByteArray? {
        if (length % 2 != 0) return null
        return runCatching {
            ByteArray(length / 2) { idx ->
                substring(idx * 2, idx * 2 + 2).toInt(16).toByte()
            }
        }.getOrNull()
    }
}

private val Context.doitDataStore: DataStore<Preferences> by preferencesDataStore(name = "doit_sh_settings")

data class AppSettings(
    val scanlineEnabled: Boolean = true,
    val typewriterBootEnabled: Boolean = true,
    val rawRetentionDays: Int = 7,           // Maksimal 7 hari sesuai kebijakan privasi
    val biometricLockEnabled: Boolean = false,
    val pinHash: String? = null,
    val defaultAccountSlug: String = "cash",
    val onboardingCompleted: Boolean = false,
    val displayName: String = "user",
    val hideNetWorth: Boolean = false
) {
    val shellHandle: String
        get() = displayName.lowercase()
            .replace(Regex("[^a-z0-9._-]"), "")
            .take(18)
            .ifBlank { "user" }
}

@Singleton
class SettingsDataStore @Inject constructor(
    @ApplicationContext private val context: Context
) {
    private object Keys {
        val SCANLINE_ENABLED = booleanPreferencesKey("scanline_enabled")
        val TYPEWRITER_BOOT = booleanPreferencesKey("typewriter_boot")
        val RAW_RETENTION_DAYS = intPreferencesKey("raw_retention_days")
        val BIOMETRIC_LOCK = booleanPreferencesKey("biometric_lock")
        val PIN_HASH = stringPreferencesKey("pin_hash")
        val DEFAULT_ACCOUNT = stringPreferencesKey("default_account_slug")
        val ONBOARDING_COMPLETED = booleanPreferencesKey("onboarding_completed")
        val DISPLAY_NAME = stringPreferencesKey("display_name")
        val HIDE_NET_WORTH = booleanPreferencesKey("hide_net_worth")
    }

    val settingsFlow: Flow<AppSettings> = context.doitDataStore.data.map { prefs ->
        AppSettings(
            scanlineEnabled = prefs[Keys.SCANLINE_ENABLED] ?: true,
            typewriterBootEnabled = prefs[Keys.TYPEWRITER_BOOT] ?: true,
            rawRetentionDays = (prefs[Keys.RAW_RETENTION_DAYS] ?: 7).coerceIn(1, 7),
            biometricLockEnabled = prefs[Keys.BIOMETRIC_LOCK] ?: false,
            pinHash = prefs[Keys.PIN_HASH],
            defaultAccountSlug = prefs[Keys.DEFAULT_ACCOUNT] ?: "cash",
            onboardingCompleted = prefs[Keys.ONBOARDING_COMPLETED] ?: false,
            displayName = prefs[Keys.DISPLAY_NAME]?.ifBlank { "user" } ?: "user",
            hideNetWorth = prefs[Keys.HIDE_NET_WORTH] ?: false
        )
    }

    suspend fun setScanlineEnabled(enabled: Boolean) {
        context.doitDataStore.edit { it[Keys.SCANLINE_ENABLED] = enabled }
    }

    suspend fun setTypewriterBootEnabled(enabled: Boolean) {
        context.doitDataStore.edit { it[Keys.TYPEWRITER_BOOT] = enabled }
    }

    suspend fun setRawRetentionDays(days: Int) {
        context.doitDataStore.edit { it[Keys.RAW_RETENTION_DAYS] = days.coerceIn(1, 7) }
    }

    suspend fun setBiometricLockEnabled(enabled: Boolean) {
        context.doitDataStore.edit { it[Keys.BIOMETRIC_LOCK] = enabled }
    }

    suspend fun setPin(pin: String?) {
        context.doitDataStore.edit { prefs ->
            if (pin.isNullOrBlank()) {
                prefs.remove(Keys.PIN_HASH)
            } else {
                prefs[Keys.PIN_HASH] = PinHasher.hash(pin)
            }
        }
    }

    suspend fun setDefaultAccountSlug(slug: String) {
        context.doitDataStore.edit { it[Keys.DEFAULT_ACCOUNT] = slug }
    }

    suspend fun setOnboardingCompleted(done: Boolean) {
        context.doitDataStore.edit { it[Keys.ONBOARDING_COMPLETED] = done }
    }

    suspend fun setDisplayName(name: String) {
        val cleaned = name.trim().take(32).ifBlank { "user" }
        context.doitDataStore.edit { it[Keys.DISPLAY_NAME] = cleaned }
    }

    suspend fun setHideNetWorth(hidden: Boolean) {
        context.doitDataStore.edit { it[Keys.HIDE_NET_WORTH] = hidden }
    }

    suspend fun resetAllSettings() {
        context.doitDataStore.edit { prefs ->
            prefs.clear()
            // Pertahankan onboardingCompleted = true agar user tetap di app setelah reset
            prefs[Keys.ONBOARDING_COMPLETED] = true
        }
    }

    fun verifyPin(rawPin: String, storedHash: String?): Boolean {
        return PinHasher.verify(rawPin, storedHash)
    }
}
