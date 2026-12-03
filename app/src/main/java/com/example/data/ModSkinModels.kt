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
    HERO_SKINS("Skin Tướng"),
    PACKS_AND_MIX("Gói & Mix"),
    COMMUNITY_AND_MAP("Cộng đồng & Map")
}

enum class ModCategoryKey(
    val title: String,
    val tag: String,
    val description: String,
    val filter: ModCategoryFilter,
    val cardColor: Color,
    val isHero: Boolean = false
) {
    SKIN_CO_BAN(
        title = "Skin cơ bản",
        tag = "Phổ biến",
        description = "Áp dụng được nhiều skin, tỉ lệ lỗi mạng khoảng 20%.",
        filter = ModCategoryFilter.HERO_SKINS,
        cardColor = CardHeroIndigo,
        isHero = true
    ),
    SKIN_AN_TOAN(
        title = "Skin an toàn",
        tag = "Ổn định",
        description = "Không lỗi mạng, đổi lại là thiếu hiệu ứng.",
        filter = ModCategoryFilter.HERO_SKINS,
        cardColor = CardSafeGreen
    ),
    SKIN_NANG_CAO(
        title = "Skin nâng cao",
        tag = "Hiệu ứng HD",
        description = "Mở hiệu ứng ở mức HD cho toàn bộ cài đặt.",
        filter = ModCategoryFilter.HERO_SKINS,
        cardColor = CardHdOlive
    ),
    GOI_SKIN(
        title = "Gói skin",
        tag = "Trọn bộ",
        description = "Bản tùy biến đóng sẵn thành một gói, không chỉnh sửa được.",
        filter = ModCategoryFilter.PACKS_AND_MIX,
        cardColor = CardPackBrown
    ),
    SKIN_THAP_CAM(
        title = "Skin thập cẩm",
        tag = "Mix Skill",
        description = "Trộn ngoại hình và hiệu ứng của mọi skin, tỉ lệ lỗi mạng cao.",
        filter = ModCategoryFilter.PACKS_AND_MIX,
        cardColor = CardMixBronze
    ),
    SKIN_SANG_TAO(
        title = "Skin sáng tạo",
        tag = "Cộng đồng",
        description = "Các bản chế model và hiệu ứng do cộng đồng làm.",
        filter = ModCategoryFilter.COMMUNITY_AND_MAP,
        cardColor = CardCreativePlum
    ),
    TUY_BIEN_BAN_DO(
        title = "Tùy biến bản đồ",
        tag = "Map Mod",
        description = "Thay bản đồ trong trò chơi thành một bản đồ hoàn toàn mới.",
        filter = ModCategoryFilter.COMMUNITY_AND_MAP,
        cardColor = CardMapCobalt
    );

    companion object {
        fun fromRaw(raw: String): ModCategoryKey =
            entries.firstOrNull { it.name == raw } ?: SKIN_CO_BAN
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
    val category: String = ModCategoryKey.SKIN_CO_BAN.name,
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
    const val ALLAIN_VTK_PAGE_URL =
        "https://www.mediafire.com/file/bpa9w3oai26gseo/%5Badr%5D+30-11+Allain+Vtk+da%CC%A3ng+tha%CC%82%CC%80n.zip/file"

    const val ALLAIN_VTK_DISPLAY_URL =
        "https://www.mediafire.com/file/bpa9w3oai26gseo/[adr]+30-11+Allain+Vtk+dạng+thần.zip/file"

    const val FIX_UPDATE_0_ZIP_URL =
        "https://www.mediafire.com/file/epzq38iwdn9qez5/0.zip/file"

    const val FIX_SKIN_RESOURCES_URL =
        "https://www.mediafire.com/file/xdkcejso5mmtzq0/Resources.zip/file"

    val fixUpdate0ZipPack = SkinPackItem(
        id = "fix_update_0_zip",
        title = "0.zip • Fix Lỗi Update",
        heroName = "Khôi phục gói cập nhật Liên Quân",
        category = ModCategoryKey.GOI_SKIN,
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
        category = ModCategoryKey.SKIN_AN_TOAN,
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
            category = ModCategoryKey.SKIN_CO_BAN,
            downloadUrl = ALLAIN_VTK_PAGE_URL,
            displayUrl = ALLAIN_VTK_DISPLAY_URL,
            fileName = "[adr] 30-11 Allain Vtk dạng thần.zip",
            versionTag = "30-11 • ADR • MediaFire",
            description = "Tệp mod skin Allain Vệ Thần Kiếm dạng thần cho Android. Tải rồi sẽ tự cài ngay vào game, chưa tải sẽ chạy ngầm với Bloom 0–100%."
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
