package id.doitsh.app.core.util

import java.text.NumberFormat
import java.time.Instant
import java.time.YearMonth
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

object CurrencyFormatter {
    private val indonesiaLocale = Locale("id", "ID")
    private val formatterThreadLocal: ThreadLocal<NumberFormat> = ThreadLocal.withInitial {
        NumberFormat.getCurrencyInstance(indonesiaLocale).apply {
            maximumFractionDigits = 0
            minimumFractionDigits = 0
        }
    }

    fun formatIdr(amountIdr: Long, showPlusSign: Boolean = false): String {
        val formatter = formatterThreadLocal.get()!!
        val absFormatted = formatter.format(kotlin.math.abs(amountIdr)).replace("Rp", "Rp ")
            .replace("  ", " ")
        return when {
            amountIdr < 0 -> "-$absFormatted"
            showPlusSign && amountIdr > 0 -> "+$absFormatted"
            else -> absFormatted
        }
    }

    fun formatCompactIdr(amountIdr: Long): String {
        val abs = kotlin.math.abs(amountIdr)
        val prefix = if (amountIdr < 0) "-" else ""
        return when {
            abs >= 1_000_000_000L -> "${prefix}Rp %.1fM".format(indonesiaLocale, abs / 1_000_000_000.0)
            abs >= 1_000_000L -> "${prefix}Rp %.1fjt".format(indonesiaLocale, abs / 1_000_000.0)
            abs >= 1_000L -> "${prefix}Rp ${abs / 1_000}rb"
            else -> "${prefix}Rp $abs"
        }
    }
}

object DateTimeUtil {
    private val zone: ZoneId = ZoneId.systemDefault()
    private val timeFmt = DateTimeFormatter.ofPattern("HH:mm", Locale("id", "ID"))
    private val dateTimeFmt = DateTimeFormatter.ofPattern("dd MMM HH:mm", Locale("id", "ID"))
    private val isoDateFmt = DateTimeFormatter.ofPattern("yyyy-MM-dd", Locale.US)

    fun formatTime(epochMs: Long): String =
        Instant.ofEpochMilli(epochMs).atZone(zone).format(timeFmt)

    fun formatDateTime(epochMs: Long): String =
        Instant.ofEpochMilli(epochMs).atZone(zone).format(dateTimeFmt)

    fun formatIsoDate(epochMs: Long): String =
        Instant.ofEpochMilli(epochMs).atZone(zone).format(isoDateFmt)

    fun currentYearMonth(): String = YearMonth.now(zone).toString()

    fun startOfTodayEpochMs(): Long =
        java.time.LocalDate.now(zone).atStartOfDay(zone).toInstant().toEpochMilli()

    fun startOfWeekEpochMs(): Long =
        java.time.LocalDate.now(zone)
            .with(java.time.temporal.TemporalAdjusters.previousOrSame(java.time.DayOfWeek.MONDAY))
            .atStartOfDay(zone).toInstant().toEpochMilli()

    fun startOfMonthEpochMs(): Long =
        java.time.LocalDate.now(zone).withDayOfMonth(1).atStartOfDay(zone).toInstant().toEpochMilli()
}
