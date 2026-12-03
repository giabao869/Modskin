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
    COMMUNITY("Cộng đồng")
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
        filter = ModCategoryFilter.SKIN_LQ,
        cardColor = CardHeroIndigo,
        isHero = true
    ),
    SKIN_AN_TOAN(
        title = "Skin an toàn",
        tag = "Ổn định",
        description = "Không lỗi mạng, đổi lại là thiếu hiệu ứng.",
        filter = ModCategoryFilter.SKIN_LQ,
        cardColor = CardSafeGreen
    ),
    GOI_SKIN(
        title = "Gói skin",
        tag = "Trọn bộ",
        description = "Bản tùy biến đóng sẵn thành một gói, không chỉnh sửa được.",
        filter = ModCategoryFilter.SKIN_LQ,
        cardColor = CardPackBrown
    ),
    SKIN_SANG_TAO(
        title = "Skin sáng tạo",
        tag = "Cộng đồng",
        description = "Các bản chế model và hiệu ứng do cộng đồng làm.",
        filter = ModCategoryFilter.COMMUNITY,
        cardColor = CardCreativePlum
    ),
    TUY_BIEN_BAN_DO(
        title = "Tùy biến bản đồ",
        tag = "Map Mod",
        description = "Thay bản đồ trong trò chơi thành một bản đồ hoàn toàn mới.",
        filter = ModCategoryFilter.COMMUNITY,
        cardColor = CardMapCobalt
    ),
    SKIN_NANG_CAO(
        title = "Skin nâng cao",
        tag = "Hiệu ứng HD",
        description = "Mở hiệu ứng ở mức HD cho toàn bộ cài đặt.",
        filter = ModCategoryFilter.SKIN_LQ,
        cardColor = CardHdOlive
    ),
    SKIN_THAP_CAM(
        title = "Skin thập cẩm",
        tag = "Mix Skill",
        description = "Trộn ngoại hình và hiệu ứng của mọi skin, tỉ lệ lỗi mạng cao.",
        filter = ModCategoryFilter.COMMUNITY,
        cardColor = CardMixBronze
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
            description = "Tệp mod skin Allain Vệ Thần Kiếm dạng thần cho Android. Hỗ trợ tải về máy và giải nén nạp qua phương thức đã chọn."
        )
    )

    val changelogEntries: List<UpdateChangelogEntry> = listOf(
        UpdateChangelogEntry(
            version = "v1.3.0",
            date = "03/12/2026",
            badge = "Mới nhất",
            title = "Tải chạy ngầm, Bloom 0–100%, Giao diện Đen/Sáng & Hồ sơ",
            highlights = listOf(
                "Hỗ trợ tải chạy ngầm bằng dịch vụ nền (Foreground Service): theo dõi tiến độ trên thanh thông báo và thẻ thu gọn nổi ngay cả khi chuyển tab hoặc thu nhỏ ứng dụng.",
                "Nâng cấp hiệu ứng tải 0–100% dạng vòng & thanh tiến trình phát sáng Bloom kèm tốc độ tải trực tiếp (MB/s).",
                "Thêm nút chuyển nhanh Giao diện Tối (Đen) / Sáng trong mục Cài đặt với bộ màu đồng bộ toàn ứng dụng.",
                "Bổ sung thẻ thương hiệu chấm lưới, chỉnh sửa hồ sơ (Tên hiển thị & Tiểu sử), và các phím tắt thư mục nhanh trong tab Fix LQ."
            )
        ),
        UpdateChangelogEntry(
            version = "v1.2.0",
            date = "03/12/2026",
            badge = "Trước đó",
            title = "Hoàn thiện Shizuku UserService, ADB WiFi & Tự mở thư mục LQ",
            highlights = listOf(
                "Tích hợp Shizuku SDK thật với AIDL UserService: tự động chuyển thẳng tới /storage/emulated/0/Android/data/com.garena.game.kgvn ngay khi kết nối.",
                "Bổ sung trình duyệt thư mục LQ trực tiếp (mở thư mục con, quay lại, xóa tệp/thư mục mod, giải nén ZIP vào đúng thư mục đang mở).",
                "Hoàn thiện giao thức ADB WiFi TCP với khóa RSA để liệt kê, giải nén ZIP và dọn tệp game không dây.",
                "Nâng cấp trình nạp SAF cho phép duyệt sâu vào từng thư mục con trong Android/data."
            )
        ),
        UpdateChangelogEntry(
            version = "v1.1.0",
            date = "03/12/2026",
            badge = "Trước đó",
            title = "Thêm Fix LQ, Phương thức chạy & Giao diện mới",
            highlights = listOf(
                "Thêm tab mới Fix LQ: kiểm tra gói game Liên Quân, giải nén & nạp gói mod đã tải, dọn tệp mod lỗi mạng qua SAF / Shizuku / ADB WiFi.",
                "Thêm mục Cài đặt phương thức chạy: chọn giữa Tiêu chuẩn (SAF), Shizuku hoặc ADB WiFi.",
                "Làm mới thiết kế menu Kho Mod Skin LQ theo phong cách thẻ bento hiện đại."
            )
        ),
        UpdateChangelogEntry(
            version = "v1.0.0",
            date = "03/12/2026",
            badge = "Ra mắt",
            title = "Khởi tạo Pro Mod Skin",
            highlights = listOf(
                "Thêm tệp mod [adr] 30-11 Allain Vtk dạng thần.zip vào mục Skin cơ bản kèm menu xác nhận tải về máy.",
                "Tích hợp Đăng nhập Google bằng Credential Manager và đồng bộ Firestore trong mục Cài đặt."
            )
        )
    )
}
