package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.FolderZip
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.DownloadState
import com.example.data.ExecutionMethod
import com.example.data.ModCategoryFilter
import com.example.data.ModCategoryKey
import com.example.data.SavedModEntity
import com.example.data.SkinPackItem
import com.example.ui.components.AddCustomModDialog
import com.example.ui.components.CategoryLineArtwork
import com.example.ui.components.HeroMosaicBackground
import com.example.ui.theme.ErrorCoral
import com.example.ui.theme.LimeVolt
import com.example.ui.theme.OnLimeVolt
import com.example.ui.theme.SuccessMint
import com.example.ui.theme.SurfaceBorder
import com.example.ui.theme.SurfaceCard
import com.example.ui.theme.SurfaceElevated
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

@Composable
fun ModSkinScreen(
    selectedFilter: ModCategoryFilter,
    openedCategory: ModCategoryKey?,
    executionMethod: ExecutionMethod,
    builtInPacks: List<SkinPackItem>,
    savedMods: List<SavedModEntity>,
    downloadStates: Map<String, DownloadState>,
    downloadedPackIds: Set<String>,
    isSignedIn: Boolean,
    onSelectFilter: (ModCategoryFilter) -> Unit,
    onOpenCategory: (ModCategoryKey) -> Unit,
    onCloseCategory: () -> Unit,
    onTapPackForDownload: (SkinPackItem) -> Unit,
    onInjectPack: (SkinPackItem) -> Unit,
    onSaveCustomMod: (title: String, category: ModCategoryKey, fileName: String, url: String, note: String?) -> Unit,
    onDeleteSavedMod: (String) -> Unit,
    onNavigateToSettings: () -> Unit,
    modifier: Modifier = Modifier
) {
    AnimatedContent(
        targetState = openedCategory,
        label = "mod_skin_category_transition",
        modifier = modifier.fillMaxSize()
    ) { activeCategory ->
        if (activeCategory == null) {
            ModSkinOverviewGrid(
                selectedFilter = selectedFilter,
                executionMethod = executionMethod,
                builtInPacks = builtInPacks,
                downloadedPackIds = downloadedPackIds,
                downloadStates = downloadStates,
                onSelectFilter = onSelectFilter,
                onOpenCategory = onOpenCategory,
                onQuickOpenFeaturedPack = onTapPackForDownload,
                onOpenExecutionSettings = onNavigateToSettings
            )
        } else {
            BackHandler { onCloseCategory() }
            ModCategoryDetailScreen(
                category = activeCategory,
                builtInPacks = builtInPacks.filter { it.category == activeCategory },
                savedMods = savedMods.filter { ModCategoryKey.fromRaw(it.category) == activeCategory },
                downloadStates = downloadStates,
                downloadedPackIds = downloadedPackIds,
                isSignedIn = isSignedIn,
                onBack = onCloseCategory,
                onTapPack = onTapPackForDownload,
                onInjectPack = onInjectPack,
                onSaveCustomMod = { title, fileName, url, note ->
                    onSaveCustomMod(title, activeCategory, fileName, url, note)
                },
                onDeleteSavedMod = onDeleteSavedMod,
                onNavigateToSettings = onNavigateToSettings
            )
        }
    }
}

@Composable
private fun ModSkinOverviewGrid(
    selectedFilter: ModCategoryFilter,
    executionMethod: ExecutionMethod,
    builtInPacks: List<SkinPackItem>,
    downloadedPackIds: Set<String>,
    downloadStates: Map<String, DownloadState>,
    onSelectFilter: (ModCategoryFilter) -> Unit,
    onOpenCategory: (ModCategoryKey) -> Unit,
    onQuickOpenFeaturedPack: (SkinPackItem) -> Unit,
    onOpenExecutionSettings: () -> Unit
) {
    val visibleCategories = remember(selectedFilter) {
        when (selectedFilter) {
            ModCategoryFilter.ALL -> ModCategoryKey.entries
            ModCategoryFilter.SKIN_LQ -> ModCategoryKey.entries.filter { it.filter == ModCategoryFilter.SKIN_LQ }
            ModCategoryFilter.COMMUNITY -> ModCategoryKey.entries.filter { it.filter == ModCategoryFilter.COMMUNITY }
        }
    }
    val heroCategory = visibleCategories.firstOrNull { it.isHero }
    val gridCategories = remember(visibleCategories) {
        visibleCategories.filterNot { it.isHero }
    }
    val gridPairs = remember(gridCategories) { gridCategories.chunked(2) }
    val featuredPack = builtInPacks.firstOrNull { it.category == ModCategoryKey.SKIN_CO_BAN }

    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 640.dp),
            contentPadding = PaddingValues(
                start = 16.dp,
                end = 16.dp,
                top = 8.dp,
                bottom = 116.dp
            ),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Original Pro Mod Skin Header + Active Execution Method Badge
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 4.dp, bottom = 2.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = stringResource(R.string.app_name),
                            style = MaterialTheme.typography.headlineMedium,
                            color = TextPrimary
                        )
                        Text(
                            text = stringResource(R.string.main_features_title),
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary
                        )
                    }

                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background(SurfaceCard)
                            .border(1.dp, LimeVolt.copy(alpha = 0.45f), RoundedCornerShape(50))
                            .clickable(onClick = onOpenExecutionSettings)
                            .padding(horizontal = 12.dp, vertical = 7.dp)
                            .testTag("header_execution_badge"),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(LimeVolt)
                        )
                        Text(
                            text = executionMethod.shortBadge,
                            style = MaterialTheme.typography.labelMedium,
                            color = LimeVolt,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            // Rounded uniform pill sub-tabs ("Tròn đẹp đều")
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(50))
                        .background(SurfaceCard.copy(alpha = 0.92f))
                        .border(1.dp, SurfaceBorder, RoundedCornerShape(50))
                        .padding(4.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    ModCategoryFilter.entries.forEach { filter ->
                        val selected = selectedFilter == filter
                        val pillBg by animateColorAsState(
                            targetValue = if (selected) LimeVolt else Color.Transparent,
                            animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
                            label = "sub_tab_bg"
                        )
                        val pillFg by animateColorAsState(
                            targetValue = if (selected) OnLimeVolt else TextSecondary,
                            animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
                            label = "sub_tab_fg"
                        )
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .minimumInteractiveComponentSize()
                                .height(40.dp)
                                .clip(RoundedCornerShape(50))
                                .background(pillBg)
                                .clickable { onSelectFilter(filter) }
                                .testTag("subtab_${filter.name.lowercase()}"),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = filter.label,
                                style = MaterialTheme.typography.labelLarge,
                                color = pillFg,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }

            if (heroCategory != null) {
                item {
                    ModernHeroSpotlightCard(
                        category = heroCategory,
                        featuredPack = featuredPack,
                        isFeaturedDownloaded = featuredPack != null &&
                            (downloadedPackIds.contains(featuredPack.id) ||
                                downloadStates[featuredPack.id] is DownloadState.Completed),
                        onOpenCategory = { onOpenCategory(heroCategory) },
                        onQuickTapPack = { pack -> onQuickOpenFeaturedPack(pack) }
                    )
                }
            }

            items(gridPairs, key = { pair -> pair.joinToString("_") { it.name } }) { pair ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    pair.forEach { category ->
                        ModernBentoCategoryCard(
                            category = category,
                            onClick = { onOpenCategory(category) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                    if (pair.size == 1) {
                        Spacer(modifier = Modifier.weight(1f))
                    }
                }
            }
        }
    }
}

@Composable
private fun ModernHeroSpotlightCard(
    category: ModCategoryKey,
    featuredPack: SkinPackItem?,
    isFeaturedDownloaded: Boolean,
    onOpenCategory: () -> Unit,
    onQuickTapPack: (SkinPackItem) -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(26.dp))
            .background(
                Brush.linearGradient(
                    colors = listOf(
                        Color(0xFF282447),
                        category.cardColor,
                        Color(0xFF172030)
                    )
                )
            )
            .border(
                width = 1.dp,
                brush = Brush.linearGradient(
                    colors = listOf(
                        LimeVolt.copy(alpha = 0.45f),
                        Color.White.copy(alpha = 0.08f)
                    )
                ),
                shape = RoundedCornerShape(26.dp)
            )
            .clickable(onClick = onOpenCategory)
            .testTag("card_${category.name.lowercase()}")
    ) {
        HeroMosaicBackground(modifier = Modifier.matchParentSize())

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(64.dp)
                        .clip(RoundedCornerShape(18.dp))
                        .background(Color.White.copy(alpha = 0.08f))
                        .border(1.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(18.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    CategoryLineArtwork(
                        category = category,
                        modifier = Modifier.size(44.dp)
                    )
                }

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .background(LimeVolt.copy(alpha = 0.16f))
                                .padding(horizontal = 8.dp, vertical = 2.dp)
                        ) {
                            Text(
                                text = category.tag,
                                style = MaterialTheme.typography.labelMedium,
                                color = LimeVolt,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                    Text(
                        text = category.title,
                        style = MaterialTheme.typography.titleLarge,
                        color = TextPrimary
                    )
                    Text(
                        text = category.description,
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(LimeVolt),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                        contentDescription = null,
                        tint = OnLimeVolt,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }

            if (featuredPack != null) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(Color.Black.copy(alpha = 0.34f))
                        .border(1.dp, LimeVolt.copy(alpha = 0.32f), RoundedCornerShape(16.dp))
                        .clickable { onQuickTapPack(featuredPack) }
                        .padding(horizontal = 12.dp, vertical = 10.dp)
                        .testTag("featured_allain_pack_chip"),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.FolderZip,
                        contentDescription = null,
                        tint = LimeVolt,
                        modifier = Modifier.size(20.dp)
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = featuredPack.fileName,
                            style = MaterialTheme.typography.labelLarge,
                            color = TextPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = if (isFeaturedDownloaded) {
                                "Đã tải về máy • Nhấn để tải lại hoặc nạp"
                            } else {
                                "Allain Vệ Thần Kiếm • Bấm mở menu xác nhận tải"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = if (isFeaturedDownloaded) SuccessMint else LimeVolt
                        )
                    }
                    Icon(
                        imageVector = if (isFeaturedDownloaded) Icons.Rounded.CheckCircle else Icons.Rounded.Download,
                        contentDescription = "Tải xuống",
                        tint = if (isFeaturedDownloaded) SuccessMint else LimeVolt,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun ModernBentoCategoryCard(
    category: ModCategoryKey,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .height(192.dp)
            .clip(RoundedCornerShape(24.dp))
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        category.cardColor,
                        category.cardColor.copy(alpha = 0.72f),
                        Color(0xFF14151C)
                    )
                )
            )
            .border(1.dp, Color.White.copy(alpha = 0.09f), RoundedCornerShape(24.dp))
            .clickable(onClick = onClick)
            .padding(14.dp)
            .testTag("card_${category.name.lowercase()}"),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Top
        ) {
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .background(Color.White.copy(alpha = 0.10f))
                    .padding(horizontal = 9.dp, vertical = 4.dp)
            ) {
                Text(
                    text = category.tag,
                    style = MaterialTheme.typography.labelMedium,
                    color = TextPrimary.copy(alpha = 0.9f)
                )
            }

            Box(
                modifier = Modifier
                    .size(46.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(Color.White.copy(alpha = 0.08f)),
                contentAlignment = Alignment.Center
            ) {
                CategoryLineArtwork(
                    category = category,
                    modifier = Modifier.size(32.dp)
                )
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                text = category.title,
                style = MaterialTheme.typography.titleMedium,
                color = TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = category.description,
                style = MaterialTheme.typography.bodySmall,
                color = TextSecondary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(2.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = "Mở mục",
                    style = MaterialTheme.typography.labelMedium,
                    color = LimeVolt,
                    fontWeight = FontWeight.Bold
                )
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                    contentDescription = null,
                    tint = LimeVolt,
                    modifier = Modifier.size(14.dp)
                )
            }
        }
    }
}

@Composable
private fun ModCategoryDetailScreen(
    category: ModCategoryKey,
    builtInPacks: List<SkinPackItem>,
    savedMods: List<SavedModEntity>,
    downloadStates: Map<String, DownloadState>,
    downloadedPackIds: Set<String>,
    isSignedIn: Boolean,
    onBack: () -> Unit,
    onTapPack: (SkinPackItem) -> Unit,
    onInjectPack: (SkinPackItem) -> Unit,
    onSaveCustomMod: (title: String, fileName: String, url: String, note: String?) -> Unit,
    onDeleteSavedMod: (String) -> Unit,
    onNavigateToSettings: () -> Unit
) {
    var showAddDialog by remember { mutableStateOf(false) }

    val customAsItems = remember(savedMods) {
        savedMods.map { entity ->
            SkinPackItem(
                id = entity.id,
                title = entity.title,
                heroName = entity.note ?: "Tệp mod cá nhân đã lưu",
                category = ModCategoryKey.fromRaw(entity.category),
                downloadUrl = entity.downloadUrl,
                displayUrl = entity.downloadUrl,
                fileName = entity.fileName,
                versionTag = "Đã đồng bộ",
                description = entity.note ?: "Liên kết tải do bạn thêm vào tài khoản.",
                isUserCustom = true,
                downloaded = entity.downloaded
            )
        }
    }

    val allItems = builtInPacks + customAsItems

    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 640.dp),
            contentPadding = PaddingValues(
                start = 16.dp,
                end = 16.dp,
                top = 8.dp,
                bottom = 116.dp
            ),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clip(CircleShape)
                            .background(SurfaceCard)
                            .testTag("category_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Quay lại",
                            tint = TextPrimary
                        )
                    }

                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = category.title,
                            style = MaterialTheme.typography.titleLarge,
                            color = TextPrimary
                        )
                        Text(
                            text = category.description,
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    if (isSignedIn) {
                        IconButton(
                            onClick = { showAddDialog = true },
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clip(CircleShape)
                                .background(LimeVolt)
                                .testTag("add_custom_mod_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Add,
                                contentDescription = "Thêm gói mod",
                                tint = OnLimeVolt
                            )
                        }
                    }
                }
            }

            if (allItems.isEmpty()) {
                item {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(22.dp))
                            .background(SurfaceCard)
                            .border(1.dp, SurfaceBorder, RoundedCornerShape(22.dp))
                            .padding(20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        CategoryLineArtwork(
                            category = category,
                            modifier = Modifier.size(64.dp)
                        )
                        Text(
                            text = "Chưa có tệp mod trong mục ${category.title}",
                            style = MaterialTheme.typography.titleMedium,
                            color = TextPrimary
                        )
                        Text(
                            text = if (isSignedIn) {
                                "Bạn có thể nhấn nút + ở góc trên để thêm liên kết tệp mod của riêng mình."
                            } else {
                                "Đăng nhập Google trong mục Cài đặt nếu bạn muốn tự lưu thêm liên kết mod vào mục này."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary
                        )
                        if (!isSignedIn) {
                            Button(
                                onClick = onNavigateToSettings,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = LimeVolt,
                                    contentColor = OnLimeVolt
                                ),
                                shape = RoundedCornerShape(50)
                            ) {
                                Text("Mở Cài đặt đăng nhập", fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            } else {
                items(allItems, key = { it.id }) { pack ->
                    val dlState = downloadStates[pack.id] ?: DownloadState.Idle
                    val isDone = pack.downloaded ||
                        downloadedPackIds.contains(pack.id) ||
                        dlState is DownloadState.Completed

                    SkinPackRowCard(
                        pack = pack,
                        downloadState = dlState,
                        isCompleted = isDone,
                        onClick = { onTapPack(pack) },
                        onInject = { onInjectPack(pack) },
                        onDelete = if (pack.isUserCustom) {
                            { onDeleteSavedMod(pack.id) }
                        } else {
                            null
                        }
                    )
                }
            }
        }
    }

    if (showAddDialog) {
        AddCustomModDialog(
            initialCategory = category,
            onDismiss = { showAddDialog = false },
            onSave = { title, fileName, url, note ->
                showAddDialog = false
                onSaveCustomMod(title, fileName, url, note)
            }
        )
    }
}

@Composable
private fun SkinPackRowCard(
    pack: SkinPackItem,
    downloadState: DownloadState,
    isCompleted: Boolean,
    onClick: () -> Unit,
    onInject: () -> Unit,
    onDelete: (() -> Unit)?
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .background(SurfaceCard)
            .border(
                width = 1.dp,
                color = if (isCompleted) SuccessMint.copy(alpha = 0.45f) else SurfaceBorder,
                shape = RoundedCornerShape(22.dp)
            )
            .clickable(onClick = onClick)
            .padding(16.dp)
            .testTag("pack_item_${pack.id}"),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(LimeVolt.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.FolderZip,
                    contentDescription = null,
                    tint = LimeVolt,
                    modifier = Modifier.size(24.dp)
                )
            }

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = pack.title,
                    style = MaterialTheme.typography.titleMedium,
                    color = TextPrimary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = pack.heroName,
                    style = MaterialTheme.typography.bodySmall,
                    color = LimeVolt
                )
                Text(
                    text = pack.versionTag,
                    style = MaterialTheme.typography.bodySmall,
                    color = TextMuted
                )
            }

            if (onDelete != null) {
                IconButton(
                    onClick = onDelete,
                    modifier = Modifier.minimumInteractiveComponentSize()
                ) {
                    Icon(
                        imageVector = Icons.Rounded.DeleteOutline,
                        contentDescription = "Xóa gói mod",
                        tint = ErrorCoral
                    )
                }
            }

            Box(
                modifier = Modifier
                    .size(42.dp)
                    .clip(CircleShape)
                    .background(if (isCompleted) SuccessMint.copy(alpha = 0.2f) else LimeVolt),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = if (isCompleted) Icons.Rounded.CheckCircle else Icons.Rounded.Download,
                    contentDescription = if (isCompleted) "Đã tải" else "Tải xuống",
                    tint = if (isCompleted) SuccessMint else OnLimeVolt,
                    modifier = Modifier.size(20.dp)
                )
            }
        }

        Text(
            text = pack.description,
            style = MaterialTheme.typography.bodySmall,
            color = TextSecondary
        )

        if (isCompleted) {
            Button(
                onClick = onInject,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(44.dp),
                shape = RoundedCornerShape(50),
                colors = ButtonDefaults.buttonColors(
                    containerColor = LimeVolt.copy(alpha = 0.16f),
                    contentColor = LimeVolt
                )
            ) {
                Icon(
                    imageVector = Icons.Rounded.Bolt,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text("Nạp trực tiếp vào Liên Quân", fontWeight = FontWeight.Bold)
            }
        }

        if (downloadState is DownloadState.Downloading) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                val pct = if (downloadState.progressPercent >= 0) {
                    "${downloadState.progressPercent}%"
                } else {
                    "Đang tải..."
                }
                Text(
                    text = "Đang tải về máy ($pct)",
                    style = MaterialTheme.typography.labelMedium,
                    color = LimeVolt
                )
                if (downloadState.progressPercent >= 0) {
                    LinearProgressIndicator(
                        progress = { downloadState.progressPercent / 100f },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp)
                            .clip(RoundedCornerShape(50)),
                        color = LimeVolt,
                        trackColor = SurfaceElevated
                    )
                } else {
                    LinearProgressIndicator(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp)
                            .clip(RoundedCornerShape(50)),
                        color = LimeVolt,
                        trackColor = SurfaceElevated
                    )
                }
            }
        }
    }
}
