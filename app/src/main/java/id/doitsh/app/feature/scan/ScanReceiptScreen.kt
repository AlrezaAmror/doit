package id.doitsh.app.feature.scan

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import id.doitsh.app.core.database.entity.TransactionType
import id.doitsh.app.core.designsystem.AsciiBox
import id.doitsh.app.core.designsystem.JetBrainsMonoFamily
import id.doitsh.app.core.designsystem.ShellPromptHeader
import id.doitsh.app.core.designsystem.TerminalButton
import id.doitsh.app.core.designsystem.TerminalColors
import java.io.File

@Composable
fun ScanReceiptScreen(
    uiState: ScanReceiptUiState,
    userHandle: String = "user",
    onImageCaptured: (Uri) -> Unit,
    onOcrTextChange: (String) -> Unit,
    onAnalyzeText: () -> Unit,
    onLoadSample: () -> Unit,
    onMerchantChange: (String) -> Unit,
    onAmountChange: (String) -> Unit,
    onTypeChange: (TransactionType) -> Unit,
    onCategoryChange: (String) -> Unit,
    onAccountChange: (String) -> Unit,
    onSaveToLedger: () -> Unit,
    onReset: () -> Unit,
    onOpenProfile: () -> Unit = {}
) {
    val context = LocalContext.current
    var pendingPhotoUri by remember { mutableStateOf<Uri?>(null) }

    val takePictureLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture()
    ) { success ->
        val uri = pendingPhotoUri
        if (success && uri != null) {
            onImageCaptured(uri)
        }
    }

    val pickImageLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri ->
        if (uri != null) {
            onImageCaptured(uri)
        }
    }

    fun launchCameraCapture() {
        val uri = createReceiptImageUri(context)
        pendingPhotoUri = uri
        takePictureLauncher.launch(uri)
    }

    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            launchCameraCapture()
        }
    }

    fun requestCameraAndCapture() {
        val granted = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.CAMERA
        ) == PackageManager.PERMISSION_GRANTED
        if (granted) {
            launchCameraCapture()
        } else {
            cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
        }
    }

    val isBusy = uiState.isScanningOcr || uiState.isAnalyzingAi

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            ShellPromptHeader(path = "scan", userHandle = userHandle)
        }

        if (!uiState.isApiConfigured) {
            item {
                AsciiBox(
                    title = "DEEPSEEK API KEY BELUM DIATUR",
                    borderColor = TerminalColors.Amber,
                    titleColor = TerminalColors.Amber
                ) {
                    Text(
                        text = "Masukkan DeepSeek API key Anda sendiri di tab PROFILE agar ekstraksi struk AI berjalan otomatis.",
                        fontFamily = JetBrainsMonoFamily,
                        fontSize = 11.sp,
                        color = TerminalColors.Amber
                    )
                    Spacer(Modifier.height(6.dp))
                    TerminalButton(
                        label = "ATUR API KEY DI PROFILE",
                        accentColor = TerminalColors.Cyan,
                        onClick = onOpenProfile
                    )
                }
            }
        }

        item {
            AsciiBox(
                title = "SCAN STRUK // ML KIT + DEEPSEEK",
                trailingHeaderText = if (uiState.isApiConfigured) "AI READY" else "NO KEY"
            ) {
                Text(
                    text = "Ambil foto struk dengan kamera atau pilih dari galeri. Teks dibaca on-device lalu diekstrak menjadi transaksi oleh DeepSeek.",
                    fontFamily = JetBrainsMonoFamily,
                    fontSize = 11.sp,
                    color = TerminalColors.PhosphorDim
                )
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    TerminalButton(
                        label = if (isBusy) "PROSES..." else "BUKA KAMERA",
                        filled = true,
                        modifier = Modifier.weight(1f),
                        onClick = { if (!isBusy) requestCameraAndCapture() }
                    )
                    TerminalButton(
                        label = "GALERI",
                        accentColor = TerminalColors.Cyan,
                        modifier = Modifier.weight(1f),
                        onClick = { if (!isBusy) pickImageLauncher.launch("image/*") }
                    )
                }
                Spacer(Modifier.height(6.dp))
                TerminalButton(
                    label = "TES STRUK CONTOH",
                    accentColor = TerminalColors.Amber,
                    modifier = Modifier.fillMaxWidth(),
                    onClick = { if (!isBusy) onLoadSample() }
                )

                uiState.statusMessage?.let { msg ->
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = "> $msg",
                        fontFamily = JetBrainsMonoFamily,
                        fontSize = 11.sp,
                        color = TerminalColors.Cyan
                    )
                }
                uiState.errorMessage?.let { err ->
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = "[ERR] $err",
                        fontFamily = JetBrainsMonoFamily,
                        fontSize = 11.sp,
                        color = TerminalColors.Red
                    )
                }
            }
        }

        if (uiState.hasResult) {
            item {
                AsciiBox(
                    title = "HASIL EKSTRAKSI STRUK",
                    trailingHeaderText = uiState.confidence?.uppercase(),
                    borderColor = TerminalColors.PhosphorGreen
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        TerminalButton(
                            label = "KELUAR (-)",
                            accentColor = TerminalColors.Red,
                            filled = uiState.type == TransactionType.EXPENSE,
                            modifier = Modifier.weight(1f),
                            onClick = { onTypeChange(TransactionType.EXPENSE) }
                        )
                        TerminalButton(
                            label = "MASUK (+)",
                            accentColor = TerminalColors.Cyan,
                            filled = uiState.type == TransactionType.INCOME,
                            modifier = Modifier.weight(1f),
                            onClick = { onTypeChange(TransactionType.INCOME) }
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = uiState.merchant,
                        onValueChange = onMerchantChange,
                        label = { Text("Merchant / Toko", fontFamily = JetBrainsMonoFamily, fontSize = 11.sp) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(6.dp))
                    OutlinedTextField(
                        value = uiState.amountText,
                        onValueChange = onAmountChange,
                        label = { Text("Total Nominal (Rp)", fontFamily = JetBrainsMonoFamily, fontSize = 11.sp) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(6.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = uiState.categorySlug,
                            onValueChange = onCategoryChange,
                            label = { Text("Kategori", fontFamily = JetBrainsMonoFamily, fontSize = 11.sp) },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = uiState.accountSlug,
                            onValueChange = onAccountChange,
                            label = { Text("Akun", fontFamily = JetBrainsMonoFamily, fontSize = 11.sp) },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }

                    if (uiState.items.isNotEmpty()) {
                        Spacer(Modifier.height(8.dp))
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(TerminalColors.Background)
                                .border(1.dp, TerminalColors.Border)
                                .padding(8.dp),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Text(
                                text = "ITEM TERDETEKSI:",
                                fontFamily = JetBrainsMonoFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 10.sp,
                                color = TerminalColors.MutedText
                            )
                            uiState.items.forEach { item ->
                                Text(
                                    text = "- $item",
                                    fontFamily = JetBrainsMonoFamily,
                                    fontSize = 11.sp,
                                    color = TerminalColors.PhosphorDim
                                )
                            }
                        }
                    }

                    Spacer(Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        TerminalButton(
                            label = "SIMPAN KE LEDGER",
                            filled = true,
                            modifier = Modifier.weight(1f),
                            onClick = onSaveToLedger
                        )
                        TerminalButton(
                            label = "RESET",
                            accentColor = TerminalColors.Red,
                            onClick = onReset
                        )
                    }
                }
            }
        }

        item {
            AsciiBox(title = "TEKS OCR / INPUT MANUAL") {
                OutlinedTextField(
                    value = uiState.ocrText,
                    onValueChange = onOcrTextChange,
                    label = { Text("Hasil OCR atau tempel teks struk...", fontFamily = JetBrainsMonoFamily, fontSize = 11.sp) },
                    minLines = 3,
                    maxLines = 8,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(8.dp))
                TerminalButton(
                    label = if (uiState.isAnalyzingAi) "MENGANALISIS..." else "ANALISIS TEKS DENGAN DEEPSEEK",
                    accentColor = TerminalColors.Cyan,
                    modifier = Modifier.fillMaxWidth(),
                    onClick = { if (!isBusy) onAnalyzeText() }
                )
            }
        }
    }
}

private fun createReceiptImageUri(context: Context): Uri {
    val dir = File(context.cacheDir, "receipts").apply { mkdirs() }
    val photoFile = File(dir, "receipt_${System.currentTimeMillis()}.jpg")
    return FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", photoFile)
}
