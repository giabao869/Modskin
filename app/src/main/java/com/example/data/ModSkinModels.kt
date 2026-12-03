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
    UPDATE,
    SETTINGS
}

enum class ModCategoryFilter(val label: String) {
    ALL("Tất cả"),
    SKIN_LQ("Skin LQ"),
    COMMUNITY("Cộng đồng")
}

enum class ModCategoryKey(
    val title: String,
    val description: String,
    val filter: ModCategoryFilter,
    val cardColor: Color,
    val isHero: Boolean = false
) {
    SKIN_CO_BAN(
        title = "Skin cơ bản",
        description = "Áp dụng được nhiều skin, tỉ lệ lỗi mạng khoảng 20%.",
        filter = ModCategoryFilter.SKIN_LQ,
        cardColor = CardHeroIndigo,
        isHero = true
    ),
    SKIN_AN_TOAN(
        title = "Skin an toàn",
        description = "Không lỗi mạng, đổi lại là thiếu hiệu ứng.",
        filter = ModCategoryFilter.SKIN_LQ,
        cardColor = CardSafeGreen
    ),
    GOI_SKIN(
        title = "Gói skin",
        description = "Bản tùy biến đóng sẵn thành một gói, không chỉnh sửa được.",
        filter = ModCategoryFilter.SKIN_LQ,
        cardColor = CardPackBrown
    ),
    SKIN_SANG_TAO(
        title = "Skin sáng tạo",
        description = "Các bản chế model và hiệu ứng do cộng đồng làm.",
        filter = ModCategoryFilter.COMMUNITY,
        cardColor = CardCreativePlum
    ),
    TUY_BIEN_BAN_DO(
        title = "Tùy biến bản đồ",
        description = "Thay bản đồ trong trò chơi thành một bản đồ hoàn toàn mới.",
        filter = ModCategoryFilter.COMMUNITY,
        cardColor = CardMapCobalt
    ),
    SKIN_NANG_CAO(
        title = "Skin nâng cao",
        description = "Mở hiệu ứng ở mức HD cho toàn bộ cài đặt.",
        filter = ModCategoryFilter.SKIN_LQ,
        cardColor = CardHdOlive
    ),
    SKIN_THAP_CAM(
        title = "Skin thập cẩm",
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
            description = "Tệp mod skin Allain Vệ Thần Kiếm dạng thần cho Android. Nhấn để mở menu xác nhận tải trực tiếp về thư mục Downloads."
        )
    )

    val changelogEntries: List<UpdateChangelogEntry> = listOf(
        UpdateChangelogEntry(
            version = "v1.0.0",
            date = "03/12/2026",
            badge = "Mới nhất",
            title = "Ra mắt Pro Mod Skin",
            highlights = listOf(
                "Thêm tệp mod mới: [adr] 30-11 Allain Vtk dạng thần.zip vào mục đầu tiên Skin cơ bản (Skin LQ) kèm menu xác nhận tải về máy.",
                "Thiết kế giao diện tối hiện đại với 3 tab chính: Mod Skin, Update và Cài đặt.",
                "Chia danh mục bo tròn đều đẹp trong Mod Skin LQ: Skin cơ bản, Skin an toàn, Gói skin, Skin sáng tạo (Cộng đồng), Tùy biến bản đồ, Skin nâng cao và Skin thập cẩm.",
                "Tích hợp đăng nhập Google an toàn bằng Credential Manager và đồng bộ tùy chọn người dùng trong mục Cài đặt."
            )
        )
    )
}
