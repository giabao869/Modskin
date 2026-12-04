package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.FolderZip
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.BuiltInModCatalog
import com.example.data.DownloadState
import com.example.data.ExecutionMethod
import com.example.data.ModCategoryFilter
import com.example.data.ModCategoryKey
import com.example.data.SavedModEntity
import com.example.data.SkinPackItem
import com.example.ui.components.AddCustomModDialog
import com.example.ui.components.BloomDownloadProgressCard
import com.example.ui.components.BloomInstallingCard
import com.example.ui.components.CategoryLineArtwork
import com.example.ui.components.HeroMosaicBackground
import com.example.ui.components.InlineDownloadErrorCard
import com.example.ui.components.PulsingStatusBeacon
import com.example.ui.components.StaggeredEntrance
import com.example.ui.components.bouncyClickable
import com.example.ui.components.shimmerBorder
import com.example.ui.theme.ProModTheme

@Composable
fun ModSkinScreen(
    selectedFilter: ModCategoryFilter,
    openedCategory: ModCategoryKey?,
    executionMethod: ExecutionMethod,
    builtInPacks: List<SkinPackItem>,
    savedMods: List<SavedModEntity>,
    downloadStates: Map<String, DownloadState>,
    downloadedPackIds: Set<String>,
    localResourcesZipAvailable: Boolean,
    installingPackTitle: String?,
    isSignedIn: Boolean,
    isPackDownloadedLocally: (SkinPackItem) -> Boolean,
    onSelectFilter: (ModCategoryFilter) -> Unit,
    onOpenCategory: (ModCategoryKey) -> Unit,
    onCloseCategory: () -> Unit,
    onTapPackForDownload: (SkinPackItem) -> Unit,
    onVerifyPackDownload: (SkinPackItem) -> Unit,
    onInjectPack: (SkinPackItem) -> Unit,
    onCancelDownload: (String) -> Unit,
    onFixSkinResourcesClicked: () -> Unit,
    onSaveCustomMod: (title: String, category: ModCategoryKey, fileName: String, url: String, note: String?) -> Unit,
    onDeleteSavedMod: (String) -> Unit,
    onNavigateToSettings: () -> Unit,
    modifier: Modifier = Modifier
) {
    AnimatedContent(
        targetState = openedCategory,
        transitionSpec = {
            if (targetState != null) {
                (slideInHorizontally(spring(dampingRatio = 0.84f, stiffness = Spring.StiffnessMediumLow)) { it / 6 } +
                    fadeIn(tween(240)) + scaleIn(initialScale = 0.97f))
                    .togetherWith(slideOutHorizontally(tween(200)) { -it / 10 } + fadeOut(tween(180)))
            } else {
                (slideInHorizontally(spring(dampingRatio = 0.84f, stiffness = Spring.StiffnessMediumLow)) { -it / 6 } +
                    fadeIn(tween(240)))
                    .togetherWith(slideOutHorizontally(tween(200)) { it / 8 } + fadeOut(tween(180)))
            }
        },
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
                localResourcesZipAvailable = localResourcesZipAvailable,
                installingPackTitle = installingPackTitle,
                isPackDownloadedLocally = isPackDownloadedLocally,
                onSelectFilter = onSelectFilter,
                onOpenCategory = onOpenCategory,
                onQuickOpenFeaturedPack = onTapPackForDownload,
                onVerifyPackDownload = onVerifyPackDownload,
                onFixSkinResourcesClicked = onFixSkinResourcesClicked,
                onCancelDownload = onCancelDownload,
                onOpenExecutionSettings = onNavigateToSettings
            )
        } else {
            BackHandler { onCloseCategory() }
            ModCategoryDetailScreen(
                category = activeCategory,
                executionMethod = executionMethod,
                builtInPacks = builtInPacks.filter { it.category == activeCategory },
                savedMods = savedMods.filter { ModCategoryKey.fromRaw(it.category) == activeCategory },
                downloadStates = downloadStates,
                downloadedPackIds = downloadedPackIds,
                installingPackTitle = installingPackTitle,
                isSignedIn = isSignedIn,
                isPackDownloadedLocally = isPackDownloadedLocally,
                onBack = onCloseCategory,
                onTapPack = onTapPackForDownload,
                onVerifyPackDownload = onVerifyPackDownload,
                onInjectPack = onInjectPack,
                onCancelDownload = onCancelDownload,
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
    localResourcesZipAvailable: Boolean,
    installingPackTitle: String?,
    isPackDownloadedLocally: (SkinPackItem) -> Boolean,
    onSelectFilter: (ModCategoryFilter) -> Unit,
    onOpenCategory: (ModCategoryKey) -> Unit,
    onQuickOpenFeaturedPack: (SkinPackItem) -> Unit,
    onVerifyPackDownload: (SkinPackItem) -> Unit,
    onFixSkinResourcesClicked: () -> Unit,
    onCancelDownload: (String) -> Unit,
    onOpenExecutionSettings: () -> Unit
) {
    val colors = ProModTheme.colors
    val visibleCategories = remember(selectedFilter) {
        when (selectedFilter) {
            ModCategoryFilter.ALL -> ModCategoryKey.entries
            else -> ModCategoryKey.entries.filter { it.filter == selectedFilter }
        }
    }
    val heroCategory = visibleCategories.firstOrNull { it.isHero }
    val gridCategories = remember(visibleCategories) {
        visibleCategories.filterNot { it.isHero }
    }
    val gridPairs = remember(gridCategories) { gridCategories.chunked(2) }
    val featuredPack = builtInPacks.firstOrNull { it.category == ModCategoryKey.SKIN_CHE }
    val resourcesState = downloadStates[BuiltInModCatalog.fixSkinResourcesPack.id] ?: DownloadState.Idle
    val isResourcesCached = localResourcesZipAvailable ||
        downloadedPackIds.contains(BuiltInModCatalog.fixSkinResourcesPack.id) ||
        resourcesState is DownloadState.Completed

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
                bottom = 124.dp
            ),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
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
                            color = colors.textPrimary
                        )
                        Text(
                            text = stringResource(R.string.main_features_title),
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.textSecondary
                        )
                    }

                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background(colors.surfaceCard)
                            .border(1.dp, colors.accentFill.copy(alpha = 0.55f), RoundedCornerShape(50))
                            .bouncyClickable(pressedScale = 0.94f, onClick = onOpenExecutionSettings)
                            .padding(horizontal = 12.dp, vertical = 7.dp)
                            .testTag("header_execution_badge"),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        PulsingStatusBeacon(
                            color = colors.accentFill,
                            active = true,
                            size = 8.dp
                        )
                        Text(
                            text = executionMethod.shortBadge,
                            style = MaterialTheme.typography.labelMedium,
                            color = colors.accentText,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            if (!installingPackTitle.isNullOrBlank()) {
                item {
                    BloomInstallingCard(
                        targetTitle = installingPackTitle,
                        executionBadge = executionMethod.shortBadge
                    )
                }
            }

            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(50))
                        .background(colors.surfaceCard)
                        .border(1.dp, colors.surfaceBorder, RoundedCornerShape(50))
                        .horizontalScroll(rememberScrollState())
                        .padding(4.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    ModCategoryFilter.entries.forEach { filter ->
                        val selected = selectedFilter == filter
                        val pillBg by animateColorAsState(
                            targetValue = if (selected) colors.accentFill else Color.Transparent,
                            animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
                            label = "sub_tab_bg"
                        )
                        val pillFg by animateColorAsState(
                            targetValue = if (selected) colors.onAccent else colors.textSecondary,
                            animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
                            label = "sub_tab_fg"
                        )
                        Box(
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .height(40.dp)
                                .clip(RoundedCornerShape(50))
                                .background(pillBg)
                                .bouncyClickable(pressedScale = 0.94f) { onSelectFilter(filter) }
                                .padding(horizontal = 16.dp)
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

            // Resources.zip Fix Card for Mod Skin errors
            item {
                StaggeredEntrance(index = 0) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .animateContentSize(spring(dampingRatio = 0.85f, stiffness = Spring.StiffnessMediumLow))
                            .clip(RoundedCornerShape(22.dp))
                            .background(colors.surfaceCard)
                            .border(1.dp, colors.accentFill.copy(alpha = 0.42f), RoundedCornerShape(22.dp))
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(colors.accentFill.copy(alpha = 0.16f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.AutoFixHigh,
                                contentDescription = null,
                                tint = colors.accentText,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Gặp lỗi Mod Skin? Fix Resources.zip",
                                style = MaterialTheme.typography.titleSmall,
                                color = colors.textPrimary,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = if (isResourcesCached) {
                                    "Đã tải sẵn Resources.zip • Bấm để tự cài ngay"
                                } else {
                                    "Tải chạy ngầm & tự động cài gói Resources.zip chuẩn LQ"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = if (isResourcesCached) colors.success else colors.textSecondary
                            )
                        }
                        Button(
                            onClick = onFixSkinResourcesClicked,
                            enabled = resourcesState !is DownloadState.Downloading && resourcesState !is DownloadState.Resolving,
                            shape = RoundedCornerShape(50),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = colors.accentFill,
                                contentColor = colors.onAccent
                            ),
                            modifier = Modifier.testTag("mod_skin_fix_resources_button")
                        ) {
                            Text(
                                text = if (isResourcesCached) "Tự cài" else "Fix ngay",
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }

                    AnimatedVisibility(
                        visible = resourcesState is DownloadState.Downloading || resourcesState is DownloadState.Resolving,
                        enter = expandVertically() + fadeIn(),
                        exit = shrinkVertically() + fadeOut()
                    ) {
                        BloomDownloadProgressCard(
                            downloadState = resourcesState,
                            onCancel = { onCancelDownload(BuiltInModCatalog.fixSkinResourcesPack.id) }
                        )
                    }
                    if (resourcesState is DownloadState.Error) {
                        InlineDownloadErrorCard(
                            error = resourcesState,
                            onRetryDirect = onFixSkinResourcesClicked,
                            onOpenWebVerify = { onVerifyPackDownload(BuiltInModCatalog.fixSkinResourcesPack) }
                        )
                    }
                    }
                }
            }

            if (heroCategory != null) {
                item {
                    val featuredCached = featuredPack != null &&
                        (isPackDownloadedLocally(featuredPack) ||
                            downloadedPackIds.contains(featuredPack.id) ||
                            downloadStates[featuredPack.id] is DownloadState.Completed)
                    StaggeredEntrance(index = 1) {
                        ModernHeroSpotlightCard(
                            category = heroCategory,
                            featuredPack = featuredPack,
                            isFeaturedDownloaded = featuredCached,
                            featuredDownloadState = featuredPack?.let { downloadStates[it.id] } ?: DownloadState.Idle,
                            onOpenCategory = { onOpenCategory(heroCategory) },
                            onQuickTapPack = { pack -> onQuickOpenFeaturedPack(pack) },
                            onVerifyPack = { pack -> onVerifyPackDownload(pack) },
                            onCancelFeatured = {
                                if (featuredPack != null) onCancelDownload(featuredPack.id)
                            }
                        )
                    }
                }
            }

            itemsIndexed(gridPairs, key = { _, pair -> pair.joinToString("_") { it.name } }) { rowIdx, pair ->
                StaggeredEntrance(index = 2 + rowIdx) {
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
}

@Composable
private fun ModernHeroSpotlightCard(
    category: ModCategoryKey,
    featuredPack: SkinPackItem?,
    isFeaturedDownloaded: Boolean,
    featuredDownloadState: DownloadState,
    onOpenCategory: () -> Unit,
    onQuickTapPack: (SkinPackItem) -> Unit,
    onVerifyPack: (SkinPackItem) -> Unit,
    onCancelFeatured: () -> Unit
) {
    val colors = ProModTheme.colors
    val infinite = rememberInfiniteTransition(label = "hero_spotlight_anim")
    val floatOffset by infinite.animateFloat(
        initialValue = -2.5f,
        targetValue = 2.5f,
        animationSpec = infiniteRepeatable(
            animation = tween(2200, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "hero_artwork_float"
    )
    val arrowNudge by infinite.animateFloat(
        initialValue = -1.5f,
        targetValue = 2.5f,
        animationSpec = infiniteRepeatable(
            animation = tween(1400, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "hero_arrow_nudge"
    )

    val cardGradient = if (colors.isDark) {
        Brush.linearGradient(
            colors = listOf(Color(0xFF282447), category.cardColor, Color(0xFF172030))
        )
    } else {
        Brush.linearGradient(
            colors = listOf(
                colors.surfaceCard,
                category.cardColor.copy(alpha = 0.08f),
                colors.surfaceElevated
            )
        )
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .animateContentSize(spring(dampingRatio = 0.85f, stiffness = Spring.StiffnessMediumLow))
            .clip(RoundedCornerShape(26.dp))
            .background(cardGradient)
            .shimmerBorder(
                colors = listOf(
                    if (colors.isDark) Color.White.copy(alpha = 0.10f) else colors.surfaceBorder,
                    colors.accentFill.copy(alpha = 0.72f),
                    colors.bloomGlow.copy(alpha = 0.65f),
                    if (colors.isDark) Color.White.copy(alpha = 0.10f) else colors.surfaceBorder
                ),
                strokeWidth = 1.4.dp,
                cornerRadius = 26.dp,
                durationMillis = 3200
            )
            .bouncyClickable(pressedScale = 0.982f, onClick = onOpenCategory)
            .testTag("card_${category.name.lowercase()}")
    ) {
        HeroMosaicBackground(
            modifier = Modifier.matchParentSize(),
            tileColor = if (colors.isDark) Color.White else category.cardColor,
            fadeColor = if (colors.isDark) Color(0xFF25263B) else colors.surfaceCard
        )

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
                        .graphicsLayer { translationY = floatOffset.dp.toPx() }
                        .clip(RoundedCornerShape(18.dp))
                        .background(
                            if (colors.isDark) Color.White.copy(alpha = 0.09f)
                            else category.cardColor.copy(alpha = 0.12f)
                        )
                        .border(
                            1.dp,
                            if (colors.isDark) Color.White.copy(alpha = 0.16f)
                            else category.cardColor.copy(alpha = 0.22f),
                            RoundedCornerShape(18.dp)
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    CategoryLineArtwork(
                        category = category,
                        modifier = Modifier.size(44.dp),
                        tint = if (colors.isDark) Color(0xFFF3F4F8) else category.cardColor
                    )
                }

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background(colors.accentFill.copy(alpha = if (colors.isDark) 0.18f else 0.35f))
                            .padding(horizontal = 8.dp, vertical = 2.dp)
                    ) {
                        Text(
                            text = category.tag,
                            style = MaterialTheme.typography.labelMedium,
                            color = colors.accentText,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Text(
                        text = category.title,
                        style = MaterialTheme.typography.titleLarge,
                        color = colors.textPrimary
                    )
                    Text(
                        text = category.description,
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.textSecondary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(colors.accentFill),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                        contentDescription = null,
                        tint = colors.onAccent,
                        modifier = Modifier
                            .size(20.dp)
                            .graphicsLayer { translationX = arrowNudge.dp.toPx() }
                    )
                }
            }

            if (featuredPack != null) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(
                            if (colors.isDark) Color.Black.copy(alpha = 0.34f)
                            else colors.surfaceElevated
                        )
                        .border(1.dp, colors.accentFill.copy(alpha = 0.4f), RoundedCornerShape(16.dp))
                        .bouncyClickable(pressedScale = 0.975f) { onQuickTapPack(featuredPack) }
                        .padding(horizontal = 12.dp, vertical = 10.dp)
                        .testTag("featured_allain_pack_chip"),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.FolderZip,
                        contentDescription = null,
                        tint = colors.accentText,
                        modifier = Modifier.size(20.dp)
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = featuredPack.fileName,
                            style = MaterialTheme.typography.labelLarge,
                            color = colors.textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = if (isFeaturedDownloaded) {
                                "Đã tải về máy • Bấm tự cài thẳng vào Liên Quân"
                            } else {
                                "Allain Vệ Thần Kiếm • Bấm tải chạy ngầm + tự cài"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = if (isFeaturedDownloaded) colors.success else colors.accentText
                        )
                    }
                    Icon(
                        imageVector = if (isFeaturedDownloaded) Icons.Rounded.Bolt else Icons.Rounded.Download,
                        contentDescription = if (isFeaturedDownloaded) "Cài ngay" else "Tải xuống",
                        tint = if (isFeaturedDownloaded) colors.success else colors.accentText,
                        modifier = Modifier.size(20.dp)
                    )
                }

                AnimatedVisibility(
                    visible = featuredDownloadState is DownloadState.Downloading ||
                        featuredDownloadState is DownloadState.Resolving,
                    enter = expandVertically() + fadeIn(),
                    exit = shrinkVertically() + fadeOut()
                ) {
                    BloomDownloadProgressCard(
                        downloadState = featuredDownloadState,
                        onCancel = onCancelFeatured
                    )
                }

                if (featuredDownloadState is DownloadState.Error) {
                    InlineDownloadErrorCard(
                        error = featuredDownloadState,
                        onRetryDirect = { onQuickTapPack(featuredPack) },
                        onOpenWebVerify = { onVerifyPack(featuredPack) }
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
    val colors = ProModTheme.colors
    val cardBrush = if (colors.isDark) {
        Brush.verticalGradient(
            colors = listOf(
                category.cardColor,
                category.cardColor.copy(alpha = 0.72f),
                colors.cardGradientBottom
            )
        )
    } else {
        Brush.verticalGradient(
            colors = listOf(
                colors.surfaceCard,
                category.cardColor.copy(alpha = 0.08f)
            )
        )
    }

    Column(
        modifier = modifier
            .height(192.dp)
            .clip(RoundedCornerShape(24.dp))
            .background(cardBrush)
            .border(
                1.dp,
                if (colors.isDark) Color.White.copy(alpha = 0.11f) else colors.surfaceBorder,
                RoundedCornerShape(24.dp)
            )
            .bouncyClickable(pressedScale = 0.955f, onClick = onClick)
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
                    .background(
                        if (colors.isDark) Color.White.copy(alpha = 0.10f)
                        else category.cardColor.copy(alpha = 0.12f)
                    )
                    .padding(horizontal = 9.dp, vertical = 4.dp)
            ) {
                Text(
                    text = category.tag,
                    style = MaterialTheme.typography.labelMedium,
                    color = if (colors.isDark) colors.textPrimary.copy(alpha = 0.9f) else category.cardColor
                )
            }

            Box(
                modifier = Modifier
                    .size(46.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(
                        if (colors.isDark) Color.White.copy(alpha = 0.08f)
                        else category.cardColor.copy(alpha = 0.12f)
                    ),
                contentAlignment = Alignment.Center
            ) {
                CategoryLineArtwork(
                    category = category,
                    modifier = Modifier.size(32.dp),
                    tint = if (colors.isDark) Color(0xFFF3F4F8) else category.cardColor
                )
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                text = category.title,
                style = MaterialTheme.typography.titleMedium,
                color = colors.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = category.description,
                style = MaterialTheme.typography.bodySmall,
                color = colors.textSecondary,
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
                    color = colors.accentText,
                    fontWeight = FontWeight.Bold
                )
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                    contentDescription = null,
                    tint = colors.accentText,
                    modifier = Modifier.size(14.dp)
                )
            }
        }
    }
}

@Composable
private fun ModCategoryDetailScreen(
    category: ModCategoryKey,
    executionMethod: ExecutionMethod,
    builtInPacks: List<SkinPackItem>,
    savedMods: List<SavedModEntity>,
    downloadStates: Map<String, DownloadState>,
    downloadedPackIds: Set<String>,
    installingPackTitle: String?,
    isSignedIn: Boolean,
    isPackDownloadedLocally: (SkinPackItem) -> Boolean,
    onBack: () -> Unit,
    onTapPack: (SkinPackItem) -> Unit,
    onVerifyPackDownload: (SkinPackItem) -> Unit,
    onInjectPack: (SkinPackItem) -> Unit,
    onCancelDownload: (String) -> Unit,
    onSaveCustomMod: (title: String, fileName: String, url: String, note: String?) -> Unit,
    onDeleteSavedMod: (String) -> Unit,
    onNavigateToSettings: () -> Unit
) {
    val colors = ProModTheme.colors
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
                bottom = 124.dp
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
                            .background(colors.surfaceCard)
                            .border(1.dp, colors.surfaceBorder, CircleShape)
                            .testTag("category_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Quay lại",
                            tint = colors.textPrimary
                        )
                    }

                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = category.title,
                            style = MaterialTheme.typography.titleLarge,
                            color = colors.textPrimary
                        )
                        Text(
                            text = category.description,
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.textSecondary,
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
                                .background(colors.accentFill)
                                .testTag("add_custom_mod_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Add,
                                contentDescription = "Thêm gói mod",
                                tint = colors.onAccent
                            )
                        }
                    }
                }
            }

            if (!installingPackTitle.isNullOrBlank()) {
                item {
                    BloomInstallingCard(
                        targetTitle = installingPackTitle,
                        executionBadge = executionMethod.shortBadge
                    )
                }
            }

            if (allItems.isEmpty()) {
                item {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(22.dp))
                            .background(colors.surfaceCard)
                            .border(1.dp, colors.surfaceBorder, RoundedCornerShape(22.dp))
                            .padding(20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        CategoryLineArtwork(
                            category = category,
                            modifier = Modifier.size(64.dp),
                            tint = if (colors.isDark) Color(0xFFF3F4F8) else category.cardColor
                        )
                        Text(
                            text = "Chưa có tệp mod trong mục ${category.title}",
                            style = MaterialTheme.typography.titleMedium,
                            color = colors.textPrimary
                        )
                        Text(
                            text = if (isSignedIn) {
                                "Bạn có thể nhấn nút + ở góc trên để thêm liên kết tệp mod của riêng mình."
                            } else {
                                "Mở tab Cài đặt để đăng nhập hoặc bật đồng bộ Cloud nếu muốn tự lưu thêm liên kết mod."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.textSecondary
                        )
                        if (!isSignedIn) {
                            Button(
                                onClick = onNavigateToSettings,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = colors.accentFill,
                                    contentColor = colors.onAccent
                                ),
                                shape = RoundedCornerShape(50)
                            ) {
                                Text("Mở Cài đặt tài khoản", fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            } else {
                items(allItems, key = { it.id }) { pack ->
                    val dlState = downloadStates[pack.id] ?: DownloadState.Idle
                    val isDone = pack.downloaded ||
                        downloadedPackIds.contains(pack.id) ||
                        dlState is DownloadState.Completed ||
                        isPackDownloadedLocally(pack)

                    SkinPackRowCard(
                        pack = pack,
                        downloadState = dlState,
                        isCompleted = isDone,
                        onClick = { onTapPack(pack) },
                        onVerify = { onVerifyPackDownload(pack) },
                        onInject = { onInjectPack(pack) },
                        onCancelDownload = { onCancelDownload(pack.id) },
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
    onVerify: () -> Unit,
    onInject: () -> Unit,
    onCancelDownload: () -> Unit,
    onDelete: (() -> Unit)?
) {
    val colors = ProModTheme.colors
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .animateContentSize(spring(dampingRatio = 0.85f, stiffness = Spring.StiffnessMediumLow))
            .clip(RoundedCornerShape(22.dp))
            .background(colors.surfaceCard)
            .border(
                width = 1.dp,
                color = if (isCompleted) colors.success.copy(alpha = 0.45f) else colors.surfaceBorder,
                shape = RoundedCornerShape(22.dp)
            )
            .bouncyClickable(pressedScale = 0.98f, onClick = onClick)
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
                    .background(colors.accentFill.copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.FolderZip,
                    contentDescription = null,
                    tint = colors.accentText,
                    modifier = Modifier.size(24.dp)
                )
            }

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = pack.title,
                    style = MaterialTheme.typography.titleMedium,
                    color = colors.textPrimary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = pack.heroName,
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.accentText
                )
                Text(
                    text = if (isCompleted) "${pack.versionTag} • Đã có trên máy" else pack.versionTag,
                    style = MaterialTheme.typography.bodySmall,
                    color = if (isCompleted) colors.success else colors.textMuted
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
                        tint = colors.error
                    )
                }
            }

            Box(
                modifier = Modifier
                    .size(42.dp)
                    .clip(CircleShape)
                    .background(if (isCompleted) colors.success.copy(alpha = 0.2f) else colors.accentFill),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = if (isCompleted) Icons.Rounded.CheckCircle else Icons.Rounded.Download,
                    contentDescription = if (isCompleted) "Đã tải" else "Tải xuống",
                    tint = if (isCompleted) colors.success else colors.onAccent,
                    modifier = Modifier.size(20.dp)
                )
            }
        }

        Text(
            text = pack.description,
            style = MaterialTheme.typography.bodySmall,
            color = colors.textSecondary
        )

        if (downloadState is DownloadState.Downloading || downloadState is DownloadState.Resolving) {
            BloomDownloadProgressCard(
                downloadState = downloadState,
                onCancel = onCancelDownload
            )
        } else if (downloadState is DownloadState.Error) {
            InlineDownloadErrorCard(
                error = downloadState,
                onRetryDirect = onClick,
                onOpenWebVerify = onVerify
            )
        } else if (isCompleted) {
            Button(
                onClick = onInject,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(44.dp),
                shape = RoundedCornerShape(50),
                colors = ButtonDefaults.buttonColors(
                    containerColor = colors.accentFill.copy(alpha = 0.2f),
                    contentColor = colors.accentText
                )
            ) {
                Icon(
                    imageVector = Icons.Rounded.Bolt,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text("Đã tải • Tự cài ngay vào Liên Quân", fontWeight = FontWeight.Bold)
            }
        }
    }
}
