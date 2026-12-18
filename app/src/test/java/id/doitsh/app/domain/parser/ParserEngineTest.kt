package id.doitsh.app.domain.parser

import com.google.common.truth.Truth.assertThat
import id.doitsh.app.core.database.entity.TransactionType
import id.doitsh.app.core.util.DeduplicationHasher
import id.doitsh.app.domain.command.CliAction
import id.doitsh.app.domain.command.CliCommandParser
import org.junit.Test

/**
 * Unit test komprehensif untuk ParserEngine, DeduplicationHasher, dan CliCommandParser.
 * Mencakup 25 contoh notifikasi realistis dari bank & e-wallet Indonesia (masuk & keluar).
 */
class ParserEngineTest {

    private val engine = ParserEngine()
    private val rules = DefaultSeedData.defaultParserRules()
    private val merchantRules = DefaultSeedData.defaultMerchantRules()

    private fun assertMatched(
        pkg: String,
        title: String,
        body: String,
        expectedType: TransactionType,
        expectedAmount: Long,
        expectedMerchantContains: String,
        expectedCategory: String,
        expectedBalance: Long? = null
    ) {
        val outcome = engine.parse(pkg, title, body, rules, merchantRules)
        assertThat(outcome).isInstanceOf(ParseOutcome.Matched::class.java)
        val matched = outcome as ParseOutcome.Matched
        assertThat(matched.type).isEqualTo(expectedType)
        assertThat(matched.amountIdr).isEqualTo(expectedAmount)
        assertThat(matched.merchant.lowercase()).contains(expectedMerchantContains.lowercase())
        assertThat(matched.suggestedCategorySlug).isEqualTo(expectedCategory)
        if (expectedBalance != null) {
            assertThat(matched.balanceIdr).isEqualTo(expectedBalance)
        }
    }

    @Test
    fun `01 BCA QRIS coffee shop expense`() = assertMatched(
        pkg = "com.bca",
        title = "BCA Mobile",
        body = "Pembayaran QRIS Rp 38.000 di KOPI KENANGAN SUDIRMAN. Saldo Rp 8.462.000",
        expectedType = TransactionType.EXPENSE,
        expectedAmount = 38_000L,
        expectedMerchantContains = "KOPI KENANGAN",
        expectedCategory = "food"
    )

    @Test
    fun `02 BCA transfer keluar ke penerima`() = assertMatched(
        pkg = "com.bca",
        title = "myBCA",
        body = "Transfer berhasil sebesar Rp 350.000,00 ke BUDI SANTOSO (Mandiri). Saldo Rp 8.112.000",
        expectedType = TransactionType.EXPENSE,
        expectedAmount = 350_000L,
        expectedMerchantContains = "BUDI SANTOSO",
        expectedCategory = "transfer"
    )

    @Test
    fun `03 BCA dana masuk gaji dengan saldo akhir`() = assertMatched(
        pkg = "com.bca",
        title = "BCA Mobile",
        body = "Dana masuk sebesar Rp 12.500.000 dari PT TEKNOLOGI NUSANTARA. Saldo Rp 20.612.000",
        expectedType = TransactionType.INCOME,
        expectedAmount = 12_500_000L,
        expectedMerchantContains = "PT TEKNOLOGI NUSANTARA",
        expectedCategory = "income",
        expectedBalance = 20_612_000L
    )

    @Test
    fun `04 Livin Mandiri pembayaran QRIS berhasil`() = assertMatched(
        pkg = "id.bmri.livin",
        title = "Livin' by Mandiri",
        body = "Transaksi QRIS Rp 62.500 di INDOMARET KEMANG berhasil. Saldo Rp 4.137.500",
        expectedType = TransactionType.EXPENSE,
        expectedAmount = 62_500L,
        expectedMerchantContains = "INDOMARET",
        expectedCategory = "food",
        expectedBalance = 4_137_500L
    )

    @Test
    fun `05 Livin Mandiri transfer masuk`() = assertMatched(
        pkg = "id.bmri.livin",
        title = "Livin' by Mandiri",
        body = "Transfer masuk sebesar Rp 1.200.000 dari REZA PRATAMA berhasil.",
        expectedType = TransactionType.INCOME,
        expectedAmount = 1_200_000L,
        expectedMerchantContains = "REZA PRATAMA",
        expectedCategory = "income"
    )

    @Test
    fun `06 BRImo pembayaran tagihan PLN`() = assertMatched(
        pkg = "id.co.bri.brimo",
        title = "BRImo",
        body = "Pembayaran Rp 254.000 ke PLN PASCABAYAR sukses dilakukan.",
        expectedType = TransactionType.EXPENSE,
        expectedAmount = 254_000L,
        expectedMerchantContains = "PLN",
        expectedCategory = "bills"
    )

    @Test
    fun `07 BRImo saldo bertambah dengan saldo akhir`() = assertMatched(
        pkg = "id.co.bri.brimo",
        title = "BRImo",
        body = "Saldo bertambah Rp 750.000 dari SITI AMINAH. Saldo akhir Rp 2.850.000",
        expectedType = TransactionType.INCOME,
        expectedAmount = 750_000L,
        expectedMerchantContains = "SITI AMINAH",
        expectedCategory = "income",
        expectedBalance = 2_850_000L
    )

    @Test
    fun `08 BNI Mobile debet Pertamina`() = assertMatched(
        pkg = "src.com.bni",
        title = "BNI Mobile Banking",
        body = "Transaksi debet Rp 150.000 di SPBU PERTAMINA GATSU berhasil.",
        expectedType = TransactionType.EXPENSE,
        expectedAmount = 150_000L,
        expectedMerchantContains = "PERTAMINA",
        expectedCategory = "transport"
    )

    @Test
    fun `09 BNI Mobile kredit masuk`() = assertMatched(
        pkg = "src.com.bni",
        title = "BNI Mobile Banking",
        body = "Transaksi kredit Rp 500.000 dari CASHBACK PROMO BNI.",
        expectedType = TransactionType.INCOME,
        expectedAmount = 500_000L,
        expectedMerchantContains = "CASHBACK",
        expectedCategory = "refund"
    )

    @Test
    fun `10 GoPay bayar GoFood`() = assertMatched(
        pkg = "com.gojek.app",
        title = "GoPay",
        body = "Kamu bayar Rp 47.000 untuk GoFood Warung Mbak Yanti!",
        expectedType = TransactionType.EXPENSE,
        expectedAmount = 47_000L,
        expectedMerchantContains = "GoFood",
        expectedCategory = "food"
    )

    @Test
    fun `11 GoPay topup masuk`() = assertMatched(
        pkg = "com.gojek.app",
        title = "GoPay",
        body = "Top up GoPay Rp 300.000 dari BCA Virtual Account berhasil!",
        expectedType = TransactionType.INCOME,
        expectedAmount = 300_000L,
        expectedMerchantContains = "BCA Virtual Account",
        expectedCategory = "income"
    )

    @Test
    fun `12 OVO bayar Apotek dengan sisa saldo`() = assertMatched(
        pkg = "ovo.id",
        title = "OVO",
        body = "Pembayaran sebesar Rp 89.000 di APOTEK K24 SENOPATI berhasil. Sisa saldo Rp 161.000",
        expectedType = TransactionType.EXPENSE,
        expectedAmount = 89_000L,
        expectedMerchantContains = "APOTEK K24",
        expectedCategory = "health",
        expectedBalance = 161_000L
    )

    @Test
    fun `13 OVO topup diterima`() = assertMatched(
        pkg = "ovo.id",
        title = "OVO",
        body = "Top up OVO Cash sebesar Rp 200.000 dari Mandiri VA berhasil.",
        expectedType = TransactionType.INCOME,
        expectedAmount = 200_000L,
        expectedMerchantContains = "Mandiri VA",
        expectedCategory = "income"
    )

    @Test
    fun `14 DANA bayar langganan Spotify`() = assertMatched(
        pkg = "id.dana",
        title = "DANA",
        body = "Bayar Rp 54.990 ke SPOTIFY INDONESIA berhasil",
        expectedType = TransactionType.EXPENSE,
        expectedAmount = 54_990L,
        expectedMerchantContains = "SPOTIFY",
        expectedCategory = "entertainment"
    )

    @Test
    fun `15 DANA terima saldo masuk`() = assertMatched(
        pkg = "id.dana",
        title = "DANA",
        body = "Kamu menerima saldo DANA Rp 175.000 dari ANDI WIJAYA!",
        expectedType = TransactionType.INCOME,
        expectedAmount = 175_000L,
        expectedMerchantContains = "ANDI WIJAYA",
        expectedCategory = "income"
    )

    @Test
    fun `16 ShopeePay belanja marketplace`() = assertMatched(
        pkg = "com.shopee.id",
        title = "ShopeePay",
        body = "Pembayaran ShopeePay sebesar Rp 199.000 di Shopee Official Store berhasil",
        expectedType = TransactionType.EXPENSE,
        expectedAmount = 199_000L,
        expectedMerchantContains = "Shopee",
        expectedCategory = "shopping"
    )

    @Test
    fun `17 LinkAja bayar tiket KAI`() = assertMatched(
        pkg = "com.telkom.mwallet",
        title = "LinkAja",
        body = "Transaksi LinkAja Rp 85.000 di KAI ACCESS sukses",
        expectedType = TransactionType.EXPENSE,
        expectedAmount = 85_000L,
        expectedMerchantContains = "KAI ACCESS",
        expectedCategory = "transport"
    )

    @Test
    fun `18 Grab via OVO perjalanan GrabCar`() = assertMatched(
        pkg = "com.grabtaxi.passenger",
        title = "Grab",
        body = "Total pembayaran Rp 42.000 untuk GrabCar Stasiun Gambir via OVO",
        expectedType = TransactionType.EXPENSE,
        expectedAmount = 42_000L,
        expectedMerchantContains = "GrabCar",
        expectedCategory = "transport"
    )

    @Test
    fun `19 BCA uang keluar BI-FAST ke e-wallet`() = assertMatched(
        pkg = "com.bca",
        title = "myBCA",
        body = "Uang keluar Rp 300.000 ke GOPAY 081234567890. Saldo Rp 8.200.000",
        expectedType = TransactionType.EXPENSE,
        expectedAmount = 300_000L,
        expectedMerchantContains = "GOPAY",
        expectedCategory = "transfer",
        expectedBalance = 8_200_000L
    )

    @Test
    fun `20 Livin Mandiri uang keluar transfer BI-FAST`() = assertMatched(
        pkg = "id.bmri.livin",
        title = "Livin' by Mandiri",
        body = "Uang keluar Rp 450.000 untuk Transfer BI-FAST ke SITI RAHMA berhasil. Saldo Rp 3.750.000",
        expectedType = TransactionType.EXPENSE,
        expectedAmount = 450_000L,
        expectedMerchantContains = "SITI RAHMA",
        expectedCategory = "transfer",
        expectedBalance = 3_750_000L
    )

    @Test
    fun `21 SeaBank transfer keluar ke BCA`() = assertMatched(
        pkg = "id.co.bankbkemobile.digitalbank",
        title = "SeaBank",
        body = "Transfer keluar Rp 400.000 ke BCA a.n. BUDI SANTOSO berhasil.",
        expectedType = TransactionType.EXPENSE,
        expectedAmount = 400_000L,
        expectedMerchantContains = "BUDI SANTOSO",
        expectedCategory = "transfer"
    )

    @Test
    fun `22 Bank Jago kirim uang keluar`() = assertMatched(
        pkg = "com.jago.digitalBanking",
        title = "Jago",
        body = "Kamu kirim Rp 250.000 ke RINA SARI berhasil.",
        expectedType = TransactionType.EXPENSE,
        expectedAmount = 250_000L,
        expectedMerchantContains = "RINA SARI",
        expectedCategory = "transfer"
    )

    @Test
    fun `23 BSI BYOND transfer keluar`() = assertMatched(
        pkg = "com.bsm.activity2",
        title = "BYOND by BSI",
        body = "Transfer berhasil Rp 200.000 ke MUHAMMAD RIZKI.",
        expectedType = TransactionType.EXPENSE,
        expectedAmount = 200_000L,
        expectedMerchantContains = "MUHAMMAD RIZKI",
        expectedCategory = "transfer"
    )

    @Test
    fun `24 blu by BCA Digital uang keluar`() = assertMatched(
        pkg = "com.bcadigital.blu",
        title = "blu",
        body = "Uang keluar Rp 175.000 ke AGUS SETIAWAN berhasil.",
        expectedType = TransactionType.EXPENSE,
        expectedAmount = 175_000L,
        expectedMerchantContains = "AGUS SETIAWAN",
        expectedCategory = "transfer"
    )

    @Test
    fun `25 OCTO Mobile CIMB transfer BI-FAST`() = assertMatched(
        pkg = "id.co.cimbniaga.mobile.android",
        title = "OCTO Mobile",
        body = "Transfer BI-FAST Rp 600.000 ke BNI a.n. DEWI LESTARI berhasil.",
        expectedType = TransactionType.EXPENSE,
        expectedAmount = 600_000L,
        expectedMerchantContains = "DEWI LESTARI",
        expectedCategory = "transfer"
    )

    @Test
    fun `26 GoPay kirim uang ke rekening bank`() = assertMatched(
        pkg = "com.gojek.app",
        title = "GoPay",
        body = "Rp50.000 udah dikirim ke BCA ALREZA MARIFATUL AMROR.",
        expectedType = TransactionType.EXPENSE,
        expectedAmount = 50_000L,
        expectedMerchantContains = "BCA ALREZA MARIFATUL AMROR",
        expectedCategory = "transfer"
    )

    @Test
    fun `27 BCA Financial Diary pengeluaran`() = assertMatched(
        pkg = "com.bca",
        title = "BCA mobile",
        body = "BCA mobile: Financial Diary: Pengeluaran sebesar IDR 100,000.00 di kategori Transfer Rekening.",
        expectedType = TransactionType.EXPENSE,
        expectedAmount = 100_000L,
        expectedMerchantContains = "Transfer Rekening",
        expectedCategory = "transfer"
    )

    @Test
    fun `28 Bank Jago membayar merchant`() {
        assertMatched(
            pkg = "com.jago.digitalBanking",
            title = "Jago",
            body = "Jago: Kamu telah membayar Rp 30.000 ke Mie ayam pakde. Butuh bantuan? Silakan Tanya Jago di 1500 746.",
            expectedType = TransactionType.EXPENSE,
            expectedAmount = 30_000L,
            expectedMerchantContains = "Mie ayam pakde",
            expectedCategory = "other"
        )
        val matched = engine.parse(
            "com.jago.digitalBanking",
            "Jago",
            "Jago: Kamu telah membayar Rp 30.000 ke Mie ayam pakde. Butuh bantuan? Silakan Tanya Jago di 1500 746.",
            rules,
            merchantRules
        ) as ParseOutcome.Matched
        assertThat(matched.merchant).isEqualTo("Mie ayam pakde")
    }

    @Test
    fun `29 SeaBank pembayaran QRIS tanpa prefix Rp`() = assertMatched(
        pkg = "id.co.bankbkemobile.digitalbank",
        title = "SeaBank",
        body = "Pembayaran QRIS untuk CEMILLY sebesar 15.000 telah berhasil.",
        expectedType = TransactionType.EXPENSE,
        expectedAmount = 15_000L,
        expectedMerchantContains = "CEMILLY",
        expectedCategory = "other"
    )

    @Test
    fun `promo notification without amount is marked unmatched`() {
        val outcome = engine.parse(
            packageName = "com.gojek.app",
            title = "Promo GoFood!",
            body = "Diskon ongkir spesial hari ini khusus untuk kamu!",
            rules = rules,
            merchantRules = merchantRules
        )
        assertThat(outcome).isInstanceOf(ParseOutcome.Unmatched::class.java)
    }

    @Test
    fun `deduplication hash is identical within 2 minute window`() {
        val baseTime = 1_700_000_040_000L // Di dalam bucket 2 menit yang sama
        val h1 = DeduplicationHasher.computeHash("com.bca", "BCA", "Pembayaran QRIS Rp 25.000 di Warteg", baseTime)
        val h2 = DeduplicationHasher.computeHash("com.bca", "BCA", "Pembayaran QRIS Rp 25.000 di Warteg", baseTime + 30_000L)
        val h3 = DeduplicationHasher.computeHash("com.bca", "BCA", "Pembayaran QRIS Rp 25.000 di Warteg", baseTime + 180_000L)

        assertThat(h1).isEqualTo(h2)
        assertThat(h1).isNotEqualTo(h3)
    }

    @Test
    fun `cli parser parses add, rm, and budget set commands`() {
        val add = CliCommandParser.parse("add -50000 makan siang #food @bca") as CliAction.AddTransaction
        assertThat(add.type).isEqualTo(TransactionType.EXPENSE)
        assertThat(add.amountIdr).isEqualTo(50_000L)
        assertThat(add.note).isEqualTo("makan siang")
        assertThat(add.categorySlug).isEqualTo("food")
        assertThat(add.accountSlug).isEqualTo("bca")

        val rm = CliCommandParser.parse("rm 12") as CliAction.RemoveTransaction
        assertThat(rm.id).isEqualTo(12L)

        val budget = CliCommandParser.parse("budget set food 1500000") as CliAction.SetBudget
        assertThat(budget.categorySlug).isEqualTo("food")
        assertThat(budget.limitIdr).isEqualTo(1_500_000L)
    }
}
