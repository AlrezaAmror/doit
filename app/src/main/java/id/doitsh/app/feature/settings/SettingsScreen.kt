package id.doitsh.app.feature.settings

import android.content.Intent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import id.doitsh.app.core.datastore.AppSettings
import id.doitsh.app.core.designsystem.AsciiBox
import id.doitsh.app.core.designsystem.JetBrainsMonoFamily
import id.doitsh.app.core.designsystem.ShellPromptHeader
import id.doitsh.app.core.designsystem.TerminalButton
import id.doitsh.app.core.designsystem.TerminalColors
import id.doitsh.app.feature.notification.NotificationPermissionHelper

@Composable
fun SettingsScreen(
    settings: AppSettings,
    statusMessage: String?,
    exportedCsvUri: android.net.Uri?,
    onToggleScanline: (Boolean) -> Unit,
    onToggleTypewriter: (Boolean) -> Unit,
    onSetRetentionDays: (Int) -> Unit,
    onToggleBiometric: (Boolean) -> Unit,
    onSetPin: (String?) -> Unit,
    onExportCsv: () -> Unit,
    onCreateEncryptedBackup: (String) -> Unit,
    onClearExportUri: () -> Unit
) {
    val context = LocalContext.current
    var pinInput by remember { mutableStateOf("") }
    var passphrase by remember { mutableStateOf("") }

    LaunchedEffect(exportedCsvUri) {
        if (exportedCsvUri != null) {
            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                type = "text/csv"
                putExtra(Intent.EXTRA_STREAM, exportedCsvUri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(Intent.createChooser(shareIntent, "Simpan / Bagikan CSV doit.sh"))
            onClearExportUri()
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        ShellPromptHeader(path = "settings")

        statusMessage?.let { msg ->
            AsciiBox(title = "STATUS", borderColor = TerminalColors.Cyan, titleColor = TerminalColors.Cyan) {
                Text(msg, fontFamily = JetBrainsMonoFamily, fontSize = 12.sp, color = TerminalColors.Cyan)
            }
        }

        AsciiBox(title = "EFEK TERMINAL") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text("Efek Scanline CRT", fontFamily = JetBrainsMonoFamily, fontSize = 12.sp)
                TerminalButton(
                    label = if (settings.scanlineEnabled) "ON" else "OFF",
                    filled = settings.scanlineEnabled,
                    onClick = { onToggleScanline(!settings.scanlineEnabled) }
                )
            }
            Spacer(Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text("Animasi Typewriter Boot", fontFamily = JetBrainsMonoFamily, fontSize = 12.sp)
                TerminalButton(
                    label = if (settings.typewriterBootEnabled) "ON" else "OFF",
                    filled = settings.typewriterBootEnabled,
                    onClick = { onToggleTypewriter(!settings.typewriterBootEnabled) }
                )
            }
        }

        AsciiBox(title = "PRIVASI & SERVICE IZIN") {
            Text(
                text = "Retensi teks notifikasi mentah: ${settings.rawRetentionDays} hari (maks 7 hari). Ledger tersimpan lokal; INTERNET hanya digunakan jika fitur opsional AI DeepSeek dipakai.",
                fontFamily = JetBrainsMonoFamily,
                fontSize = 11.sp,
                color = TerminalColors.PhosphorDim
            )
            Spacer(Modifier.height(6.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf(1, 3, 7).forEach { days ->
                    TerminalButton(
                        label = "${days}D",
                        filled = settings.rawRetentionDays == days,
                        onClick = { onSetRetentionDays(days) }
                    )
                }
            }
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TerminalButton(
                    label = "NOTIFICATION ACCESS",
                    accentColor = TerminalColors.Amber,
                    onClick = { NotificationPermissionHelper.openNotificationAccessSettings(context) }
                )
                TerminalButton(
                    label = "BATTERY EXEMPT",
                    accentColor = TerminalColors.Cyan,
                    onClick = { NotificationPermissionHelper.requestIgnoreBatteryOptimizations(context) }
                )
            }
            if (NotificationPermissionHelper.isXiaomiOrHyperOs()) {
                Spacer(Modifier.height(6.dp))
                TerminalButton(
                    label = "HYPEROS AUTOSTART",
                    accentColor = TerminalColors.PhosphorGreen,
                    onClick = { NotificationPermissionHelper.openAutostartSettings(context) }
                )
            }
        }

        AsciiBox(title = "KEAMANAN (BIOMETRIC / PIN)") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text("Kunci Biometric saat buka app", fontFamily = JetBrainsMonoFamily, fontSize = 12.sp)
                TerminalButton(
                    label = if (settings.biometricLockEnabled) "ON" else "OFF",
                    filled = settings.biometricLockEnabled,
                    onClick = { onToggleBiometric(!settings.biometricLockEnabled) }
                )
            }
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = pinInput,
                    onValueChange = { pinInput = it.filter(Char::isDigit).take(6) },
                    label = { Text("PIN 4-6 digit") },
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    modifier = Modifier.weight(1f),
                    singleLine = true
                )
                TerminalButton(
                    label = "SET PIN",
                    onClick = {
                        if (pinInput.length >= 4) {
                            onSetPin(pinInput)
                            pinInput = ""
                        }
                    }
                )
            }
            if (settings.pinHash != null) {
                Spacer(Modifier.height(6.dp))
                TerminalButton(
                    label = "HAPUS PIN",
                    accentColor = TerminalColors.Red,
                    onClick = { onSetPin(null) }
                )
            }
        }

        AsciiBox(title = "EKSPOR CSV & BACKUP TERENKRIPSI") {
            TerminalButton(
                label = "EKSPOR LEDGER KE CSV",
                accentColor = TerminalColors.Cyan,
                onClick = onExportCsv
            )
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(
                value = passphrase,
                onValueChange = { passphrase = it },
                label = { Text("Passphrase Backup AES-256") },
                visualTransformation = PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                modifier = Modifier.fillMaxWidth(),
                singleLine = true
            )
            Spacer(Modifier.height(6.dp))
            TerminalButton(
                label = "BUAT BACKUP .DSHBAK",
                filled = true,
                onClick = {
                    onCreateEncryptedBackup(passphrase)
                    passphrase = ""
                }
            )
        }
    }
}
