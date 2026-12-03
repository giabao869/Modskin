package com.example.data

import com.example.BuildConfig
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject

data class AiChatMessage(
    val id: String,
    val isUser: Boolean,
    val content: String,
    val timestampLabel: String = ""
)

data class AppDiagnosticSnapshot(
    val gameInstalled: Boolean,
    val gamePackage: String?,
    val gameVersion: String?,
    val executionMethod: ExecutionMethod,
    val shizukuStatusText: String,
    val adbReachable: Boolean?,
    val hasSafGrant: Boolean,
    val browserPath: String,
    val downloadedPackCount: Int,
    val modTarReady: Boolean,
    val updateFix0ZipReady: Boolean,
    val resourcesFixZipReady: Boolean,
    val lastActionSummary: String?
)

class GroqAiAssistantClient {

    private val client = OkHttpClient.Builder()
        .connectTimeout(25, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .writeTimeout(30, TimeUnit.SECONDS)
        .build()

    fun isApiKeyConfigured(): Boolean {
        val key = BuildConfig.GROQ_API_KEY.trim()
        return key.isNotEmpty() && key != PLACEHOLDER_KEY
    }

    suspend fun askGroq120B(
        userPrompt: String,
        history: List<AiChatMessage>,
        snapshot: AppDiagnosticSnapshot
    ): Result<String> = withContext(Dispatchers.IO) {
        val apiKey = BuildConfig.GROQ_API_KEY.trim()
        if (apiKey.isEmpty() || apiKey == PLACEHOLDER_KEY) {
            return@withContext Result.failure(
                IllegalStateException(
                    "Chưa cấu hình GROQ_API_KEY trong Secrets của AI Studio. Hãy mở bảng Secrets, thêm biến GROQ_API_KEY rồi build lại ứng dụng."
                )
            )
        }

        try {
            val messagesArray = JSONArray().apply {
                put(
                    JSONObject()
                        .put("role", "system")
                        .put("content", buildSystemPrompt(snapshot))
                )
                history.takeLast(8).forEach { msg ->
                    put(
                        JSONObject()
                            .put("role", if (msg.isUser) "user" else "assistant")
                            .put("content", msg.content)
                    )
                }
                put(
                    JSONObject()
                        .put("role", "user")
                        .put("content", userPrompt.trim())
                )
            }

            val payload = JSONObject()
                .put("model", MODEL_ID)
                .put("messages", messagesArray)
                .put("reasoning_effort", "medium")
                .put("temperature", 0.35)
                .put("max_completion_tokens", 1200)

            val body = payload.toString().toRequestBody("application/json; charset=utf-8".toMediaType())
            val request = Request.Builder()
                .url(GROQ_CHAT_COMPLETIONS_URL)
                .header("Authorization", "Bearer $apiKey")
                .header("Content-Type", "application/json")
                .post(body)
                .build()

            client.newCall(request).execute().use { response ->
                val rawBody = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    val errMsg = runCatching {
                        JSONObject(rawBody).optJSONObject("error")?.optString("message")
                    }.getOrNull()?.takeIf { it.isNotBlank() }
                        ?: "Groq API trả về lỗi HTTP ${response.code}"
                    return@withContext Result.failure(IllegalStateException(errMsg))
                }

                val json = JSONObject(rawBody)
                val choices = json.optJSONArray("choices")
                val content = choices
                    ?.optJSONObject(0)
                    ?.optJSONObject("message")
                    ?.optString("content")
                    ?.trim()

                if (content.isNullOrBlank()) {
                    return@withContext Result.failure(
                        IllegalStateException("Groq 120B không trả về nội dung phản hồi.")
                    )
                }
                Result.success(content)
            }
        } catch (t: Throwable) {
            Result.failure(
                IllegalStateException(t.localizedMessage ?: "Không thể kết nối máy chủ Groq AI.")
            )
        }
    }

    private fun buildSystemPrompt(s: AppDiagnosticSnapshot): String = buildString {
        appendLine("Bạn là Trợ lý AI Pro Mod Skin (chạy mô hình Groq 120B) chuyên hỗ trợ Liên Quân Mobile Android (com.garena.game.kgvn).")
        appendLine("Nhiệm vụ chính của bạn:")
        appendLine("1. KIỂM TRA: Đọc trạng thái hiện tại của thiết bị/ứng dụng bên dưới để kiểm tra thiếu bước nào (Shizuku/ADB WiFi/SAF, thư mục game, tệp mod).")
        appendLine("2. SỬA LỖI: Khi người dùng gặp lỗi tải, lỗi 20% mạng, đen màn hình, thiếu Resources, hoặc lỗi nạp Update, hãy chỉ đúng tệp cần dùng:")
        appendLine("   - Fix lỗi tab Update / khôi phục dữ liệu cập nhật: gói `0.zip` (Fix Update).")
        appendLine("   - Fix lỗi tab Mod Skin / lỗi thiếu hiệu ứng, mất tài nguyên: gói `Resources.zip` (Fix Mod Skin).")
        appendLine("   - Fix tổng hợp toàn bộ: `mod.tar` (FIX AUTO PRO).")
        appendLine("3. HƯỚNG DẪN NGƯỜI MỚI: Giải thích từng bước ngắn gọn, dễ hiểu bằng tiếng Việt có dấu, không nói dài dòng.")
        appendLine()
        appendLine("--- TRẠNG THÁI HIỆN TẠI CỦA MÁY NGƯỜI DÙNG ---")
        appendLine("- Liên Quân đã cài: ${if (s.gameInstalled) "Có (${s.gamePackage} v${s.gameVersion})" else "Chưa phát hiện"}")
        appendLine("- Phương thức chạy đang chọn: ${s.executionMethod.title} (${s.executionMethod.shortBadge})")
        appendLine("- Shizuku: ${s.shizukuStatusText}")
        appendLine("- ADB WiFi đạt kết nối: ${s.adbReachable ?: "Chưa kiểm tra"}")
        appendLine("- Quyền SAF Android/data: ${if (s.hasSafGrant) "Đã cấp" else "Chưa cấp"}")
        appendLine("- Thư mục trình duyệt đang mở: ${s.browserPath.ifBlank { "Chưa mở" }}")
        appendLine("- Số gói mod đã tải: ${s.downloadedPackCount}")
        appendLine("- mod.tar trên máy: ${if (s.modTarReady) "Sẵn sàng" else "Chưa tải"}")
        appendLine("- Gói 0.zip (Fix Update) trên máy: ${if (s.updateFix0ZipReady) "Sẵn sàng" else "Chưa tải"}")
        appendLine("- Gói Resources.zip (Fix Mod Skin) trên máy: ${if (s.resourcesFixZipReady) "Sẵn sàng" else "Chưa tải"}")
        if (!s.lastActionSummary.isNullOrBlank()) {
            appendLine("- Kết quả thao tác gần nhất: ${s.lastActionSummary}")
        }
    }

    companion object {
        const val GROQ_CHAT_COMPLETIONS_URL = "https://api.groq.com/openai/v1/chat/completions"
        const val MODEL_ID = "openai/gpt-oss-120b"
        private const val PLACEHOLDER_KEY = "GROQ_API_KEY_PLACEHOLDER"
    }
}
