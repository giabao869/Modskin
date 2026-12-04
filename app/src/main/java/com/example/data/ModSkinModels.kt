package com.example.data

import androidx.annotation.Keep
import androidx.compose.ui.graphics.Color
import com.example.ui.theme.CardCreativePlum
import com.example.ui.theme.CardHdOlive
import com.example.ui.theme.CardHeroIndigo
import com.example.ui.theme.CardMapCobalt
import com.example.ui.theme.CardMixBronze
import com.example.ui.theme.CardPackBrown
import com.example.ui.theme.CardSafeGreen
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class MainTab {
    MOD_SKIN,
    FIX_LQ,
    AI_ASSISTANT,
    UPDATE,
    SETTINGS
}

enum class ExecutionMethod(
    val title: String,
    val shortBadge: String,
    val subtitle: String
) {
    STANDARD_SAF(
        title = "Tiêu chuẩn (SAF Android)",
        shortBadge = "SAF",
        subtitle = "Cấp quyền thư mục Android/data qua bộ chọn hệ thống Android, không cần Root hay PC."
    ),
    SHIZUKU(
        title = "Shizuku (Không cần Root)",
        shortBadge = "Shizuku",
        subtitle = "Dùng dịch vụ Shizuku để đọc, sửa và nạp tệp trực tiếp vào Android/data trên Android 11–15."
    ),
    ADB_WIFI(
        title = "ADB WiFi (Gỡ lỗi không dây)",
        shortBadge = "ADB WiFi",
        subtitle = "Kết nối cổng gỡ lỗi không dây (Wireless Debugging) để đẩy tệp và dọn tài nguyên trực tiếp vào LQ."
    );

    companion object {
        fun fromRaw(raw: String?): ExecutionMethod =
            entries.firstOrNull { it.name == raw } ?: STANDARD_SAF
    }
}

enum class ModCategoryFilter(val label: String) {
    ALL("Tất cả"),
    SKIN_LQ("Skin LQ"),
    SKIN_CHE("Skin Chế")
}

enum class ModCategoryKey(
    val title: String,
    val tag: String,
    val description: String,
    val filter: ModCategoryFilter,
    val cardColor: Color,
    val isHero: Boolean = false
) {
    SKIN_LQ(
        title = "Skin LQ",
        tag = "Chính hãng",
        description = "Gói mod skin Liên Quân chuẩn gốc, không lỗi mạng.",
        filter = ModCategoryFilter.SKIN_LQ,
        cardColor = CardHeroIndigo,
        isHero = true
    ),
    SKIN_CHE(
        title = "Skin Chế",
        tag = "Tùy biến",
        description = "Các bản skin chế model, hiệu ứng độc đáo từ cộng đồng.",
        filter = ModCategoryFilter.SKIN_CHE,
        cardColor = CardSafeGreen
    );

    companion object {
        fun fromRaw(raw: String): ModCategoryKey =
            entries.firstOrNull { it.name == raw } ?: SKIN_LQ
    }
}

data class SkinPackItem(
    val id: String,
    val title: String,
    val heroName: String,
    val category: ModCategoryKey,
    val downloadUrl: String,
    val displayUrl: String,
    val fileName: String,
    val versionTag: String,
    val description: String,
    val isUserCustom: Boolean = false,
    val downloaded: Boolean = false
)

data class RemoteDirEntry(
    val name: String,
    val pathOrUri: String,
    val isDirectory: Boolean,
    val sizeBytes: Long = 0L
)

data class UpdateChangelogEntry(
    val version: String,
    val date: String,
    val badge: String,
    val title: String,
    val highlights: List<String>
)

@Keep
@IgnoreExtraProperties
data class SavedModEntity(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val category: String = ModCategoryKey.SKIN_LQ.name,
    val downloadUrl: String = "",
    val fileName: String = "",
    val note: String? = null,
    val downloaded: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toCreateMap(uid: String): Map<String, Any> {
        val raw = mutableMapOf<String, Any?>(
            "userId" to uid,
            "title" to title.trim().take(80),
            "category" to ModCategoryKey.fromRaw(category).name,
            "downloadUrl" to downloadUrl.trim().take(500),
            "fileName" to fileName.trim().take(150),
            "note" to note?.trim()?.takeIf { it.isNotEmpty() }?.take(200),
            "downloaded" to downloaded,
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        )
        @Suppress("UNCHECKED_CAST")
        return raw.filterValues { it != null } as Map<String, Any>
    }
}

@Keep
@IgnoreExtraProperties
data class UserSettingsEntity(
    @DocumentId val id: String = "",
    val userId: String = "",
    val notifyOnComplete: Boolean = true,
    val autoResolveDirectLink: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

object BuiltInModCatalog {
    const val FIX_UPDATE_0_ZIP_URL =
        "https://www.mediafire.com/file/epzq38iwdn9qez5/0.zip/file"

    const val FIX_SKIN_RESOURCES_URL =
        "https://www.mediafire.com/file/xdkcejso5mmtzq0/Resources.zip/file"

    val fixUpdate0ZipPack = SkinPackItem(
        id = "fix_update_0_zip",
        title = "0.zip • Fix Lỗi Update",
        heroName = "Khôi phục gói cập nhật Liên Quân",
        category = ModCategoryKey.SKIN_LQ,
        downloadUrl = FIX_UPDATE_0_ZIP_URL,
        displayUrl = FIX_UPDATE_0_ZIP_URL,
        fileName = "0.zip",
        versionTag = "Fix Update • MediaFire",
        description = "Dùng khi muốn sửa lỗi mục Update hoặc cập nhật tài nguyên. Đã tải là tự nạp thẳng, chưa tải sẽ chạy ngầm kèm Bloom 0–100%."
    )

    val fixSkinResourcesPack = SkinPackItem(
        id = "fix_skin_resources_zip",
        title = "Resources.zip • Fix Lỗi Mod Skin",
        heroName = "Khôi phục thư mục Resources chuẩn LQ",
        category = ModCategoryKey.SKIN_LQ,
        downloadUrl = FIX_SKIN_RESOURCES_URL,
        displayUrl = FIX_SKIN_RESOURCES_URL,
        fileName = "Resources.zip",
        versionTag = "Fix Mod Skin • MediaFire",
        description = "Dùng khi Mod Skin bị lỗi hiển thị, thiếu hiệu ứng hoặc lỗi mạng. Tải chạy ngầm và tự động nạp vào com.garena.game.kgvn."
    )

    val defaultPacks: List<SkinPackItem> = listOf(
        SkinPackItem(
            id = "allain_vtk_30_11",
            title = "[adr] 30-11 Allain Vtk dạng thần.zip",
            heroName = "Allain - Vệ Thần Kiếm (Dạng Thần)",
            category = ModCategoryKey.SKIN_CHE,
            downloadUrl = "https://www.mediafire.com/file/5o1q7xvfqpevbqc/%5Badr%5D_30-11_Allain_Vtk_d%u1EA1ng_th%u1EA7n.zip/file",
            displayUrl = "https://www.mediafire.com/file/5o1q7xvfqpevbqc/[adr]_30-11_Allain_Vtk_dạng_thần.zip/file",
            fileName = "[adr]_30-11_Allain_Vtk_dạng_thần.zip",
            versionTag = "30-11 • Skin Chế",
            description = "Tệp mod skin Allain Vệ Thần Kiếm dạng thần (Skin Chế). Tải rồi sẽ tự cài ngay vào game."
        ),
        SkinPackItem(
            id = "allain_vtk_ma",
            title = "Allain Vtk Ma By ShiroOni3906 ADR.zip",
            heroName = "Allain - Vệ Thần Kiếm (Dạng Ma)",
            category = ModCategoryKey.SKIN_CHE,
            downloadUrl = "https://www.mediafire.com/file/4pz6ogpejiiba8t/Allain_Vtk_Ma_By_ShiroOni3906_ADR.zip/file",
            displayUrl = "https://www.mediafire.com/file/4pz6ogpejiiba8t/Allain_Vtk_Ma_By_ShiroOni3906_ADR.zip/file",
            fileName = "Allain_Vtk_Ma_By_ShiroOni3906_ADR.zip",
            versionTag = "ShiroOni3906 • Skin Chế",
            description = "Tệp mod skin Allain Vệ Thần Kiếm dạng ma (Skin Chế)."
        ),
        SkinPackItem(
            id = "edras_vtk_full",
            title = "Edras Vấn Tâm Kiếm Full.zip",
            heroName = "Edras - Vấn Tâm Kiếm (Full Hiệu Ứng)",
            category = ModCategoryKey.SKIN_CHE,
            downloadUrl = "https://www.mediafire.com/file/0achejeut5ipgzc/Edras_V%u1EA5n_T%E2m_Ki%u1EBFm_Full.zip/file",
            displayUrl = "https://www.mediafire.com/file/0achejeut5ipgzc/Edras_Vấn_Tâm_Kiếm_Full.zip/file",
            fileName = "Edras_Vấn_Tâm_Kiếm_Full.zip",
            versionTag = "Full Hiệu Ứng • Skin Chế",
            description = "Tệp mod Edras Vấn Tâm Kiếm Full hiệu ứng (Skin Chế)."
        ),
        SkinPackItem(
            id = "paine_megumi_mod",
            title = "Paine Megumi Mod.zip",
            heroName = "Paine - Megumi",
            category = ModCategoryKey.SKIN_LQ,
            downloadUrl = "https://www.mediafire.com/file/q213ul00mn0euz3/Mod.zip/file",
            displayUrl = "https://www.mediafire.com/file/q213ul00mn0euz3/Mod.zip/file",
            fileName = "Mod_Paine_Megumi.zip",
            versionTag = "Megumi • Skin LQ",
            description = "Tệp mod skin Paine Megumi (Skin LQ)."
        )
    )

    val changelogEntries: List<UpdateChangelogEntry> = listOf(
        UpdateChangelogEntry(
            version = "v1.5.0",
            date = "03/12/2026",
            badge = "Cực xịn",
            title = "Siêu nâng cấp Animation, Hiệu ứng Aurora & Sửa toàn bộ lỗi",
            highlights = listOf(
                "Hiệu ứng nền Aurora chuyển động mượt mà cùng chuyển đổi Giao diện Đen / Sáng mượt theo thời gian thực.",
                "Nâng cấp toàn diện vật lý chạm nảy Spring, viền sáng quét Shimmer Border và thẻ xuất hiện tuần tự trên cả 5 màn hình.",
                "Nâng cấp vòng Bloom 0–100% đa tầng phát sáng kèm quỹ đạo xoay, vệt quét Specular và hạt lấp lánh.",
                "Kiểm tra & sửa triệt để lỗi kiểm thử, cảnh báo biên dịch, an toàn WebView MediaFire và logic kết nối ADB/SAF."
            )
        ),
        UpdateChangelogEntry(
            version = "v1.4.0",
            date = "03/12/2026",
            badge = "Trước đó",
            title = "Trợ lý AI Groq 120B, Đăng ký/Đăng nhập & Auto-cài thông minh",
            highlights = listOf(
                "Tích hợp Trợ lý AI Groq 120B (openai/gpt-oss-120b) hỗ trợ Kiểm tra máy, Sửa lỗi chi tiết và Hướng dẫn người mới từng bước.",
                "Tải skin thông minh: tệp nào đã tải về máy sẽ bỏ qua bước tải lại và tự động giải nén cài thẳng vào game; chưa tải sẽ chạy ngầm kèm Bloom 0–100% rồi tự cài.",
                "Bổ sung nút Fix Update (0.zip) ngay trong tab Update và nút Fix lỗi Mod Skin (Resources.zip) ngay trong tab Mod Skin.",
                "Chia lại các tab Mod Skin gọn hợp lý (Tất cả, Skin Tướng, Gói & Mix, Cộng đồng & Map) và thay đăng nhập Google/Facebook thành Đăng ký / Đăng nhập tài khoản riêng."
            )
        ),
        UpdateChangelogEntry(
            version = "v1.3.0",
            date = "03/12/2026",
            badge = "Trước đó",
            title = "Tải chạy ngầm, Bloom 0–100%, Giao diện Đen/Sáng & Hồ sơ",
            highlights = listOf(
                "Hỗ trợ tải chạy ngầm bằng dịch vụ nền (Foreground Service) và thẻ thu gọn nổi.",
                "Nâng cấp hiệu ứng tải 0–100% phát sáng Bloom kèm tốc độ tải trực tiếp (MB/s).",
                "Thêm công tắc Giao diện Tối (Đen) / Sáng và chỉnh sửa hồ sơ trong Cài đặt."
            )
        ),
        UpdateChangelogEntry(
            version = "v1.2.0",
            date = "03/12/2026",
            badge = "Trước đó",
            title = "Hoàn thiện Shizuku UserService, ADB WiFi & Tự mở thư mục LQ",
            highlights = listOf(
                "Tích hợp Shizuku SDK với AIDL UserService tự mở /storage/emulated/0/Android/data/com.garena.game.kgvn.",
                "Hoàn thiện giao thức ADB WiFi TCP khóa RSA và trình duyệt SAF Android/data."
            )
        )
    )
}
