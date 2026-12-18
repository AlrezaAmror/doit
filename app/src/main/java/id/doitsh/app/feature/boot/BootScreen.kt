package id.doitsh.app.feature.boot

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import id.doitsh.app.core.designsystem.AsciiBox
import id.doitsh.app.core.designsystem.JetBrainsMonoFamily
import id.doitsh.app.core.designsystem.TerminalButton
import id.doitsh.app.core.designsystem.TerminalColors
import id.doitsh.app.core.designsystem.TypewriterText
import id.doitsh.app.feature.notification.NotificationPermissionHelper
import kotlinx.coroutines.delay

@Composable
fun BootScreen(
    typewriterEnabled: Boolean,
    onboardingCompleted: Boolean,
    onCompleteOnboarding: () -> Unit,
    onContinueToHome: () -> Unit
) {
    val context = LocalContext.current
    var hasNotifAccess by remember { mutableStateOf(NotificationPermissionHelper.isNotificationAccessGranted(context)) }
    var batteryIgnored by remember { mutableStateOf(NotificationPermissionHelper.isBatteryOptimizationIgnored(context)) }
    var bootDone by remember { mutableStateOf(!typewriterEnabled) }

    LaunchedEffect(Unit) {
        while (true) {
            hasNotifAccess = NotificationPermissionHelper.isNotificationAccessGranted(context)
            batteryIgnored = NotificationPermissionHelper.isBatteryOptimizationIgnored(context)
            delay(1_200L)
        }
    }

    LaunchedEffect(bootDone, onboardingCompleted, hasNotifAccess) {
        if (bootDone && onboardingCompleted && hasNotifAccess) {
            delay(350L)
            onContinueToHome()
        }
    }

    val bootSequence = """
        [BOOT] doit.sh kernel v1.0.0 (local-first ledger)
        [OK]   SQLite Room ledger mounted
        [OK]   Regex parser engine (15+ ID banks & e-wallets) loaded
        [OK]   2-min SHA-256 deduplication guard active
        [INFO] Privacy policy: raw notification redacted <= 7 days, OTP filtered
    """.trimIndent()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(TerminalColors.Background)
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(
            text = """
                 ____   ___ ___ _____     ____  _   _
                |  _ \ / _ \_ _|_   _|   / ___|| | | |
                | | | | | | | |  | |     \___ \| |_| |
                | |_| | |_| | |  | |  _   ___) |  _  |
                |____/ \___/___| |_| (_) |____/|_| |_|
            """.trimIndent(),
            fontFamily = JetBrainsMonoFamily,
            fontWeight = FontWeight.Bold,
            fontSize = 11.sp,
            lineHeight = 13.sp,
            color = TerminalColors.PhosphorGreen
        )

        AsciiBox(title = "SYSTEM CHECK") {
            TypewriterText(
                fullText = bootSequence,
                enabled = typewriterEnabled,
                onFinished = { bootDone = true }
            )
        }

        if (bootDone) {
            AsciiBox(
                title = "ONBOARDING IZIN & PRIVASI",
                borderColor = if (hasNotifAccess) TerminalColors.BorderActive else TerminalColors.Amber,
                titleColor = if (hasNotifAccess) TerminalColors.PhosphorGreen else TerminalColors.Amber
            ) {
                Text(
                    text = "doit.sh menyimpan ledger 100% lokal di perangkat & hanya memproses notifikasi dari package whitelist (BCA, Mandiri, GoPay, OVO, DANA, dll). Akses INTERNET hanya dipakai bila Anda mengaktifkan fitur opsional Scan Struk / doit.ai (DeepSeek).",
                    fontFamily = JetBrainsMonoFamily,
                    fontSize = 12.sp,
                    color = TerminalColors.PhosphorDim
                )
                Spacer(Modifier.height(10.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = if (hasNotifAccess) "[OK] Notification Access AKTIF" else "[!] Notification Access MATI",
                        fontFamily = JetBrainsMonoFamily,
                        fontSize = 12.sp,
                        color = if (hasNotifAccess) TerminalColors.PhosphorGreen else TerminalColors.Amber
                    )
                    TerminalButton(
                        label = "IZINKAN",
                        accentColor = TerminalColors.Amber,
                        onClick = { NotificationPermissionHelper.openNotificationAccessSettings(context) }
                    )
                }

                Spacer(Modifier.height(8.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = if (batteryIgnored) "[OK] Battery Optimization BEBAS" else "[!] Battery Optimization AKTIF",
                        fontFamily = JetBrainsMonoFamily,
                        fontSize = 12.sp,
                        color = if (batteryIgnored) TerminalColors.PhosphorGreen else TerminalColors.Amber
                    )
                    TerminalButton(
                        label = "KECUALIKAN",
                        accentColor = TerminalColors.Cyan,
                        onClick = { NotificationPermissionHelper.requestIgnoreBatteryOptimizations(context) }
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                TerminalButton(
                    label = "MASUK KE LEDGER",
                    filled = true,
                    modifier = Modifier.weight(1f),
                    onClick = {
                        onCompleteOnboarding()
                        onContinueToHome()
                    }
                )
            }
        }
    }
}
