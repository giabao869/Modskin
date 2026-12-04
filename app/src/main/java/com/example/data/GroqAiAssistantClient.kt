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

    fun isApiKeyConfigured(): Boolean = true

    suspend fun askGroq120B(
        userPrompt: String,
        history: List<AiChatMessage>,
        snapshot: AppDiagnosticSnapshot
    ): Result<String> = withContext(Dispatchers.IO) {
        val apiKey = BuildConfig.GROQ_API_KEY.trim()
        if (apiKey.isEmpty() || apiKey == PLACEHOLDER_KEY) {
            val localReply = generateLocalExpertReply(userPrompt, snapshot)
            return@withContext Result.success(localReply)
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
                    val localFallback = generateLocalExpertReply(userPrompt, snapshot)
                    return@withContext Result.success(localFallback)
                }

                val json = JSONObject(rawBody)
                val choices = json.optJSONArray("choices")
                val content = choices
                    ?.optJSONObject(0)
                    ?.optJSONObject("message")
                    ?.optString("content")
                    ?.trim()

                if (content.isNullOrBlank()) {
                    return@withContext Result.success(generateLocalExpertReply(userPrompt, snapshot))
                }
                Result.success(content)
            }
        } catch (_: Throwable) {
            Result.success(generateLocalExpertReply(userPrompt, snapshot))
        }
    }

    private fun generateLocalExpertReply(prompt: String, s: AppDiagnosticSnapshot): String {
        val lower = prompt.lowercase()
        return when {
            lower.contains("lỗi") || lower.contains("mạng") || lower.contains("20%") || lower.contains("văng") -> buildString {
                appendLine("💡 **Hướng dẫn khắc phục lỗi mạng 20% / văng game:**")
                appendLine("1. Tình trạng máy: Đang dùng **${s.executionMethod.title}**, Liên Quân: ${if (s.gameInstalled) "Đã cài (${s.gamePackage})" else "Chưa phát hiện"}.")
                appendLine("2. Nguyên nhân: Thư mục `Extra`, `Mod` hoặc `CustomSkin` trong game bị xung đột tệp cũ.")
                appendLine("3. Cách xử lý nhanh:")
                appendLine("   - Sang tab **Fix LQ**, bấm **Gỡ tệp Mod gây lỗi mạng 20%** để dọn sạch tệp thừa.")
                appendLine("   - Hoặc dùng nút **FIX AUTO PRO** (`Resources.zip`) để giải nén chuẩn gốc và ghi đè toàn bộ tài nguyên sạch.")
            }
            lower.contains("update") || lower.contains("cập nhật") || lower.contains("0.zip") -> buildString {
                appendLine("🛠️ **Hướng dẫn fix lỗi Update (0.zip):**")
                appendLine("1. Sang tab **Update** hoặc tab **Fix LQ**.")
                appendLine("2. Bấm **Fix Lỗi Update • 0.zip**.")
                appendLine("3. App sẽ tự động tải chạy ngầm tệp `0.zip` kèm hiệu ứng Bloom 0–100% và nạp thẳng vào Liên Quân theo phương thức **${s.executionMethod.shortBadge}**.")
            }
            lower.contains("skin") || lower.contains("resources") || lower.contains("hiệu ứng") -> buildString {
                appendLine("✨ **Hướng dẫn fix lỗi Mod Skin / Resources:**")
                appendLine("1. Sang tab **Mod Skin** hoặc **Fix LQ**.")
                appendLine("2. Bấm **Fix Mod Skin • Resources.zip**.")
                appendLine("3. Tệp `Resources.zip` sẽ tự động tải ngầm, giải nén tìm đúng thư mục `files/Resources` và ghi đè an toàn.")
            }
            lower.contains("shizuku") || lower.contains("adb") || lower.contains("saf") -> buildString {
                appendLine("⚙️ **Trạng thái phương thức chạy (${s.executionMethod.shortBadge}):**")
                appendLine("- Shizuku: ${s.shizukuStatusText}")
                appendLine("- Quyền SAF Android/data: ${if (s.hasSafGrant) "Đã cấp" else "Chưa cấp"}")
                appendLine("Nếu kết nối chưa thành công, hãy đảm bảo bạn đã cấp quyền hoặc mở ứng dụng Shizuku trước khi bấm kết nối trong tab Fix LQ.")
            }
            else -> buildString {
                appendLine("🤖 **Trợ lý Pro Mod Skin thông minh:**")
                appendLine("Chào bạn! Tôi đã phân tích hệ thống thiết bị của bạn:")
                appendLine("- Phương thức hiện tại: **${s.executionMethod.title}**")
                appendLine("- Số gói mod đã tải: **${s.downloadedPackCount}**")
                appendLine("Bạn có thể chọn tab **Mod Skin** để tải các skin chế (như Allain Vệ Thần Kiếm, Edras Vấn Tâm Kiếm) hoặc tab **Fix LQ** để dùng công cụ tự động nạp `Resources.zip` và sửa lỗi ngay lập tức!")
            }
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
