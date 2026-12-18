package id.doitsh.app

import com.google.common.truth.Truth.assertThat
import id.doitsh.app.core.datastore.PinHasher
import id.doitsh.app.core.util.CurrencyFormatter
import id.doitsh.app.domain.parser.DefaultSeedData
import id.doitsh.app.domain.parser.SensitiveNotificationFilter
import org.junit.Test
import java.util.concurrent.Callable
import java.util.concurrent.Executors

class SecurityAndFormatterTest {

    @Test
    fun `pin hasher uses per-pin random salt and verifies pbkdf2 hashes`() {
        val hash1 = PinHasher.hash("123456")
        val hash2 = PinHasher.hash("123456")

        assertThat(hash1).startsWith("pbkdf2:")
        assertThat(hash1).isNotEqualTo(hash2)
        assertThat(PinHasher.verify("123456", hash1)).isTrue()
        assertThat(PinHasher.verify("123456", hash2)).isTrue()
        assertThat(PinHasher.verify("654321", hash1)).isFalse()
        assertThat(PinHasher.verify("123456", null)).isFalse()
    }

    @Test
    fun `pin hasher preserves backward compatibility with legacy sha256 hash`() {
        val legacyHash = PinHasher.legacySha256("2468")
        assertThat(PinHasher.verify("2468", legacyHash)).isTrue()
        assertThat(PinHasher.verify("1111", legacyHash)).isFalse()
    }

    @Test
    fun `sensitive notification filter detects otp and verification messages`() {
        assertThat(
            SensitiveNotificationFilter.isSensitiveOtpOrAuth(
                "BCA Mobile",
                "Kode OTP transaksi Anda adalah 849201. Jangan berikan kode ini kepada siapapun."
            )
        ).isTrue()

        assertThat(
            SensitiveNotificationFilter.isSensitiveOtpOrAuth(
                "GoPay",
                "Kode verifikasi login 551290 berlaku 2 menit."
            )
        ).isTrue()

        assertThat(
            SensitiveNotificationFilter.isSensitiveOtpOrAuth(
                "Livin' by Mandiri",
                "Jangan bagikan PIN atau m-PIN Anda kepada pihak lain."
            )
        ).isTrue()

        assertThat(
            SensitiveNotificationFilter.isSensitiveOtpOrAuth(
                "BCA Mobile",
                "Pembayaran QRIS Rp 38.000 di KOPI KENANGAN berhasil."
            )
        ).isFalse()
    }

    @Test
    fun `default seed accounts all start with zero balance`() {
        val accounts = DefaultSeedData.defaultAccounts()
        assertThat(accounts).isNotEmpty()
        assertThat(accounts.all { it.balanceIdr == 0L }).isTrue()
    }

    @Test
    fun `currency formatter is thread-safe across concurrent calls`() {
        val pool = Executors.newFixedThreadPool(4)
        try {
            val tasks = (1..200).map { i ->
                Callable {
                    val value = i * 1_000L
                    val formatted = CurrencyFormatter.formatIdr(value)
                    formatted.contains("Rp") && formatted.isNotBlank()
                }
            }
            val results = pool.invokeAll(tasks).map { it.get() }
            assertThat(results.all { it }).isTrue()
            assertThat(CurrencyFormatter.formatIdr(-50_000L)).startsWith("-Rp")
            assertThat(CurrencyFormatter.formatIdr(50_000L, showPlusSign = true)).startsWith("+Rp")
        } finally {
            pool.shutdownNow()
        }
    }
}
