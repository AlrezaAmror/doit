package id.doitsh.app.data.remote

import id.doitsh.app.core.database.entity.TransactionType
import id.doitsh.app.core.datastore.SecureApiKeyStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull
import kotlinx.serialization.json.put
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton

data class DoitChatMessage(
    val role: String, // "user" atau "assistant"
    val content: String
)

data class ReceiptExtraction(
    val merchant: String,
    val amountIdr: Long,
    val type: TransactionType,
    val categorySlug: String,
    val accountSlug: String,
    val items: List<String>,
    val confidence: String,
    val notes: String
)

@Singleton
class DeepSeekClient @Inject constructor(
    private val apiKeyStore: SecureApiKeyStore
) {

    private val json = Json { ignoreUnknownKeys = true }
    private val jsonMediaType = "application/json; charset=utf-8".toMediaType()
    private val client = OkHttpClient.Builder()
        .connectTimeout(25, TimeUnit.SECONDS)
        .readTimeout(45, TimeUnit.SECONDS)
        .writeTimeout(25, TimeUnit.SECONDS)
        .build()

    val isConfigured: Boolean
        get() = apiKeyStore.isConfigured()

    val isConfiguredFlow: Flow<Boolean> = apiKeyStore.customApiKey.map {
        apiKeyStore.isConfigured()
    }

    suspend fun parseReceiptOcr(ocrText: String): Result<ReceiptExtraction> = withContext(Dispatchers.IO) {
        val apiKey = apiKeyStore.getEffectiveApiKey()
        if (apiKey.isBlank()) {
            return@withContext Result.failure(
                IllegalStateException("DeepSeek API Key belum diatur. Buka tab PROFILE untuk memasukkan API key DeepSeek Anda.")
            )
        }

        val systemPrompt = """
            Kamu adalah parser struk belanja Indonesia untuk aplikasi keuangan terminal doit.sh.
            Ekstrak informasi transaksi dari teks OCR struk dan balas HANYA dengan JSON valid tanpa markdown fence.
            Skema JSON wajib:
            {
              "merchant": "Nama toko/merchant ringkas",
              "amountIdr": 45000,
              "type": "EXPENSE",
              "categorySlug": "food",
              "accountSlug": "cash",
              "items": ["Item 1 x1 Rp 20.000"],
              "confidence": "high",
              "notes": "Ringkasan singkat"
            }
            Aturan:
            - amountIdr harus bilangan bulat Rupiah (GRAND TOTAL / TOTAL BAYAR), bukan uang tunai atau kembalian.
            - type hanya "EXPENSE" atau "INCOME".
            - categorySlug pilih satu: food, transport, bills, shopping, health, entertainment, transfer, income, refund, other.
            - accountSlug pilih satu: cash, bca, mandiri, bri, bni, bsi, seabank, jago, blu, cimb, gopay, ovo, dana, shopeepay, linkaja.
            - confidence: "high", "medium", atau "low".
        """.trimIndent()

        val payload = buildJsonObject {
            put("model", "deepseek-chat")
            put("temperature", 0.1)
            put("response_format", buildJsonObject { put("type", "json_object") })
            put("messages", buildJsonArray {
                add(buildJsonObject {
                    put("role", "system")
                    put("content", systemPrompt)
                })
                add(buildJsonObject {
                    put("role", "user")
                    put("content", "Teks OCR struk:\n\n${ocrText.take(6000)}")
                })
            })
        }

        executeCompletion(apiKey, payload).mapCatching { content ->
            val cleaned = content
                .replace(Regex("^```(?:json)?\\s*", RegexOption.IGNORE_CASE), "")
                .replace(Regex("\\s*```$"), "")
                .trim()
            val obj = json.parseToJsonElement(cleaned).jsonObject
            parseExtractionJson(obj)
        }
    }

    suspend fun chatWithDoitAi(
        messages: List<DoitChatMessage>,
        ledgerSummary: String
    ): Result<String> = withContext(Dispatchers.IO) {
        val apiKey = apiKeyStore.getEffectiveApiKey()
        if (apiKey.isBlank()) {
            return@withContext Result.failure(
                IllegalStateException("DeepSeek API Key belum diatur. Buka tab PROFILE untuk memasukkan API key DeepSeek Anda.")
            )
        }

        val systemPrompt = """
            Kamu adalah doit.ai, asisten keuangan pribadi di dalam aplikasi Android terminal doit.sh.
            Jawab dalam Bahasa Indonesia yang ringkas, jelas, dan langsung pada intinya (maksimal 5 kalimat atau bullet singkat).
            Gunakan format Rupiah (Rp) saat menyebut nominal.
            Gunakan data ledger pengguna berikut untuk menjawab pertanyaan secara akurat:

            $ledgerSummary
        """.trimIndent()

        val payload = buildJsonObject {
            put("model", "deepseek-chat")
            put("temperature", 0.4)
            put("max_tokens", 500)
            put("messages", buildJsonArray {
                add(buildJsonObject {
                    put("role", "system")
                    put("content", systemPrompt)
                })
                messages.takeLast(12).forEach { msg ->
                    add(buildJsonObject {
                        put("role", if (msg.role == "assistant") "assistant" else "user")
                        put("content", msg.content.take(2000))
                    })
                }
            })
        }

        executeCompletion(apiKey, payload)
    }

    private fun executeCompletion(apiKey: String, payload: JsonObject): Result<String> {
        return runCatching {
            val request = Request.Builder()
                .url("https://api.deepseek.com/chat/completions")
                .addHeader("Authorization", "Bearer $apiKey")
                .addHeader("Content-Type", "application/json")
                .post(payload.toString().toRequestBody(jsonMediaType))
                .build()

            client.newCall(request).execute().use { response ->
                val rawBody = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    val detail = runCatching {
                        json.parseToJsonElement(rawBody).jsonObject["error"]
                            ?.jsonObject?.get("message")?.jsonPrimitive?.contentOrNull
                    }.getOrNull()
                    throw IllegalStateException("DeepSeek API error (${response.code}): ${detail ?: rawBody.take(180)}")
                }
                val root = json.parseToJsonElement(rawBody).jsonObject
                val content = root["choices"]
                    ?.jsonArray?.firstOrNull()
                    ?.jsonObject?.get("message")
                    ?.jsonObject?.get("content")
                    ?.jsonPrimitive?.contentOrNull
                    ?.trim()
                if (content.isNullOrBlank()) {
                    throw IllegalStateException("Respons kosong dari DeepSeek API.")
                }
                content
            }
        }
    }

    private fun parseExtractionJson(obj: JsonObject): ReceiptExtraction {
        val allowedCategories = setOf(
            "food", "transport", "bills", "shopping", "health",
            "entertainment", "transfer", "income", "refund", "other"
        )
        val allowedAccounts = setOf(
            "cash", "bca", "mandiri", "bri", "bni", "bsi", "seabank",
            "jago", "blu", "cimb", "gopay", "ovo", "dana", "shopeepay", "linkaja"
        )

        val merchant = obj["merchant"]?.jsonPrimitive?.contentOrNull?.trim().orEmpty()
            .ifBlank { "Merchant Struk" }

        val amountEl = obj["amountIdr"] as? JsonPrimitive
        val amountIdr = amountEl?.longOrNull
            ?: amountEl?.contentOrNull?.replace(Regex("[^0-9]"), "")?.toLongOrNull()
            ?: 0L

        val typeStr = obj["type"]?.jsonPrimitive?.contentOrNull?.uppercase()
        val type = if (typeStr == "INCOME") TransactionType.INCOME else TransactionType.EXPENSE

        val rawCat = obj["categorySlug"]?.jsonPrimitive?.contentOrNull?.lowercase()?.trim()
        val categorySlug = if (rawCat in allowedCategories) rawCat!! else "other"

        val rawAcc = obj["accountSlug"]?.jsonPrimitive?.contentOrNull?.lowercase()?.trim()
        val accountSlug = if (rawAcc in allowedAccounts) rawAcc!! else "cash"

        val items = (obj["items"] as? JsonArray)
            ?.mapNotNull { (it as? JsonPrimitive)?.contentOrNull?.trim() }
            ?.filter { it.isNotBlank() }
            ?: emptyList()

        val confidence = obj["confidence"]?.jsonPrimitive?.contentOrNull?.lowercase() ?: "medium"
        val notes = obj["notes"]?.jsonPrimitive?.contentOrNull?.trim().orEmpty()

        return ReceiptExtraction(
            merchant = merchant,
            amountIdr = amountIdr.coerceAtLeast(0L),
            type = type,
            categorySlug = categorySlug,
            accountSlug = accountSlug,
            items = items,
            confidence = confidence,
            notes = notes
        )
    }
}
