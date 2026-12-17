package id.doitsh.app.data.backup

import android.content.Context
import android.net.Uri
import androidx.core.content.FileProvider
import androidx.room.withTransaction
import dagger.hilt.android.qualifiers.ApplicationContext
import id.doitsh.app.core.database.DoitDatabase
import id.doitsh.app.core.database.entity.TransactionEntity
import id.doitsh.app.core.database.entity.TransactionSource
import id.doitsh.app.core.database.entity.TransactionType
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec
import javax.inject.Inject
import javax.inject.Singleton

@Serializable
data class BackupPayload(
    val version: Int = 1,
    val exportedAtEpochMs: Long = System.currentTimeMillis(),
    val transactions: List<SerializableTx>
)

@Serializable
data class SerializableTx(
    val id: Long,
    val accountId: Long,
    val type: String,
    val amountIdr: Long,
    val merchantOrNote: String,
    val categorySlug: String,
    val tagsCsv: String,
    val source: String,
    val sourcePackage: String?,
    val timestampEpochMs: Long
)

@Singleton
class BackupAndCsvManager @Inject constructor(
    @ApplicationContext private val context: Context,
    private val db: DoitDatabase
) {
    private val json = Json { prettyPrint = true; ignoreUnknownKeys = true }

    suspend fun exportCsvToUri(): Uri {
        val txs = db.transactionDao().getAllOnce()
        val accounts = db.accountDao().getAllOnce().associateBy { it.id }

        val exportDir = File(context.cacheDir, "exports").apply { mkdirs() }
        val file = File(exportDir, "doitsh_ledger_${System.currentTimeMillis()}.csv")

        val sb = StringBuilder()
        sb.appendLine("id,timestamp_ms,account,type,amount_idr,category,merchant_or_note,source,tags")
        for (tx in txs) {
            val accSlug = accounts[tx.accountId]?.slug ?: "cash"
            val escapedNote = tx.merchantOrNote.replace("\"", "\"\"")
            val escapedTags = tx.tagsCsv.replace("\"", "\"\"")
            sb.appendLine(
                "${tx.id},${tx.timestampEpochMs},$accSlug,${tx.type.name},${tx.amountIdr},${tx.categorySlug},\"$escapedNote\",${tx.source.name},\"$escapedTags\""
            )
        }
        file.writeText(sb.toString(), Charsets.UTF_8)
        return FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
    }

    suspend fun importCsv(csvContent: String): Int {
        val lines = csvContent.lines().filter { it.isNotBlank() }
        if (lines.size <= 1) return 0
        val accounts = db.accountDao().getAllOnce().associateBy { it.slug }
        val fallbackAccount = accounts["cash"] ?: accounts.values.first()

        var imported = 0
        db.withTransaction {
            for (line in lines.drop(1)) {
                val cols = parseCsvLine(line)
                if (cols.size < 7) continue
                val ts = cols[1].toLongOrNull() ?: System.currentTimeMillis()
                val accId = accounts[cols[2].lowercase()]?.id ?: fallbackAccount.id
                val type = runCatching { TransactionType.valueOf(cols[3].uppercase()) }.getOrDefault(TransactionType.EXPENSE)
                val amount = cols[4].toLongOrNull() ?: continue
                val category = cols[5].ifBlank { "other" }
                val note = cols[6].ifBlank { "Imported CSV" }
                val source = runCatching { TransactionSource.valueOf(cols.getOrElse(7) { "MANUAL" }) }.getOrDefault(TransactionSource.MANUAL)
                val tags = cols.getOrElse(8) { "" }

                db.transactionDao().insert(
                    TransactionEntity(
                        accountId = accId,
                        type = type,
                        amountIdr = amount,
                        merchantOrNote = note,
                        categorySlug = category,
                        tagsCsv = tags,
                        source = source,
                        timestampEpochMs = ts
                    )
                )
                imported++
            }
        }
        return imported
    }

    /**
     * Membuat backup lokal terenkripsi menggunakan AES-256-GCM + PBKDF2WithHmacSHA256.
     */
    suspend fun createEncryptedBackup(passphrase: String): File {
        val txs = db.transactionDao().getAllOnce().map {
            SerializableTx(
                id = it.id,
                accountId = it.accountId,
                type = it.type.name,
                amountIdr = it.amountIdr,
                merchantOrNote = it.merchantOrNote,
                categorySlug = it.categorySlug,
                tagsCsv = it.tagsCsv,
                source = it.source.name,
                sourcePackage = it.sourcePackage,
                timestampEpochMs = it.timestampEpochMs
            )
        }
        val plainBytes = json.encodeToString(BackupPayload(transactions = txs)).toByteArray(Charsets.UTF_8)

        val salt = ByteArray(16).also { SecureRandom().nextBytes(it) }
        val iv = ByteArray(12).also { SecureRandom().nextBytes(it) }
        val key = deriveAesKey(passphrase, salt)

        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, key, GCMParameterSpec(128, iv))
        val cipherBytes = cipher.doFinal(plainBytes)

        val backupDir = File(context.filesDir, "backups").apply { mkdirs() }
        val outFile = File(backupDir, "doitsh_backup_${System.currentTimeMillis()}.dshbak")
        outFile.writeBytes(salt + iv + cipherBytes)
        return outFile
    }

    private fun deriveAesKey(passphrase: String, salt: ByteArray): SecretKeySpec {
        val factory = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
        val spec = PBEKeySpec(passphrase.toCharArray(), salt, 65_536, 256)
        return SecretKeySpec(factory.generateSecret(spec).encoded, "AES")
    }

    private fun parseCsvLine(line: String): List<String> {
        val result = mutableListOf<String>()
        val cur = StringBuilder()
        var inQuotes = false
        var i = 0
        while (i < line.length) {
            val ch = line[i]
            if (ch == '"') {
                if (inQuotes && i + 1 < line.length && line[i + 1] == '"') {
                    cur.append('"')
                    i++
                } else {
                    inQuotes = !inQuotes
                }
            } else if (ch == ',' && !inQuotes) {
                result.add(cur.toString())
                cur.clear()
            } else {
                cur.append(ch)
            }
            i++
        }
        result.add(cur.toString())
        return result
    }
}
