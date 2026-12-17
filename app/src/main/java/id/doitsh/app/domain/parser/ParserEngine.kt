package id.doitsh.app.domain.parser

import id.doitsh.app.core.database.entity.MerchantCategoryRuleEntity
import id.doitsh.app.core.database.entity.ParserRuleEntity
import id.doitsh.app.core.database.entity.TransactionType
import kotlinx.serialization.Serializable
import javax.inject.Inject
import javax.inject.Singleton

@Serializable
data class PortableParserRuleJson(
    val name: String,
    val packageName: String,
    val defaultAccountSlug: String,
    val transactionType: String,
    val titleFilterRegex: String? = null,
    val bodyRegex: String,
    val amountGroupIndex: Int = 1,
    val merchantGroupIndex: Int? = 2,
    val balanceGroupIndex: Int? = null,
    val priority: Int = 10,
    val autoApprove: Boolean = false
)

sealed interface ParseOutcome {
    data class Matched(
        val rule: ParserRuleEntity,
        val type: TransactionType,
        val amountIdr: Long,
        val merchant: String,
        val balanceIdr: Long?,
        val suggestedCategorySlug: String,
        val suggestedAccountSlug: String
    ) : ParseOutcome

    data class Unmatched(
        val reason: String
    ) : ParseOutcome
}

@Singleton
class ParserEngine @Inject constructor() {

    fun parse(
        packageName: String,
        title: String,
        body: String,
        rules: List<ParserRuleEntity>,
        merchantRules: List<MerchantCategoryRuleEntity>
    ): ParseOutcome {
        val candidateRules = rules
            .filter { it.isEnabled && it.packageName.equals(packageName, ignoreCase = true) }
            .sortedWith(compareBy<ParserRuleEntity> { it.priority }.thenBy { it.id })

        if (candidateRules.isEmpty()) {
            return ParseOutcome.Unmatched("Tidak ada aturan parser aktif untuk package $packageName")
        }

        val normalizedBody = body.replace("\n", " ").replace(Regex("\\s+"), " ").trim()
        val normalizedTitle = title.replace("\n", " ").replace(Regex("\\s+"), " ").trim()

        for (rule in candidateRules) {
            if (!rule.titleFilterRegex.isNullOrBlank()) {
                val titleRegex = runCatching { Regex(rule.titleFilterRegex, RegexOption.IGNORE_CASE) }.getOrNull()
                    ?: continue
                if (!titleRegex.containsMatchIn(normalizedTitle)) {
                    continue
                }
            }

            val bodyRegex = runCatching { Regex(rule.bodyRegex, RegexOption.IGNORE_CASE) }.getOrNull()
                ?: continue

            val match = bodyRegex.find(normalizedBody)
                ?: bodyRegex.find("$normalizedTitle $normalizedBody")
                ?: continue

            val rawAmount = match.groups[rule.amountGroupIndex]?.value ?: continue
            val parsedAmount = parseIndonesianNominal(rawAmount) ?: continue
            if (parsedAmount <= 0L) continue

            val rawMerchant = rule.merchantGroupIndex
                ?.let { idx -> match.groups[idx]?.value }
                ?.trim()
                ?.trimEnd('.', ',', ';')
                ?.ifBlank { null }
                ?: normalizedTitle.ifBlank { rule.name }

            val parsedBalance = rule.balanceGroupIndex
                ?.let { idx -> match.groups[idx]?.value }
                ?.let { parseIndonesianNominal(it) }

            val suggestedCategory = inferCategory(
                type = rule.transactionType,
                merchant = rawMerchant,
                fullText = "$normalizedTitle $normalizedBody",
                merchantRules = merchantRules
            )

            return ParseOutcome.Matched(
                rule = rule,
                type = rule.transactionType,
                amountIdr = parsedAmount,
                merchant = rawMerchant,
                balanceIdr = parsedBalance,
                suggestedCategorySlug = suggestedCategory,
                suggestedAccountSlug = rule.defaultAccountSlug
            )
        }

        return ParseOutcome.Unmatched("Teks notifikasi tidak cocok dengan ${candidateRules.size} pola regex untuk $packageName")
    }

    fun inferCategory(
        type: TransactionType,
        merchant: String,
        fullText: String,
        merchantRules: List<MerchantCategoryRuleEntity>
    ): String {
        if (type == TransactionType.INCOME) {
            val haystack = "$merchant $fullText".lowercase()
            return if (haystack.contains("cashback") || haystack.contains("refund")) {
                "refund"
            } else {
                "income"
            }
        }
        val haystack = "$merchant $fullText".lowercase()
        val sorted = merchantRules.sortedWith(compareBy<MerchantCategoryRuleEntity> { it.priority }.thenBy { it.id })
        for (rule in sorted) {
            if (haystack.contains(rule.keyword.lowercase())) {
                return rule.categorySlug
            }
        }
        if (Regex("""\b(transfer|bi-fast|kirim\s+uang|uang\s+keluar|kamu\s+kirim|mengirim)\b""").containsMatchIn(haystack)) {
            return "transfer"
        }
        return "other"
    }

    companion object {
        /**
         * Mengurai format nominal Indonesia & campuran:
         * "125.000", "125.000,00", "1,250,000.00", "Rp 50.000", "IDR 75,000"
         */
        fun parseIndonesianNominal(raw: String): Long? {
            var cleaned = raw
                .replace("Rp", "", ignoreCase = true)
                .replace("IDR", "", ignoreCase = true)
                .trim()
                .replace(Regex("[^0-9.,]"), "")

            if (cleaned.isEmpty()) return null

            // Hapus desimal di akhir seperti ",00" atau ".00"
            cleaned = when {
                cleaned.matches(Regex(".*,[0-9]{1,2}$")) -> cleaned.substringBeforeLast(',')
                cleaned.matches(Regex(".*\\.[0-9]{1,2}$")) && cleaned.count { it == '.' } == 1 && cleaned.substringAfterLast('.').length == 2 -> {
                    // Contoh "125000.00" atau "1,250,000.00"
                    cleaned.substringBeforeLast('.')
                }
                else -> cleaned
            }

            val digitsOnly = cleaned.replace(".", "").replace(",", "")
            return digitsOnly.toLongOrNull()
        }
    }
}
