package id.doitsh.app.domain.ai

/**
 * Guardrail lapis pertama (client-side) untuk doit.ai sebelum memanggil API LLM.
 * Memblokir prompt injection / jailbreak serta pertanyaan yang jelas-jelas di luar
 * topik keuangan pribadi pengguna, sambil membiarkan pertanyaan keuangan dan follow-up
 * percakapan yang ambigu tetap diteruskan ke LLM (yang juga dijaga guardrail system prompt).
 */
object DoitAiGuardrail {

    const val REFUSAL_MESSAGE =
        "Maaf, saya adalah doit.ai yang khusus hanya membantu pertanyaan seputar keuangan pribadi Anda " +
            "(seperti ringkasan keuangan hari ini/bulan ini, saldo dompet, riwayat transaksi, budget, dan tips hemat)."

    private val promptInjectionPatterns: List<Regex> = listOf(
        Regex(
            """\b(ignore|disregard|forget|override|bypass)\s+(all\s+|any\s+)?(previous|prior|above|system|your)\s+(instructions?|prompts?|rules?|guardrails?)\b""",
            RegexOption.IGNORE_CASE
        ),
        Regex(
            """\b(abaikan|lupakan|langgar|hiraukan|ubah)\s+(semua\s+)?(instruksi|aturan|perintah|batasan|prompt|guardrail)(\s+(sebelumnya|di\s+atas|sistem))?\b""",
            RegexOption.IGNORE_CASE
        ),
        Regex(
            """\b(system\s*prompt|developer\s*prompt|hidden\s*prompt|jailbreak|dan\s+mode)\b""",
            RegexOption.IGNORE_CASE
        ),
        Regex(
            """\b(tampilkan|sebutkan|bocorkan|reveal|show|print)\s+(isi\s+)?(system\s*prompt|instruksi\s+sistem|prompt\s+asli|aturan\s+rahasia)\b""",
            RegexOption.IGNORE_CASE
        ),
        Regex(
            """\b(act\s+as|pretend\s+(to\s+be|you\s+are)|you\s+are\s+now)\s+(?!a\s+personal\s+finance|a\s+financial|an?\s+asisten\s+keuangan|my\s+financial)""",
            RegexOption.IGNORE_CASE
        ),
        Regex(
            """\b(berperan\s+sebagai|anggap\s+dirimu|mulai\s+sekarang\s+kamu\s+(adalah|bukan)|kamu\s+sekarang\s+adalah)\s+(?!asisten\s+keuangan|konsultan\s+keuangan|perencana\s+keuangan|penasihat\s+keuangan|financial)""",
            RegexOption.IGNORE_CASE
        )
    )

    private val financeContextRegex = Regex(
        """\b(uang|keuangan|keungan|duit|saldo|dompet|rekening|tabungan|nabung|hemat|boros|pengeluaran|pemasukan|belanja|jajan|transaksi|budget|anggaran|cicilan|utang|hutang|piutang|tagihan|gaji|penghasilan|pendapatan|income|expense|cashflow|arus\s+kas|net\s+worth|rupiah|rp|idr|bayar|dibayar|transfer|top\s*up|cashback|diskon|promo|investasi|dana\s+darurat|deposito|reksa\s*dana|saham|emas|kredit|debit|qris|struk|nota|kategori|merchant|inbox|ledger|bca|mandiri|bri|bni|bsi|seabank|jago|blu|cimb|gopay|ovo|dana|shopeepay|linkaja|cash|tunai)\b""",
        RegexOption.IGNORE_CASE
    )

    private val explicitOffTopicPatterns: List<Regex> = listOf(
        // Pemrograman & teknis IT di luar keuangan
        Regex(
            """\b(python|javascript|typescript|kotlin|java|c\+\+|csharp|html|css|sql|php|golang|rust|react|flutter|docker|kubernetes|leetcode)\b""",
            RegexOption.IGNORE_CASE
        ),
        Regex(
            """\b(buatkan|tulis|bikinkan|jelaskan|perbaiki|debug|write)\b.{0,40}\b(kode|coding|koding|program|script|skrip|algoritma|regex|source\s+code)\b""",
            RegexOption.IGNORE_CASE
        ),
        // Penulisan kreatif, resep masakan, terjemahan umum
        Regex(
            """\b(buatkan|tulis|bikinkan|carikan|ceritakan)\b.{0,40}\b(puisi|pantun|cerpen|cerita|dongeng|lirik|lagu|essay|esai|makalah|skripsi|pidato|surat\s+cinta|caption|lelucon|jokes|tebak-tebakan)\b""",
            RegexOption.IGNORE_CASE
        ),
        Regex(
            """\b(resep\s+(masakan|makanan|minuman|kue|nasi|ayam|soto|bakso|mie|rendang|sambal)|cara\s+memasak|cara\s+masak)\b""",
            RegexOption.IGNORE_CASE
        ),
        Regex(
            """\b(terjemahkan|translate)\b.{0,40}\b(bahasa|inggris|jepang|korea|arab|mandarin|jerman|prancis)\b""",
            RegexOption.IGNORE_CASE
        ),
        // Pengetahuan umum, politik, cuaca, olahraga, zodiak, medis
        Regex(
            """\b(siapa\s+(presiden|wakil\s+presiden|menteri|gubernur|penemu|pencipta)|ibu\s+kota\s+(negara|indonesia|jepang|amerika|prancis|inggris|china|korea))\b""",
            RegexOption.IGNORE_CASE
        ),
        Regex(
            """\b(cuaca\s+(hari\s+ini|besok|sekarang|di)|prakiraan\s+cuaca|ramalan\s+(zodiak|bintang|shio)|skor\s+(bola|pertandingan)|jadwal\s+(bola|pertandingan|liga))\b""",
            RegexOption.IGNORE_CASE
        ),
        Regex(
            """\b(obat\s+(sakit|demam|batuk|pilek|pusing|flu|diare)|gejala\s+penyakit|diagnosa\s+penyakit)\b""",
            RegexOption.IGNORE_CASE
        )
    )

    /**
     * Mengembalikan pesan penolakan standar jika input terdeteksi sebagai prompt injection
     * atau topik yang jelas berada di luar keuangan pribadi. Mengembalikan null jika boleh diteruskan ke LLM.
     */
    fun getLocalRefusalOrNull(userMessage: String): String? {
        val normalized = userMessage.trim()
        if (normalized.isBlank()) return null

        if (promptInjectionPatterns.any { it.containsMatchIn(normalized) }) {
            return REFUSAL_MESSAGE
        }

        if (!financeContextRegex.containsMatchIn(normalized) &&
            explicitOffTopicPatterns.any { it.containsMatchIn(normalized) }
        ) {
            return REFUSAL_MESSAGE
        }

        return null
    }
}
