package id.doitsh.app.domain.ai

import id.doitsh.app.core.database.entity.AccountEntity
import id.doitsh.app.core.database.entity.BudgetEntity
import id.doitsh.app.core.database.entity.TransactionEntity
import id.doitsh.app.core.database.entity.TransactionType
import id.doitsh.app.core.util.CurrencyFormatter
import java.time.DayOfWeek
import java.time.Instant
import java.time.YearMonth
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.temporal.TemporalAdjusters
import java.util.Locale

object DoitAiContextBuilder {

    private val indonesiaLocale = Locale("id", "ID")
    private val fullDateFormatter = DateTimeFormatter.ofPattern("EEEE, dd MMMM yyyy", indonesiaLocale)
    private val isoDateFormatter = DateTimeFormatter.ofPattern("yyyy-MM-dd", Locale.US)
    private val timeFormatter = DateTimeFormatter.ofPattern("HH:mm", indonesiaLocale)
    private val isoDateTimeFormatter = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm", Locale.US)

    private const val MAX_TODAY_TRANSACTIONS = 40
    private const val MAX_RECENT_TRANSACTIONS = 25

    fun buildLedgerSummary(
        nowMs: Long,
        accounts: List<AccountEntity>,
        allTransactions: List<TransactionEntity>,
        monthBudgets: List<BudgetEntity>,
        pendingNotificationCount: Int,
        zoneId: ZoneId = ZoneId.systemDefault()
    ): String {
        val nowZoned = Instant.ofEpochMilli(nowMs).atZone(zoneId)
        val todayDate = nowZoned.toLocalDate()
        val yesterdayDate = todayDate.minusDays(1)
        val weekStartDate = todayDate.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
        val monthStartDate = todayDate.withDayOfMonth(1)

        val todayStartMs = todayDate.atStartOfDay(zoneId).toInstant().toEpochMilli()
        val tomorrowStartMs = todayDate.plusDays(1).atStartOfDay(zoneId).toInstant().toEpochMilli()
        val yesterdayStartMs = yesterdayDate.atStartOfDay(zoneId).toInstant().toEpochMilli()
        val weekStartMs = weekStartDate.atStartOfDay(zoneId).toInstant().toEpochMilli()
        val monthStartMs = monthStartDate.atStartOfDay(zoneId).toInstant().toEpochMilli()

        val accountById = accounts.associateBy { it.id }
        val sortedTx = allTransactions.sortedWith(
            compareByDescending<TransactionEntity> { it.timestampEpochMs }
                .thenByDescending { it.id }
        )

        val todayTx = sortedTx.filter { it.timestampEpochMs in todayStartMs until tomorrowStartMs }
        val yesterdayTx = sortedTx.filter { it.timestampEpochMs in yesterdayStartMs until todayStartMs }
        val weekTx = sortedTx.filter { it.timestampEpochMs in weekStartMs until tomorrowStartMs }
        val monthTx = sortedTx.filter { it.timestampEpochMs in monthStartMs until tomorrowStartMs }

        val todayIncome = todayTx.filter { it.type == TransactionType.INCOME }.sumOf { it.amountIdr }
        val todayExpense = todayTx.filter { it.type == TransactionType.EXPENSE }.sumOf { it.amountIdr }
        val yesterdayIncome = yesterdayTx.filter { it.type == TransactionType.INCOME }.sumOf { it.amountIdr }
        val yesterdayExpense = yesterdayTx.filter { it.type == TransactionType.EXPENSE }.sumOf { it.amountIdr }
        val weekIncome = weekTx.filter { it.type == TransactionType.INCOME }.sumOf { it.amountIdr }
        val weekExpense = weekTx.filter { it.type == TransactionType.EXPENSE }.sumOf { it.amountIdr }
        val monthIncome = monthTx.filter { it.type == TransactionType.INCOME }.sumOf { it.amountIdr }
        val monthExpense = monthTx.filter { it.type == TransactionType.EXPENSE }.sumOf { it.amountIdr }

        val totalNetWorth = accounts.sumOf { it.balanceIdr }
        val yearMonthStr = YearMonth.from(todayDate).toString()

        return buildString {
            appendLine("=== WAKTU SAAT INI ===")
            appendLine("Tanggal Hari Ini: ${nowZoned.format(fullDateFormatter)} (${todayDate.format(isoDateFormatter)})")
            appendLine("Waktu Saat Ini: ${nowZoned.format(timeFormatter)}")
            appendLine("Periode Bulan Ini: $yearMonthStr")
            appendLine()

            appendLine("=== RINGKASAN SALDO ===")
            appendLine("Total Net Worth: ${CurrencyFormatter.formatIdr(totalNetWorth)}")
            appendLine("Notifikasi Pending di Inbox (belum disetujui): $pendingNotificationCount")
            appendLine()

            appendLine("=== KEUANGAN HARI INI (${todayDate.format(isoDateFormatter)}) ===")
            appendLine("Pemasukan Hari Ini: ${CurrencyFormatter.formatIdr(todayIncome)}")
            appendLine("Pengeluaran Hari Ini: ${CurrencyFormatter.formatIdr(todayExpense)}")
            appendLine("Arus Kas Bersih Hari Ini: ${CurrencyFormatter.formatIdr(todayIncome - todayExpense, showPlusSign = true)}")
            appendLine("Jumlah Transaksi Hari Ini: ${todayTx.size}")
            val todayExpenseByCat = todayTx
                .filter { it.type == TransactionType.EXPENSE }
                .groupBy { it.categorySlug }
                .mapValues { (_, list) -> list.sumOf { it.amountIdr } }
                .entries
                .sortedByDescending { it.value }
            if (todayExpenseByCat.isNotEmpty()) {
                val catSummary = todayExpenseByCat.joinToString(", ") { (cat, sum) ->
                    "#${sanitize(cat)}: ${CurrencyFormatter.formatIdr(sum)}"
                }
                appendLine("Pengeluaran Hari Ini per Kategori: $catSummary")
            }
            appendLine("Daftar Transaksi Hari Ini:")
            if (todayTx.isEmpty()) {
                appendLine("- Belum ada transaksi tercatat hari ini.")
            } else {
                todayTx.take(MAX_TODAY_TRANSACTIONS).forEach { tx ->
                    val time = Instant.ofEpochMilli(tx.timestampEpochMs).atZone(zoneId).format(timeFormatter)
                    val sign = if (tx.type == TransactionType.INCOME) "+" else "-"
                    val accSlug = accountById[tx.accountId]?.slug ?: "unknown"
                    appendLine(
                        "- $time | $sign${CurrencyFormatter.formatIdr(tx.amountIdr)} | ${sanitize(tx.merchantOrNote)} | #${sanitize(tx.categorySlug)} | @${sanitize(accSlug)}"
                    )
                }
                if (todayTx.size > MAX_TODAY_TRANSACTIONS) {
                    appendLine("- ...dan ${todayTx.size - MAX_TODAY_TRANSACTIONS} transaksi hari ini lainnya.")
                }
            }
            appendLine()

            appendLine("=== KEUANGAN KEMARIN (${yesterdayDate.format(isoDateFormatter)}) ===")
            appendLine(
                "Pemasukan Kemarin: ${CurrencyFormatter.formatIdr(yesterdayIncome)} | " +
                    "Pengeluaran Kemarin: ${CurrencyFormatter.formatIdr(yesterdayExpense)} | " +
                    "Jumlah Transaksi: ${yesterdayTx.size}"
            )
            appendLine()

            appendLine("=== KEUANGAN MINGGU INI (sejak ${weekStartDate.format(isoDateFormatter)}) ===")
            appendLine("Pemasukan Minggu Ini: ${CurrencyFormatter.formatIdr(weekIncome)}")
            appendLine("Pengeluaran Minggu Ini: ${CurrencyFormatter.formatIdr(weekExpense)}")
            appendLine("Arus Kas Bersih Minggu Ini: ${CurrencyFormatter.formatIdr(weekIncome - weekExpense, showPlusSign = true)}")
            appendLine("Jumlah Transaksi Minggu Ini: ${weekTx.size}")
            appendLine()

            appendLine("=== KEUANGAN BULAN INI ($yearMonthStr) ===")
            appendLine("Pemasukan Bulan Ini: ${CurrencyFormatter.formatIdr(monthIncome)}")
            appendLine("Pengeluaran Bulan Ini: ${CurrencyFormatter.formatIdr(monthExpense)}")
            appendLine("Arus Kas Bersih Bulan Ini: ${CurrencyFormatter.formatIdr(monthIncome - monthExpense, showPlusSign = true)}")
            appendLine("Jumlah Transaksi Bulan Ini: ${monthTx.size}")
            val monthExpenseByCat = monthTx
                .filter { it.type == TransactionType.EXPENSE }
                .groupBy { it.categorySlug }
                .mapValues { (_, list) -> list.sumOf { it.amountIdr } }
                .entries
                .sortedByDescending { it.value }
            if (monthExpenseByCat.isNotEmpty()) {
                appendLine("Pengeluaran per Kategori Bulan Ini:")
                monthExpenseByCat.forEach { (cat, sum) ->
                    val pct = if (monthExpense > 0L) ((sum * 100.0) / monthExpense).toInt() else 0
                    appendLine("- #${sanitize(cat)}: ${CurrencyFormatter.formatIdr(sum)} ($pct%)")
                }
            }
            appendLine()

            appendLine("=== BUDGET BULAN INI ($yearMonthStr) ===")
            if (monthBudgets.isEmpty()) {
                appendLine("- Belum ada budget yang diatur bulan ini.")
            } else {
                val monthSpentByCat = monthTx
                    .filter { it.type == TransactionType.EXPENSE }
                    .groupBy { it.categorySlug.lowercase() }
                    .mapValues { (_, list) -> list.sumOf { it.amountIdr } }
                monthBudgets.forEach { budget ->
                    val spent = monthSpentByCat[budget.categorySlug.lowercase()] ?: 0L
                    val pct = if (budget.limitIdr > 0L) ((spent * 100.0) / budget.limitIdr).toInt() else 0
                    val remaining = budget.limitIdr - spent
                    appendLine(
                        "- #${sanitize(budget.categorySlug)}: terpakai ${CurrencyFormatter.formatIdr(spent)} / " +
                            "limit ${CurrencyFormatter.formatIdr(budget.limitIdr)} ($pct%, sisa ${CurrencyFormatter.formatIdr(remaining)})"
                    )
                }
            }
            appendLine()

            appendLine("=== SALDO DOMPET & REKENING ===")
            if (accounts.isEmpty()) {
                appendLine("- Belum ada akun.")
            } else {
                accounts.forEach { acc ->
                    appendLine("- @${sanitize(acc.slug)} (${sanitize(acc.name)}, ${acc.type.name}): ${CurrencyFormatter.formatIdr(acc.balanceIdr)}")
                }
            }
            appendLine()

            appendLine("=== RIWAYAT TRANSAKSI TERBARU (maks $MAX_RECENT_TRANSACTIONS) ===")
            if (sortedTx.isEmpty()) {
                appendLine("- Belum ada transaksi tercatat.")
            } else {
                sortedTx.take(MAX_RECENT_TRANSACTIONS).forEach { tx ->
                    val dt = Instant.ofEpochMilli(tx.timestampEpochMs).atZone(zoneId).format(isoDateTimeFormatter)
                    val sign = if (tx.type == TransactionType.INCOME) "+" else "-"
                    val accSlug = accountById[tx.accountId]?.slug ?: "unknown"
                    appendLine(
                        "- $dt | $sign${CurrencyFormatter.formatIdr(tx.amountIdr)} | ${sanitize(tx.merchantOrNote)} | #${sanitize(tx.categorySlug)} | @${sanitize(accSlug)}"
                    )
                }
            }
        }.trimEnd()
    }

    private fun sanitize(raw: String): String =
        raw.replace(Regex("[\\r\\n\\t]+"), " ")
            .replace("|", "/")
            .trim()
            .take(80)
}
