package id.doitsh.app.feature.scan

import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import id.doitsh.app.core.database.entity.TransactionSource
import id.doitsh.app.core.database.entity.TransactionType
import id.doitsh.app.data.remote.DeepSeekClient
import id.doitsh.app.data.repository.LedgerRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import javax.inject.Inject

data class ScanReceiptUiState(
    val isApiConfigured: Boolean = false,
    val isScanningOcr: Boolean = false,
    val isAnalyzingAi: Boolean = false,
    val ocrText: String = "",
    val merchant: String = "",
    val amountText: String = "",
    val type: TransactionType = TransactionType.EXPENSE,
    val categorySlug: String = "food",
    val accountSlug: String = "cash",
    val items: List<String> = emptyList(),
    val confidence: String? = null,
    val notes: String = "",
    val statusMessage: String? = null,
    val errorMessage: String? = null,
    val hasResult: Boolean = false
)

@HiltViewModel
class ScanReceiptViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val deepSeekClient: DeepSeekClient,
    private val ledgerRepository: LedgerRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(
        ScanReceiptUiState(isApiConfigured = deepSeekClient.isConfigured)
    )
    val uiState: StateFlow<ScanReceiptUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            deepSeekClient.isConfiguredFlow.collect { configured ->
                _uiState.update { it.copy(isApiConfigured = configured) }
            }
        }
    }

    fun processImageUri(uri: Uri) {
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isScanningOcr = true,
                    errorMessage = null,
                    statusMessage = "Membaca teks struk dengan ML Kit OCR..."
                )
            }
            val ocrResult = runCatching {
                val image = InputImage.fromFilePath(context, uri)
                val recognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
                try {
                    recognizer.process(image).await().text.trim()
                } finally {
                    recognizer.close()
                }
            }

            ocrResult.onFailure { err ->
                _uiState.update {
                    it.copy(
                        isScanningOcr = false,
                        statusMessage = null,
                        errorMessage = "OCR gagal membaca foto: ${err.message}"
                    )
                }
            }.onSuccess { extractedText ->
                if (extractedText.isBlank()) {
                    _uiState.update {
                        it.copy(
                            isScanningOcr = false,
                            statusMessage = null,
                            errorMessage = "Tidak ada teks terbaca pada foto struk. Coba foto ulang di tempat terang."
                        )
                    }
                    return@onSuccess
                }
                _uiState.update {
                    it.copy(
                        isScanningOcr = false,
                        ocrText = extractedText
                    )
                }
                analyzeOcrWithDeepSeek(extractedText)
            }
        }
    }

    fun analyzeOcrWithDeepSeek(rawText: String = _uiState.value.ocrText) {
        val cleaned = rawText.trim()
        if (cleaned.isBlank()) {
            _uiState.update { it.copy(errorMessage = "Teks struk masih kosong.") }
            return
        }
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    ocrText = cleaned,
                    isAnalyzingAi = true,
                    errorMessage = null,
                    statusMessage = "Menganalisis struk dengan doit.ai (DeepSeek)..."
                )
            }
            deepSeekClient.parseReceiptOcr(cleaned)
                .onSuccess { res ->
                    _uiState.update {
                        it.copy(
                            isAnalyzingAi = false,
                            merchant = res.merchant,
                            amountText = if (res.amountIdr > 0L) res.amountIdr.toString() else "",
                            type = res.type,
                            categorySlug = res.categorySlug,
                            accountSlug = res.accountSlug,
                            items = res.items,
                            confidence = res.confidence,
                            notes = res.notes,
                            hasResult = true,
                            statusMessage = "Struk berhasil dibaca (${res.confidence.uppercase()}). Cek detail lalu simpan."
                        )
                    }
                }
                .onFailure { err ->
                    _uiState.update {
                        it.copy(
                            isAnalyzingAi = false,
                            hasResult = true,
                            statusMessage = null,
                            errorMessage = err.message ?: "Gagal menghubungi DeepSeek API."
                        )
                    }
                }
        }
    }

    fun updateOcrText(text: String) {
        _uiState.update { it.copy(ocrText = text) }
    }

    fun updateMerchant(value: String) {
        _uiState.update { it.copy(merchant = value) }
    }

    fun updateAmount(value: String) {
        _uiState.update { it.copy(amountText = value.filter(Char::isDigit)) }
    }

    fun updateType(type: TransactionType) {
        _uiState.update { it.copy(type = type) }
    }

    fun updateCategory(value: String) {
        _uiState.update { it.copy(categorySlug = value.lowercase().trim()) }
    }

    fun updateAccount(value: String) {
        _uiState.update { it.copy(accountSlug = value.lowercase().trim()) }
    }

    fun loadSampleReceipt() {
        val sample = """
            KOPI KENANGAN SUDIRMAN
            16/12/2026 14:22
            1x Kopi Kenangan Mantan L   28.000
            1x Roti Cokelat             18.000
            Subtotal                    46.000
            PB1 10%                      4.600
            GRAND TOTAL                 50.600
            QRIS BCA                    50.600
            TERIMA KASIH
        """.trimIndent()
        analyzeOcrWithDeepSeek(sample)
    }

    fun saveToLedger(onSaved: () -> Unit) {
        val current = _uiState.value
        val amount = current.amountText.toLongOrNull() ?: 0L
        if (amount <= 0L) {
            _uiState.update { it.copy(errorMessage = "Nominal harus lebih dari 0.") }
            return
        }
        viewModelScope.launch {
            ledgerRepository.recordTransaction(
                accountSlug = current.accountSlug.ifBlank { "cash" },
                type = current.type,
                amountIdr = amount,
                merchantOrNote = current.merchant.ifBlank { "Struk Belanja" },
                categorySlug = current.categorySlug.ifBlank { "other" },
                source = TransactionSource.MANUAL,
                tagsCsv = "receipt,ai"
            )
            _uiState.update {
                ScanReceiptUiState(
                    isApiConfigured = deepSeekClient.isConfigured,
                    statusMessage = "Transaksi struk tersimpan ke ledger!"
                )
            }
            onSaved()
        }
    }

    fun reset() {
        _uiState.value = ScanReceiptUiState(isApiConfigured = deepSeekClient.isConfigured)
    }
}
