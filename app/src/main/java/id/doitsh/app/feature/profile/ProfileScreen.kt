package id.doitsh.app.feature.profile

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import id.doitsh.app.BuildConfig
import id.doitsh.app.core.datastore.AppSettings
import id.doitsh.app.core.designsystem.AsciiBox
import id.doitsh.app.core.designsystem.JetBrainsMonoFamily
import id.doitsh.app.core.designsystem.ShellPromptHeader
import id.doitsh.app.core.designsystem.TerminalButton
import id.doitsh.app.core.designsystem.TerminalColors

@Composable
fun ProfileScreen(
    settings: AppSettings,
    customApiKey: String,
    statusMessage: String?,
    onSaveDisplayName: (String) -> Unit,
    onSaveApiKey: (String) -> Unit,
    onClearApiKey: () -> Unit,
    onResetAll: () -> Unit,
    onNavigate: (String) -> Unit
) {
    var editingName by remember { mutableStateOf(false) }
    var draftName by remember(settings.displayName) { mutableStateOf(settings.displayName) }

    var apiKeyDraft by remember(customApiKey) { mutableStateOf(customApiKey) }
    var showApiKey by remember { mutableStateOf(false) }
    var showResetConfirmDialog by remember { mutableStateOf(false) }

    val hasKeyConfigured = customApiKey.isNotBlank() || BuildConfig.DEEPSEEK_API_KEY.isNotBlank()

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            ShellPromptHeader(path = "profile", userHandle = settings.shellHandle)
        }

        item {
            AsciiBox(
                title = "IDENTITAS TERMINAL",
                trailingHeaderText = "${settings.shellHandle}@ledger"
            ) {
                if (!editingName) {
                    Text(
                        text = settings.displayName,
                        fontFamily = JetBrainsMonoFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 18.sp,
                        color = TerminalColors.PhosphorGreen
                    )
                    Text(
                        text = "Shell handle: ${settings.shellHandle}@ledger:~$",
                        fontFamily = JetBrainsMonoFamily,
                        fontSize = 11.sp,
                        color = TerminalColors.Cyan
                    )
                    Spacer(Modifier.height(8.dp))
                    TerminalButton(
                        label = "GANTI NAMA",
                        accentColor = TerminalColors.Cyan,
                        onClick = {
                            draftName = settings.displayName
                            editingName = true
                        }
                    )
                } else {
                    OutlinedTextField(
                        value = draftName,
                        onValueChange = { draftName = it.take(32) },
                        label = { Text("Nama tampilan", fontFamily = JetBrainsMonoFamily, fontSize = 11.sp) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        TerminalButton(
                            label = "SIMPAN",
                            filled = true,
                            onClick = {
                                onSaveDisplayName(draftName)
                                editingName = false
                            }
                        )
                        TerminalButton(
                            label = "BATAL",
                            accentColor = TerminalColors.Red,
                            onClick = { editingName = false }
                        )
                    }
                }

                statusMessage?.let { msg ->
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = "> $msg",
                        fontFamily = JetBrainsMonoFamily,
                        fontSize = 11.sp,
                        color = TerminalColors.Cyan
                    )
                }
            }
        }

        item {
            AsciiBox(
                title = "DEEPSEEK API KEY (CUSTOM AI)",
                trailingHeaderText = if (hasKeyConfigured) "AKTIF" else "KOSONG",
                borderColor = if (hasKeyConfigured) TerminalColors.Cyan else TerminalColors.Amber,
                titleColor = if (hasKeyConfigured) TerminalColors.Cyan else TerminalColors.Amber
            ) {
                Text(
                    text = "Masukkan API key DeepSeek milik Anda sendiri untuk mengaktifkan Scan Struk & chatbot doit.ai. Key disimpan terenkripsi lokal di HP ini.",
                    fontFamily = JetBrainsMonoFamily,
                    fontSize = 11.sp,
                    color = TerminalColors.PhosphorDim
                )
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = apiKeyDraft,
                    onValueChange = { apiKeyDraft = it.trim() },
                    label = { Text("DeepSeek API Key (sk-...)", fontFamily = JetBrainsMonoFamily, fontSize = 11.sp) },
                    singleLine = true,
                    visualTransformation = if (showApiKey) VisualTransformation.None else PasswordVisualTransformation(),
                    trailingIcon = {
                        IconButton(onClick = { showApiKey = !showApiKey }) {
                            Icon(
                                imageVector = if (showApiKey) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                                contentDescription = if (showApiKey) "Sembunyikan API Key" else "Tampilkan API Key",
                                tint = TerminalColors.Cyan
                            )
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    TerminalButton(
                        label = "SIMPAN KEY",
                        filled = true,
                        accentColor = TerminalColors.Cyan,
                        modifier = Modifier.weight(1f),
                        onClick = { onSaveApiKey(apiKeyDraft) }
                    )
                    if (customApiKey.isNotBlank()) {
                        TerminalButton(
                            label = "HAPUS KEY",
                            accentColor = TerminalColors.Red,
                            onClick = {
                                apiKeyDraft = ""
                                onClearApiKey()
                            }
                        )
                    }
                }
            }
        }

        item {
            AsciiBox(title = "MENU KONFIGURASI") {
                TerminalButton(
                    label = "RULES — ATURAN PARSER & WHITELIST BANK",
                    accentColor = TerminalColors.PhosphorGreen,
                    modifier = Modifier.fillMaxWidth(),
                    onClick = { onNavigate("rules") }
                )
                Spacer(Modifier.height(8.dp))
                TerminalButton(
                    label = "SETTINGS — CRT, PIN/BIOMETRIC, CSV & BACKUP",
                    accentColor = TerminalColors.Cyan,
                    modifier = Modifier.fillMaxWidth(),
                    onClick = { onNavigate("settings") }
                )
                Spacer(Modifier.height(8.dp))
                TerminalButton(
                    label = "BOOT — CEK IZIN NOTIFIKASI & BATERAI",
                    accentColor = TerminalColors.Amber,
                    modifier = Modifier.fillMaxWidth(),
                    onClick = { onNavigate("boot") }
                )
            }
        }

        item {
            AsciiBox(
                title = "RESET DATA & PENGATURAN",
                borderColor = TerminalColors.Red,
                titleColor = TerminalColors.Red
            ) {
                Text(
                    text = "Menghapus semua pencatatan transaksi, budget, inbox notifikasi, mereset saldo/Net Worth menjadi Rp 0, serta menghapus seluruh pengaturan (nama, PIN, API key).",
                    fontFamily = JetBrainsMonoFamily,
                    fontSize = 11.sp,
                    color = TerminalColors.PhosphorDim
                )
                Spacer(Modifier.height(8.dp))
                TerminalButton(
                    label = "RESET SEMUA PENCATATAN & SETTING",
                    accentColor = TerminalColors.Red,
                    modifier = Modifier.fillMaxWidth(),
                    onClick = { showResetConfirmDialog = true }
                )
            }
        }
    }

    if (showResetConfirmDialog) {
        AlertDialog(
            onDismissRequest = { showResetConfirmDialog = false },
            containerColor = TerminalColors.Surface,
            title = {
                Text(
                    text = "KONFIRMASI RESET TOTAL",
                    fontFamily = JetBrainsMonoFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp,
                    color = TerminalColors.Red
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "Tindakan ini akan menghapus SEMUA pencatatan transaksi, budget, inbox, aturan custom, mereset saldo & Total Net Worth menjadi Rp 0, serta menghapus SEMUA setting (nama profil, PIN/Biometric, dan DeepSeek API Key).",
                        fontFamily = JetBrainsMonoFamily,
                        fontSize = 12.sp,
                        color = TerminalColors.PhosphorDim
                    )
                    Text(
                        text = "Data yang dihapus tidak bisa dikembalikan. Apakah Anda yakin ingin lanjut?",
                        fontFamily = JetBrainsMonoFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.sp,
                        color = TerminalColors.Amber
                    )
                }
            },
            confirmButton = {
                TerminalButton(
                    label = "LANJUT RESET",
                    filled = true,
                    accentColor = TerminalColors.Red,
                    onClick = {
                        showResetConfirmDialog = false
                        onResetAll()
                    }
                )
            },
            dismissButton = {
                TerminalButton(
                    label = "BATAL",
                    accentColor = TerminalColors.Cyan,
                    onClick = { showResetConfirmDialog = false }
                )
            }
        )
    }
}
