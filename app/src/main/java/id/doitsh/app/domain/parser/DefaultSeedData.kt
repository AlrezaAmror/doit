package id.doitsh.app.domain.parser

import id.doitsh.app.core.database.entity.AccountEntity
import id.doitsh.app.core.database.entity.AccountType
import id.doitsh.app.core.database.entity.CategoryEntity
import id.doitsh.app.core.database.entity.MerchantCategoryRuleEntity
import id.doitsh.app.core.database.entity.ParserRuleEntity
import id.doitsh.app.core.database.entity.TransactionType
import id.doitsh.app.core.database.entity.WhitelistedPackageEntity

object DefaultSeedData {

    fun defaultAccounts(): List<AccountEntity> = listOf(
        AccountEntity(slug = "cash", name = "Dompet Tunai", type = AccountType.CASH, balanceIdr = 500_000L),
        AccountEntity(slug = "bca", name = "BCA Tahapan", type = AccountType.BANK, balanceIdr = 8_500_000L, linkedPackageName = "com.bca"),
        AccountEntity(slug = "mandiri", name = "Livin' Mandiri", type = AccountType.BANK, balanceIdr = 4_200_000L, linkedPackageName = "id.bmri.livin"),
        AccountEntity(slug = "bri", name = "BRImo", type = AccountType.BANK, balanceIdr = 2_100_000L, linkedPackageName = "id.co.bri.brimo"),
        AccountEntity(slug = "bni", name = "BNI Mobile", type = AccountType.BANK, balanceIdr = 1_800_000L, linkedPackageName = "src.com.bni"),
        AccountEntity(slug = "bsi", name = "BSI / BYOND", type = AccountType.BANK, balanceIdr = 1_250_000L, linkedPackageName = "com.bsm.activity2"),
        AccountEntity(slug = "seabank", name = "SeaBank", type = AccountType.BANK, balanceIdr = 950_000L, linkedPackageName = "id.co.bankbkemobile.digitalbank"),
        AccountEntity(slug = "jago", name = "Bank Jago", type = AccountType.BANK, balanceIdr = 1_400_000L, linkedPackageName = "com.jago.digitalBanking"),
        AccountEntity(slug = "blu", name = "blu by BCA Digital", type = AccountType.BANK, balanceIdr = 750_000L, linkedPackageName = "com.bcadigital.blu"),
        AccountEntity(slug = "cimb", name = "CIMB OCTO", type = AccountType.BANK, balanceIdr = 1_100_000L, linkedPackageName = "id.co.cimbniaga.mobile.android"),
        AccountEntity(slug = "gopay", name = "GoPay", type = AccountType.EWALLET, balanceIdr = 420_000L, linkedPackageName = "com.gojek.app"),
        AccountEntity(slug = "ovo", name = "OVO", type = AccountType.EWALLET, balanceIdr = 250_000L, linkedPackageName = "ovo.id"),
        AccountEntity(slug = "dana", name = "DANA", type = AccountType.EWALLET, balanceIdr = 310_000L, linkedPackageName = "id.dana"),
        AccountEntity(slug = "shopeepay", name = "ShopeePay", type = AccountType.EWALLET, balanceIdr = 185_000L, linkedPackageName = "com.shopee.id"),
        AccountEntity(slug = "linkaja", name = "LinkAja", type = AccountType.EWALLET, balanceIdr = 95_000L, linkedPackageName = "com.telkom.mwallet")
    )

    fun defaultCategories(): List<CategoryEntity> = listOf(
        CategoryEntity("food", "Makanan & Minuman", isDefault = true),
        CategoryEntity("transport", "Transportasi & BBM", isDefault = true),
        CategoryEntity("bills", "Tagihan & Utilitas", isDefault = true),
        CategoryEntity("shopping", "Belanja & Marketplace", isDefault = true),
        CategoryEntity("health", "Kesehatan", isDefault = true),
        CategoryEntity("entertainment", "Hiburan & Langganan", isDefault = true),
        CategoryEntity("transfer", "Transfer", isDefault = true),
        CategoryEntity("income", "Pemasukan / Gaji", isDefault = true),
        CategoryEntity("refund", "Cashback / Refund", isDefault = true),
        CategoryEntity("other", "Lainnya", isDefault = true)
    )

    fun defaultWhitelistedPackages(): List<WhitelistedPackageEntity> = listOf(
        WhitelistedPackageEntity("com.bca", "BCA Mobile / myBCA", "bca", isEnabled = true, autoApprove = false),
        WhitelistedPackageEntity("id.bmri.livin", "Livin' by Mandiri", "mandiri", isEnabled = true, autoApprove = false),
        WhitelistedPackageEntity("id.co.bri.brimo", "BRImo", "bri", isEnabled = true, autoApprove = false),
        WhitelistedPackageEntity("src.com.bni", "BNI Mobile / wondr", "bni", isEnabled = true, autoApprove = false),
        WhitelistedPackageEntity("com.bsm.activity2", "BSI Mobile / BYOND", "bsi", isEnabled = true, autoApprove = false),
        WhitelistedPackageEntity("id.co.bankbkemobile.digitalbank", "SeaBank", "seabank", isEnabled = true, autoApprove = false),
        WhitelistedPackageEntity("com.jago.digitalBanking", "Bank Jago", "jago", isEnabled = true, autoApprove = false),
        WhitelistedPackageEntity("com.bcadigital.blu", "blu by BCA Digital", "blu", isEnabled = true, autoApprove = false),
        WhitelistedPackageEntity("id.co.cimbniaga.mobile.android", "OCTO Mobile CIMB", "cimb", isEnabled = true, autoApprove = false),
        WhitelistedPackageEntity("com.gojek.app", "Gojek / GoPay", "gopay", isEnabled = true, autoApprove = false),
        WhitelistedPackageEntity("ovo.id", "OVO", "ovo", isEnabled = true, autoApprove = false),
        WhitelistedPackageEntity("id.dana", "DANA", "dana", isEnabled = true, autoApprove = false),
        WhitelistedPackageEntity("com.shopee.id", "Shopee / ShopeePay", "shopeepay", isEnabled = true, autoApprove = false),
        WhitelistedPackageEntity("com.telkom.mwallet", "LinkAja", "linkaja", isEnabled = true, autoApprove = false),
        WhitelistedPackageEntity("com.tokopedia.tkpd", "Tokopedia", "gopay", isEnabled = true, autoApprove = false),
        WhitelistedPackageEntity("com.grabtaxi.passenger", "Grab", "ovo", isEnabled = true, autoApprove = false)
    )

    fun defaultMerchantRules(): List<MerchantCategoryRuleEntity> = listOf(
        MerchantCategoryRuleEntity(keyword = "kopi", categorySlug = "food", priority = 1),
        MerchantCategoryRuleEntity(keyword = "kenangan", categorySlug = "food", priority = 1),
        MerchantCategoryRuleEntity(keyword = "starbucks", categorySlug = "food", priority = 1),
        MerchantCategoryRuleEntity(keyword = "gofood", categorySlug = "food", priority = 1),
        MerchantCategoryRuleEntity(keyword = "grabfood", categorySlug = "food", priority = 1),
        MerchantCategoryRuleEntity(keyword = "warteg", categorySlug = "food", priority = 1),
        MerchantCategoryRuleEntity(keyword = "indomaret", categorySlug = "food", priority = 2),
        MerchantCategoryRuleEntity(keyword = "alfamart", categorySlug = "food", priority = 2),
        MerchantCategoryRuleEntity(keyword = "goride", categorySlug = "transport", priority = 1),
        MerchantCategoryRuleEntity(keyword = "gocar", categorySlug = "transport", priority = 1),
        MerchantCategoryRuleEntity(keyword = "grabcar", categorySlug = "transport", priority = 1),
        MerchantCategoryRuleEntity(keyword = "grabbike", categorySlug = "transport", priority = 1),
        MerchantCategoryRuleEntity(keyword = "pertamina", categorySlug = "transport", priority = 1),
        MerchantCategoryRuleEntity(keyword = "kai", categorySlug = "transport", priority = 2),
        MerchantCategoryRuleEntity(keyword = "pln", categorySlug = "bills", priority = 1),
        MerchantCategoryRuleEntity(keyword = "pdam", categorySlug = "bills", priority = 1),
        MerchantCategoryRuleEntity(keyword = "telkomsel", categorySlug = "bills", priority = 1),
        MerchantCategoryRuleEntity(keyword = "indihome", categorySlug = "bills", priority = 1),
        MerchantCategoryRuleEntity(keyword = "bpjs", categorySlug = "health", priority = 1),
        MerchantCategoryRuleEntity(keyword = "apotek", categorySlug = "health", priority = 1),
        MerchantCategoryRuleEntity(keyword = "halodoc", categorySlug = "health", priority = 1),
        MerchantCategoryRuleEntity(keyword = "tokopedia", categorySlug = "shopping", priority = 2),
        MerchantCategoryRuleEntity(keyword = "shopee", categorySlug = "shopping", priority = 2),
        MerchantCategoryRuleEntity(keyword = "spotify", categorySlug = "entertainment", priority = 1),
        MerchantCategoryRuleEntity(keyword = "netflix", categorySlug = "entertainment", priority = 1),
        MerchantCategoryRuleEntity(keyword = "xxi", categorySlug = "entertainment", priority = 1)
    )

    fun defaultParserRules(): List<ParserRuleEntity> = listOf(
        // 1. BCA Mobile - QRIS / Pembayaran Keluar
        ParserRuleEntity(
            name = "BCA QRIS / Pembayaran",
            packageName = "com.bca",
            defaultAccountSlug = "bca",
            transactionType = TransactionType.EXPENSE,
            bodyRegex = """(?:Pembayaran\s+QRIS|Transaksi\s+berhasil|Pembayaran)\s+(?:Rp|IDR)\s*([0-9.,]+)\s+(?:di|ke)\s+([A-Za-z0-9 .,'&/-]+?)(?:\.\s*Saldo|\s+pada|\s*$)""",
            amountGroupIndex = 1,
            merchantGroupIndex = 2,
            balanceGroupIndex = null,
            priority = 1,
            isBuiltIn = true
        ),
        // 2. BCA Mobile / myBCA - Transfer / Uang Keluar / BI-FAST
        ParserRuleEntity(
            name = "BCA Transfer / Uang Keluar / BI-FAST",
            packageName = "com.bca",
            defaultAccountSlug = "bca",
            transactionType = TransactionType.EXPENSE,
            bodyRegex = """(?:Transfer|Uang\s+keluar|Kirim\s+uang|BI-FAST)\s+(?:keluar\s+)?(?:berhasil\s+)?(?:sebesar\s+)?(?:Rp|IDR)\s*([0-9.,]+)\s+(?:ke|untuk\s+(?:transfer\s+)?ke)\s+([A-Za-z0-9 .,'&/-]+?)(?:\s*\(|\.\s*Saldo\s+(?:Rp|IDR)\s*([0-9.,]+)|\.\s*Saldo|\s*$)""",
            amountGroupIndex = 1,
            merchantGroupIndex = 2,
            balanceGroupIndex = 3,
            priority = 2,
            isBuiltIn = true
        ),
        // 3. BCA Mobile - Dana Masuk
        ParserRuleEntity(
            name = "BCA Dana Masuk",
            packageName = "com.bca",
            defaultAccountSlug = "bca",
            transactionType = TransactionType.INCOME,
            bodyRegex = """(?:Dana\s+masuk|Transfer\s+masuk|Uang\s+masuk)\s+(?:sebesar\s+)?(?:Rp|IDR)\s*([0-9.,]+)\s+dari\s+([A-Za-z0-9 .,'&/-]+?)(?:\.\s*Saldo\s+(?:Rp|IDR)\s*([0-9.,]+)|\s*$)""",
            amountGroupIndex = 1,
            merchantGroupIndex = 2,
            balanceGroupIndex = 3,
            priority = 3,
            isBuiltIn = true
        ),
        // 4. Livin' Mandiri - Debit / QRIS / Uang Keluar / BI-FAST
        ParserRuleEntity(
            name = "Livin' Mandiri Pembayaran / Uang Keluar",
            packageName = "id.bmri.livin",
            defaultAccountSlug = "mandiri",
            transactionType = TransactionType.EXPENSE,
            bodyRegex = """(?:Pembayaran|Transaksi\s+QRIS|Transfer(?:\s+BI-FAST)?|Uang\s+keluar|Kirim\s+uang)\s+(?:sebesar\s+)?(?:Rp|IDR)\s*([0-9.,]+)\s+(?:untuk\s+(?:Transfer(?:\s+BI-FAST)?\s+)?)?(?:di|ke)\s+([A-Za-z0-9 .,'&/-]+?)\s+berhasil(?:\.\s*Saldo\s+(?:Rp|IDR)\s*([0-9.,]+))?""",
            amountGroupIndex = 1,
            merchantGroupIndex = 2,
            balanceGroupIndex = 3,
            priority = 1,
            isBuiltIn = true
        ),
        // 5. Livin' Mandiri - Kredit / Dana Masuk
        ParserRuleEntity(
            name = "Livin' Mandiri Dana Masuk",
            packageName = "id.bmri.livin",
            defaultAccountSlug = "mandiri",
            transactionType = TransactionType.INCOME,
            bodyRegex = """(?:Transfer\s+masuk|Dana\s+masuk|Uang\s+masuk)\s+(?:sebesar\s+)?(?:Rp|IDR)\s*([0-9.,]+)\s+dari\s+([A-Za-z0-9 .,'&/-]+?)(?:\.\s*Saldo|\s+berhasil|\s*$)""",
            amountGroupIndex = 1,
            merchantGroupIndex = 2,
            balanceGroupIndex = null,
            priority = 2,
            isBuiltIn = true
        ),
        // 6. BRImo - Transaksi Keluar / Kirim Uang
        ParserRuleEntity(
            name = "BRImo Debet / Kirim Uang",
            packageName = "id.co.bri.brimo",
            defaultAccountSlug = "bri",
            transactionType = TransactionType.EXPENSE,
            bodyRegex = """(?:Pembelian|Pembayaran|Transfer(?:\s+BRImo|\s+BI-FAST)?|Kirim\s+uang|Uang\s+keluar)\s+(?:Rp|IDR)\s*([0-9.,]+)\s+(?:ke|di)\s+([A-Za-z0-9 .,'&/-]+?)\s+(?:sukses|berhasil)""",
            amountGroupIndex = 1,
            merchantGroupIndex = 2,
            priority = 1,
            isBuiltIn = true
        ),
        // 7. BRImo - Dana Masuk
        ParserRuleEntity(
            name = "BRImo Kredit",
            packageName = "id.co.bri.brimo",
            defaultAccountSlug = "bri",
            transactionType = TransactionType.INCOME,
            bodyRegex = """(?:Saldo\s+bertambah|Uang\s+masuk|Dana\s+masuk)\s+(?:Rp|IDR)\s*([0-9.,]+)\s+dari\s+([A-Za-z0-9 .,'&/-]+?)(?:\.\s*Saldo\s+akhir\s+(?:Rp|IDR)\s*([0-9.,]+)|\s*$)""",
            amountGroupIndex = 1,
            merchantGroupIndex = 2,
            balanceGroupIndex = 3,
            priority = 2,
            isBuiltIn = true
        ),
        // 8. BNI Mobile / wondr - Keluar & Masuk
        ParserRuleEntity(
            name = "BNI Mobile / wondr Debet & Transfer",
            packageName = "src.com.bni",
            defaultAccountSlug = "bni",
            transactionType = TransactionType.EXPENSE,
            bodyRegex = """(?:Transaksi\s+debet|Transfer(?:\s+BI-FAST)?|Uang\s+keluar|Kirim\s+uang)\s+(?:Rp|IDR)\s*([0-9.,]+)\s+(?:di|ke)\s+([A-Za-z0-9 .,'&/-]+?)(?:\s+berhasil(?:\.|\s|$)|\.\s*Saldo|\.?$)""",
            amountGroupIndex = 1,
            merchantGroupIndex = 2,
            priority = 1,
            isBuiltIn = true
        ),
        ParserRuleEntity(
            name = "BNI Mobile Kredit",
            packageName = "src.com.bni",
            defaultAccountSlug = "bni",
            transactionType = TransactionType.INCOME,
            bodyRegex = """Transaksi\s+kredit\s+(?:Rp|IDR)\s*([0-9.,]+)\s+dari\s+([A-Za-z0-9 .,'&/-]+?)(?:\.\s*Saldo|\.?$)""",
            amountGroupIndex = 1,
            merchantGroupIndex = 2,
            priority = 2,
            isBuiltIn = true
        ),
        // 9. GoPay / Gojek
        ParserRuleEntity(
            name = "GoPay Pembayaran",
            packageName = "com.gojek.app",
            defaultAccountSlug = "gopay",
            transactionType = TransactionType.EXPENSE,
            bodyRegex = """(?:Kamu\s+bayar|Pembayaran\s+GoPay)\s+(?:Rp|IDR)\s*([0-9.,]+)\s+(?:di|untuk|ke)\s+([A-Za-z0-9 .,'&/-]+?)(?:\s+berhasil|!|\.\s*|$)""",
            amountGroupIndex = 1,
            merchantGroupIndex = 2,
            priority = 1,
            isBuiltIn = true
        ),
        ParserRuleEntity(
            name = "GoPay Topup / Terima",
            packageName = "com.gojek.app",
            defaultAccountSlug = "gopay",
            transactionType = TransactionType.INCOME,
            bodyRegex = """(?:Top\s*up\s+GoPay|Kamu\s+terima)\s+(?:Rp|IDR)\s*([0-9.,]+)\s+dari\s+([A-Za-z0-9 .,'&/-]+?)(?:\s+berhasil|!|\.\s*|$)""",
            amountGroupIndex = 1,
            merchantGroupIndex = 2,
            priority = 2,
            isBuiltIn = true
        ),
        // 10. OVO
        ParserRuleEntity(
            name = "OVO Bayar",
            packageName = "ovo.id",
            defaultAccountSlug = "ovo",
            transactionType = TransactionType.EXPENSE,
            bodyRegex = """Pembayaran\s+(?:sebesar\s+)?(?:Rp|IDR)\s*([0-9.,]+)\s+(?:di|ke)\s+([A-Za-z0-9 .,'&/-]+?)\s+berhasil(?:\.\s*Sisa\s+saldo\s+(?:Rp|IDR)\s*([0-9.,]+))?""",
            amountGroupIndex = 1,
            merchantGroupIndex = 2,
            balanceGroupIndex = 3,
            priority = 1,
            isBuiltIn = true
        ),
        ParserRuleEntity(
            name = "OVO Terima / Topup",
            packageName = "ovo.id",
            defaultAccountSlug = "ovo",
            transactionType = TransactionType.INCOME,
            bodyRegex = """(?:Top\s*up\s+OVO\s+Cash|OVO\s+diterima)\s+(?:sebesar\s+)?(?:Rp|IDR)\s*([0-9.,]+)\s+dari\s+([A-Za-z0-9 .,'&/-]+?)(?:\s+berhasil|\.\s*|$)""",
            amountGroupIndex = 1,
            merchantGroupIndex = 2,
            priority = 2,
            isBuiltIn = true
        ),
        // 11. DANA
        ParserRuleEntity(
            name = "DANA Bayar / Kirim",
            packageName = "id.dana",
            defaultAccountSlug = "dana",
            transactionType = TransactionType.EXPENSE,
            bodyRegex = """(?:Bayar|Kirim\s+DANA)\s+(?:Rp|IDR)\s*([0-9.,]+)\s+(?:ke|di)\s+([A-Za-z0-9 .,'&/-]+?)\s+berhasil""",
            amountGroupIndex = 1,
            merchantGroupIndex = 2,
            priority = 1,
            isBuiltIn = true
        ),
        ParserRuleEntity(
            name = "DANA Terima Saldo",
            packageName = "id.dana",
            defaultAccountSlug = "dana",
            transactionType = TransactionType.INCOME,
            bodyRegex = """Kamu\s+menerima\s+saldo\s+DANA\s+(?:Rp|IDR)\s*([0-9.,]+)\s+dari\s+([A-Za-z0-9 .,'&/-]+?)(?:!|\.\s*|$)""",
            amountGroupIndex = 1,
            merchantGroupIndex = 2,
            priority = 2,
            isBuiltIn = true
        ),
        // 12. ShopeePay
        ParserRuleEntity(
            name = "ShopeePay Pembayaran",
            packageName = "com.shopee.id",
            defaultAccountSlug = "shopeepay",
            transactionType = TransactionType.EXPENSE,
            bodyRegex = """Pembayaran\s+ShopeePay\s+(?:sebesar\s+)?(?:Rp|IDR)\s*([0-9.,]+)\s+(?:di|untuk)\s+([A-Za-z0-9 .,'&/-]+?)\s+berhasil""",
            amountGroupIndex = 1,
            merchantGroupIndex = 2,
            priority = 1,
            isBuiltIn = true
        ),
        // 13. LinkAja
        ParserRuleEntity(
            name = "LinkAja Bayar",
            packageName = "com.telkom.mwallet",
            defaultAccountSlug = "linkaja",
            transactionType = TransactionType.EXPENSE,
            bodyRegex = """Transaksi\s+LinkAja\s+(?:Rp|IDR)\s*([0-9.,]+)\s+(?:di|ke)\s+([A-Za-z0-9 .,'&/-]+?)\s+sukses""",
            amountGroupIndex = 1,
            merchantGroupIndex = 2,
            priority = 1,
            isBuiltIn = true
        ),
        // 14. Tokopedia
        ParserRuleEntity(
            name = "Tokopedia Pesanan Dibayar",
            packageName = "com.tokopedia.tkpd",
            defaultAccountSlug = "gopay",
            transactionType = TransactionType.EXPENSE,
            bodyRegex = """Pembayaran\s+(?:Rp|IDR)\s*([0-9.,]+)\s+untuk\s+([A-Za-z0-9 .,'&/-]+?)\s+(?:telah\s+)?berhasil""",
            amountGroupIndex = 1,
            merchantGroupIndex = 2,
            priority = 1,
            isBuiltIn = true
        ),
        // 15. Grab
        ParserRuleEntity(
            name = "Grab Trip / GrabFood",
            packageName = "com.grabtaxi.passenger",
            defaultAccountSlug = "ovo",
            transactionType = TransactionType.EXPENSE,
            bodyRegex = """Total\s+pembayaran\s+(?:Rp|IDR)\s*([0-9.,]+)\s+untuk\s+([A-Za-z0-9 .,'&/-]+?)\s+via\s+OVO""",
            amountGroupIndex = 1,
            merchantGroupIndex = 2,
            priority = 1,
            isBuiltIn = true
        ),
        // 16. BSI / BYOND
        ParserRuleEntity(
            name = "BSI / BYOND Transfer & Uang Keluar",
            packageName = "com.bsm.activity2",
            defaultAccountSlug = "bsi",
            transactionType = TransactionType.EXPENSE,
            bodyRegex = """(?:Transfer(?:\s+berhasil)?|Uang\s+keluar|Mutasi\s+debet)\s+(?:sebesar\s+)?(?:Rp|IDR)\s*([0-9.,]+)\s+ke\s+([A-Za-z0-9 .,'&/-]+?)(?:\s+berhasil(?:\.|\s|$)|\.\s*Saldo|\.?$)""",
            amountGroupIndex = 1,
            merchantGroupIndex = 2,
            priority = 1,
            isBuiltIn = true
        ),
        // 17. SeaBank
        ParserRuleEntity(
            name = "SeaBank Transfer Keluar / Kirim",
            packageName = "id.co.bankbkemobile.digitalbank",
            defaultAccountSlug = "seabank",
            transactionType = TransactionType.EXPENSE,
            bodyRegex = """(?:Transfer\s+keluar|Kamu\s+telah\s+mengirim|Uang\s+keluar)\s+(?:sebesar\s+)?(?:Rp|IDR)\s*([0-9.,]+)\s+ke\s+([A-Za-z0-9 .,'&/-]+?)(?:\s+berhasil(?:\.|\s|$)|\.\s*Saldo|\.?$)""",
            amountGroupIndex = 1,
            merchantGroupIndex = 2,
            priority = 1,
            isBuiltIn = true
        ),
        // 18. Bank Jago
        ParserRuleEntity(
            name = "Bank Jago Kirim Uang / Uang Keluar",
            packageName = "com.jago.digitalBanking",
            defaultAccountSlug = "jago",
            transactionType = TransactionType.EXPENSE,
            bodyRegex = """(?:Kamu\s+kirim|Uang\s+keluar|Transfer)\s+(?:sebesar\s+)?(?:Rp|IDR)\s*([0-9.,]+)\s+(?:untuk\s+transfer\s+)?ke\s+([A-Za-z0-9 .,'&/-]+?)(?:\s+berhasil(?:\.|\s|$)|\.\s*Saldo|\.?$)""",
            amountGroupIndex = 1,
            merchantGroupIndex = 2,
            priority = 1,
            isBuiltIn = true
        ),
        // 19. blu by BCA Digital
        ParserRuleEntity(
            name = "blu by BCA Digital Transfer Keluar",
            packageName = "com.bcadigital.blu",
            defaultAccountSlug = "blu",
            transactionType = TransactionType.EXPENSE,
            bodyRegex = """(?:Uang\s+keluar|Transfer(?:\s+keluar)?)\s+(?:sebesar\s+)?(?:Rp|IDR)\s*([0-9.,]+)\s+ke\s+([A-Za-z0-9 .,'&/-]+?)(?:\s+berhasil(?:\.|\s|$)|\.\s*Saldo|\.?$)""",
            amountGroupIndex = 1,
            merchantGroupIndex = 2,
            priority = 1,
            isBuiltIn = true
        ),
        // 20. OCTO Mobile CIMB
        ParserRuleEntity(
            name = "OCTO Mobile CIMB Transfer / BI-FAST",
            packageName = "id.co.cimbniaga.mobile.android",
            defaultAccountSlug = "cimb",
            transactionType = TransactionType.EXPENSE,
            bodyRegex = """(?:Transfer(?:\s+BI-FAST)?|Uang\s+keluar)\s+(?:sebesar\s+)?(?:Rp|IDR)\s*([0-9.,]+)\s+ke\s+([A-Za-z0-9 .,'&/-]+?)(?:\s+berhasil(?:\.|\s|$)|\.\s*Saldo|\.?$)""",
            amountGroupIndex = 1,
            merchantGroupIndex = 2,
            priority = 1,
            isBuiltIn = true
        )
    )
}
