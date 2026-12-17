package id.doitsh.app.domain.command

import id.doitsh.app.core.database.entity.TransactionType

sealed interface CliAction {
    data class AddTransaction(
        val type: TransactionType,
        val amountIdr: Long,
        val note: String,
        val categorySlug: String,
        val accountSlug: String?
    ) : CliAction

    data class RemoveTransaction(val id: Long) : CliAction

    data class Navigate(val route: String, val filterArg: String? = null) : CliAction

    data class SetBudget(val categorySlug: String, val limitIdr: Long) : CliAction

    data object ShowHelp : CliAction
    data object ClearConsole : CliAction
    data class Unknown(val raw: String, val hint: String) : CliAction
}

object CliCommandParser {

    fun parse(input: String): CliAction {
        val trimmed = input.trim()
        if (trimmed.isEmpty()) return CliAction.Unknown("", "Ketik 'help' untuk daftar perintah.")

        val tokens = trimmed.split(Regex("\\s+"))
        return when (tokens[0].lowercase()) {
            "help", "?" -> CliAction.ShowHelp
            "clear", "cls" -> CliAction.ClearConsole
            "home", "status" -> CliAction.Navigate("home")
            "scan", "camera", "struk" -> CliAction.Navigate("scan")
            "profile", "whoami" -> CliAction.Navigate("profile")
            "review", "inbox" -> CliAction.Navigate("review")
            "rules" -> CliAction.Navigate("rules")
            "settings", "config" -> CliAction.Navigate("settings")

            "ls" -> {
                val filter = tokens.drop(1).firstOrNull()?.lowercase()
                CliAction.Navigate("ls", filterArg = filter)
            }

            "report" -> {
                val period = tokens.drop(1).firstOrNull()?.lowercase() ?: "--month"
                CliAction.Navigate("report", filterArg = period)
            }

            "budget" -> parseBudget(tokens.drop(1))

            "rm", "del" -> {
                val id = tokens.getOrNull(1)?.toLongOrNull()
                if (id != null && id > 0) {
                    CliAction.RemoveTransaction(id)
                } else {
                    CliAction.Unknown(trimmed, "Format: rm <id_transaksi>. Contoh: rm 12")
                }
            }

            "add" -> parseAdd(tokens.drop(1), trimmed)

            else -> CliAction.Unknown(trimmed, "Perintah '${tokens[0]}' tidak dikenal. Ketik 'help'.")
        }
    }

    private fun parseBudget(args: List<String>): CliAction {
        if (args.isEmpty()) return CliAction.Navigate("budget")
        if (args[0].equals("set", ignoreCase = true) && args.size >= 3) {
            val cat = args[1].removePrefix("#").lowercase()
            val limit = args[2].replace(".", "").replace(",", "").toLongOrNull()
            if (limit != null && limit > 0) {
                return CliAction.SetBudget(cat, limit)
            }
            return CliAction.Unknown("budget ${args.joinToString(" ")}", "Nominal tidak valid. Contoh: budget set food 1500000")
        }
        return CliAction.Navigate("budget")
    }

    private fun parseAdd(args: List<String>, raw: String): CliAction {
        if (args.isEmpty()) {
            return CliAction.Unknown(raw, "Format: add -50000 makan siang #food @bca")
        }

        val amountToken = args[0]
        val isIncome = amountToken.startsWith("+")
        val type = if (isIncome) TransactionType.INCOME else TransactionType.EXPENSE
        val cleanAmount = amountToken.removePrefix("+").removePrefix("-").replace(".", "").replace(",", "")
        val amountIdr = cleanAmount.toLongOrNull()

        if (amountIdr == null || amountIdr <= 0L) {
            return CliAction.Unknown(raw, "Nominal harus angka positif (contoh: -50000 atau +2500000)")
        }

        var categorySlug = if (isIncome) "income" else "other"
        var accountSlug: String? = null
        val noteParts = mutableListOf<String>()

        for (token in args.drop(1)) {
            when {
                token.startsWith("#") && token.length > 1 -> categorySlug = token.substring(1).lowercase()
                token.startsWith("@") && token.length > 1 -> accountSlug = token.substring(1).lowercase()
                else -> noteParts.add(token)
            }
        }

        val note = noteParts.joinToString(" ").ifBlank {
            if (isIncome) "Pemasukan manual" else "Pengeluaran manual"
        }

        return CliAction.AddTransaction(
            type = type,
            amountIdr = amountIdr,
            note = note,
            categorySlug = categorySlug,
            accountSlug = accountSlug
        )
    }

    val HELP_TEXT = """
        doit.sh CLI — Perintah Tersedia:
        ───────────────────────────────────────────
        add -50000 makan siang #food     Catat pengeluaran (opsional @akun)
        add +2500000 gaji #income @bca   Catat pemasukan ke akun BCA
        ls [--today|--week|--month]      Lihat daftar transaksi
        rm <id>                          Hapus transaksi & kembalikan saldo
        report [--day|--week|--month]    Lihat ringkasan + ASCII chart
        budget                           Lihat status budget bulan ini
        budget set <kategori> <nominal>  Set limit budget bulanan
        scan                             Buka kamera Scan Struk (ML Kit + DeepSeek)
        review                           Buka inbox notifikasi pending
        profile                          Ganti nama profil & menu konfigurasi
        rules                            Kelola parser regex & whitelist
        settings                         Pengaturan terminal & privasi
        clear                            Bersihkan output log terminal
    """.trimIndent()
}
