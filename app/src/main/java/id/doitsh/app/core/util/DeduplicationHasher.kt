package id.doitsh.app.core.util

import java.security.MessageDigest

object DeduplicationHasher {
    private const val WINDOW_MS = 2 * 60 * 1000L // Jendela dedup 2 menit

    /**
     * Menghitung hash SHA-256 dari packageName + teks notifikasi ternormalisasi + bucket waktu 2 menit.
     * Mencegah notifikasi yang di-update/re-post dalam 2 menit tercatat ganda.
     */
    fun computeHash(
        packageName: String,
        title: String,
        text: String,
        timestampEpochMs: Long
    ): String {
        val bucket = timestampEpochMs / WINDOW_MS
        val normalizedBody = "$title|$text"
            .lowercase()
            .replace(Regex("\\s+"), " ")
            .trim()
        val payload = "${packageName.trim()}|$normalizedBody|$bucket"
        val digest = MessageDigest.getInstance("SHA-256")
            .digest(payload.toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { "%02x".format(it) }
    }
}
