package com.example.ui.screens

import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CleaningServices
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.SportsEsports
import androidx.compose.material.icons.rounded.Terminal
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material.icons.rounded.WifiTethering
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.AdbProbeResult
import com.example.data.BridgeActionResult
import com.example.data.BuiltInModCatalog
import com.example.data.DownloadState
import com.example.data.ExecutionMethod
import com.example.data.GamePackageStatus
import com.example.data.LocalAppPreferences
import com.example.data.LqEnvironmentBridge
import com.example.data.RemoteDirEntry
import com.example.data.ShizukuAppStatus
import com.example.data.SkinPackItem
import com.example.shizuku.ShizukuConnectionState
import com.example.ui.DirectoryBrowserState
import com.example.ui.components.AnimatedPulseBadge
import com.example.ui.components.BloomDownloadProgressCard
import com.example.ui.components.BloomInstallingCard
import com.example.ui.components.InlineDownloadErrorCard
import com.example.ui.components.ModTarAutoProSheet
import com.example.ui.components.PulsingStatusBeacon
import com.example.ui.components.StaggeredEntrance
import com.example.ui.components.bouncyClickable
import com.example.ui.components.shimmerBorder
import com.example.ui.theme.ProModTheme
import java.util.Locale

@Composable
fun FixLqScreen(
    preferences: LocalAppPreferences,
    gameStatus: GamePackageStatus,
    shizukuStatus: ShizukuAppStatus,
    shizukuConnectionState: ShizukuConnectionState,
    adbProbeResult: AdbProbeResult?,
    isProbingAdb: Boolean,
    browserState: DirectoryBrowserState,
    bridgeBusy: Boolean,
    installingPackTitle: String?,
    bridgeActionResult: BridgeActionResult?,
    builtInPacks: List<SkinPackItem>,
    localModTarAvailable: Boolean,
    modTarDownloadState: DownloadState,
    localFix0ZipAvailable: Boolean,
    fix0ZipDownloadState: DownloadState,
    localResourcesZipAvailable: Boolean,
    resourcesZipDownloadState: DownloadState,
    showModTarSheet: Boolean,
    bridge: LqEnvironmentBridge,
    onRefreshStatus: () -> Unit,
    onConnectShizuku: () -> Unit,
    onConnectAdb: () -> Unit,
    onSafTreeSelected: (android.net.Uri?) -> Unit,
    onJumpToGameDir: () -> Unit,
    onJumpToSpecificPath: (String) -> Unit,
    onOpenBrowserEntry: (RemoteDirEntry) -> Unit,
    onNavigateUpDir: () -> Unit,
    onRefreshDir: () -> Unit,
    onDeleteBrowserEntry: (RemoteDirEntry) -> Unit,
    onInjectPack: (SkinPackItem) -> Unit,
    onFixAutoProClicked: () -> Unit,
    onStartDirectModTarDownload: () -> Unit,
    onFixUpdate0ZipClicked: () -> Unit,
    onFixSkinResourcesClicked: () -> Unit,
    onVerifyPackDownload: (SkinPackItem) -> Unit,
    onCancelPackDownload: (String) -> Unit,
    onOpenModTarSheet: () -> Unit,
    onDismissModTarSheet: () -> Unit,
    onModTarDirectResolved: (String, String?, String?) -> Unit,
    onCancelModTarDownload: () -> Unit,
    onModTarFilePicked: (android.net.Uri) -> Unit,
    onApplyModTarNow: () -> Unit,
    onRunCleanAction: (Set<String>, String) -> Unit,
    onOpenExecutionSettings: () -> Unit,
    onClearResult: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = ProModTheme.colors
    val context = LocalContext.current
    val hasSafGrant = remember(preferences.safTreeUri) {
        bridge.hasPersistedSafGrant(preferences.safTreeUri)
    }

    var pendingConfirmClean by remember { mutableStateOf<Pair<String, Set<String>>?>(null) }
    var pendingDeleteEntry by remember { mutableStateOf<RemoteDirEntry?>(null) }

    BackHandler(enabled = browserState.parentStack.isNotEmpty()) {
        onNavigateUpDir()
    }

    val safLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        val treeUri = result.data?.data
        if (treeUri != null) {
            try {
                val flags = Intent.FLAG_GRANT_READ_URI_PERMISSION or
                    Intent.FLAG_GRANT_WRITE_URI_PERMISSION
                context.contentResolver.takePersistableUriPermission(treeUri, flags)
            } catch (_: SecurityException) {
                // Persistable permission may not be offered on all document providers
            }
            onSafTreeSelected(treeUri)
        }
    }

    Box(
        modifier = modifier.fillMaxSize(),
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
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = "Fix Liên Quân",
                            style = MaterialTheme.typography.headlineMedium,
                            color = colors.textPrimary
                        )
                        Text(
                            text = "Truy cập com.garena.game.kgvn, nạp tệp & sửa lỗi",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.textSecondary
                        )
                    }
                    IconButton(
                        onClick = onRefreshStatus,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clip(CircleShape)
                            .background(colors.surfaceCard)
                            .border(1.dp, colors.surfaceBorder, CircleShape)
                            .testTag("fix_lq_refresh_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Refresh,
                            contentDescription = "Làm mới trạng thái",
                            tint = colors.accentText
                        )
                    }
                }
            }

            if (bridgeBusy && !installingPackTitle.isNullOrBlank()) {
                item {
                    BloomInstallingCard(
                        targetTitle = installingPackTitle,
                        executionBadge = preferences.executionMethod.shortBadge
                    )
                }
            }

            // Detected Game & Active Method Connection Card
            item {
                StaggeredEntrance(index = 0) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .animateContentSize(spring(dampingRatio = 0.85f, stiffness = Spring.StiffnessMediumLow))
                            .clip(RoundedCornerShape(24.dp))
                            .background(colors.surfaceCard)
                            .border(1.dp, colors.surfaceBorder, RoundedCornerShape(24.dp))
                            .padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.SportsEsports,
                                contentDescription = null,
                                tint = if (gameStatus.installed) colors.success else colors.error
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        text = if (gameStatus.installed) {
                                            "Đã tìm thấy Liên Quân Mobile"
                                        } else {
                                            "Chưa phát hiện gói Liên Quân"
                                        },
                                        style = MaterialTheme.typography.titleMedium,
                                        color = colors.textPrimary
                                    )
                                    PulsingStatusBeacon(
                                        color = if (gameStatus.installed) colors.success else colors.error,
                                        active = gameStatus.installed,
                                        size = 7.dp
                                    )
                                }
                                Text(
                                    text = if (gameStatus.installed) {
                                        "${gameStatus.packageName} • v${gameStatus.versionName}"
                                    } else {
                                        "Mục tiêu mặc định: com.garena.game.kgvn"
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (gameStatus.installed) colors.success else colors.textMuted
                                )
                            }
                        }

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(16.dp))
                                .background(colors.surfaceElevated)
                                .bouncyClickable(pressedScale = 0.975f, onClick = onOpenExecutionSettings)
                                .padding(12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Phương thức: ${preferences.executionMethod.title}",
                                style = MaterialTheme.typography.labelLarge,
                                color = colors.accentText
                            )
                            val modeStatus = when (preferences.executionMethod) {
                                ExecutionMethod.STANDARD_SAF -> if (hasSafGrant) {
                                    "Đã cấp quyền SAF thư mục Android/data."
                                } else {
                                    "Chưa cấp quyền SAF thư mục dữ liệu."
                                }
                                ExecutionMethod.SHIZUKU -> when (shizukuConnectionState) {
                                    ShizukuConnectionState.NotInstalled ->
                                        "Chưa cài Shizuku trên máy."
                                    ShizukuConnectionState.ServiceNotRunning ->
                                        "Đã cài Shizuku (${shizukuStatus.versionName ?: "OK"}) — cần mở Shizuku để khởi động."
                                    ShizukuConnectionState.PermissionRequired ->
                                        "Shizuku đang chạy — bấm kết nối để cấp quyền & tự mở com.garena.game.kgvn."
                                    ShizukuConnectionState.Binding ->
                                        "Đang kết nối UserService Shizuku..."
                                    is ShizukuConnectionState.Connected ->
                                        "Đã kết nối Shizuku (UID ${shizukuConnectionState.uid}) • Tự mở com.garena.game.kgvn"
                                    is ShizukuConnectionState.Error ->
                                        shizukuConnectionState.message
                                }
                                ExecutionMethod.ADB_WIFI -> adbProbeResult?.message
                                    ?: "Địa chỉ ADB: ${preferences.adbHost}:${preferences.adbPort}"
                            }
                            Text(
                                text = modeStatus,
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.textSecondary
                            )
                        }
                        Text(
                            text = "Đổi",
                            style = MaterialTheme.typography.labelLarge,
                            color = colors.accentText,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    when (preferences.executionMethod) {
                        ExecutionMethod.SHIZUKU -> {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Button(
                                    onClick = onConnectShizuku,
                                    enabled = shizukuConnectionState !is ShizukuConnectionState.Binding,
                                    modifier = Modifier
                                        .weight(1f)
                                        .minimumInteractiveComponentSize()
                                        .height(48.dp)
                                        .testTag("fix_lq_connect_shizuku_button"),
                                    shape = RoundedCornerShape(50),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = if (shizukuConnectionState is ShizukuConnectionState.Connected) {
                                            colors.surfaceElevated
                                        } else {
                                            colors.accentFill
                                        },
                                        contentColor = if (shizukuConnectionState is ShizukuConnectionState.Connected) {
                                            colors.success
                                        } else {
                                            colors.onAccent
                                        }
                                    )
                                ) {
                                    Icon(
                                        imageVector = if (shizukuConnectionState is ShizukuConnectionState.Connected) {
                                            Icons.Rounded.CheckCircle
                                        } else {
                                            Icons.Rounded.Bolt
                                        },
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = if (shizukuConnectionState is ShizukuConnectionState.Connected) {
                                            "Đã kết nối • Mở lại com.garena.game.kgvn"
                                        } else {
                                            "Kết nối Shizuku & Mở kgvn"
                                        },
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }

                                if (shizukuConnectionState is ShizukuConnectionState.NotInstalled ||
                                    shizukuConnectionState is ShizukuConnectionState.ServiceNotRunning
                                ) {
                                    OutlinedButton(
                                        onClick = {
                                            runCatching {
                                                context.startActivity(bridge.buildOpenShizukuIntent())
                                            }
                                        },
                                        modifier = Modifier
                                            .minimumInteractiveComponentSize()
                                            .height(48.dp),
                                        shape = RoundedCornerShape(50)
                                    ) {
                                        Icon(
                                            imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                                            contentDescription = "Mở Shizuku",
                                            tint = colors.accentText,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                            }
                        }

                        ExecutionMethod.ADB_WIFI -> {
                            Button(
                                onClick = onConnectAdb,
                                enabled = !isProbingAdb,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .minimumInteractiveComponentSize()
                                    .height(48.dp)
                                    .testTag("fix_lq_connect_adb_button"),
                                shape = RoundedCornerShape(50),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = if (adbProbeResult?.reachable == true) colors.surfaceElevated else colors.accentFill,
                                    contentColor = if (adbProbeResult?.reachable == true) colors.success else colors.onAccent
                                )
                            ) {
                                if (isProbingAdb) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(18.dp),
                                        color = colors.onAccent,
                                        strokeWidth = 2.dp
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text("Đang kết nối ADB WiFi...")
                                } else {
                                    Icon(
                                        imageVector = Icons.Rounded.WifiTethering,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = if (adbProbeResult?.reachable == true) {
                                            "Đã kết nối ADB • Mở lại kgvn"
                                        } else {
                                            "Kết nối ADB (${preferences.adbHost}:${preferences.adbPort})"
                                        },
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }

                        ExecutionMethod.STANDARD_SAF -> {
                            Button(
                                onClick = {
                                    safLauncher.launch(
                                        bridge.buildSafTreePickerIntent(gameStatus.packageName)
                                    )
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .minimumInteractiveComponentSize()
                                    .height(48.dp)
                                    .testTag("grant_saf_button"),
                                shape = RoundedCornerShape(50),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = if (hasSafGrant) colors.surfaceElevated else colors.accentFill,
                                    contentColor = if (hasSafGrant) colors.success else colors.onAccent
                                )
                            ) {
                                Icon(
                                    imageVector = if (hasSafGrant) Icons.Rounded.CheckCircle else Icons.Rounded.FolderOpen,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = if (hasSafGrant) {
                                        "Đã cấp quyền Android/data (Chọn lại)"
                                    } else {
                                        "Cấp quyền thư mục dữ liệu LQ (SAF)"
                                    },
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                    }
                }
            }

            // Live LQ Directory Browser + Quick Path Shortcut Chips
            item {
                StaggeredEntrance(index = 1) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .animateContentSize(spring(dampingRatio = 0.85f, stiffness = Spring.StiffnessMediumLow))
                            .clip(RoundedCornerShape(24.dp))
                            .background(colors.surfaceCard)
                            .border(1.dp, colors.surfaceBorder, RoundedCornerShape(24.dp))
                            .padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Trình duyệt thư mục LQ",
                                style = MaterialTheme.typography.titleMedium,
                                color = colors.textPrimary
                            )
                            Text(
                                text = browserState.displayPath.ifBlank {
                                    "Chưa mở thư mục (${preferences.executionMethod.shortBadge})"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = if (browserState.displayPath.isNotBlank()) colors.accentText else colors.textMuted,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            IconButton(
                                onClick = onNavigateUpDir,
                                enabled = browserState.parentStack.isNotEmpty() ||
                                    (preferences.executionMethod != ExecutionMethod.STANDARD_SAF &&
                                        browserState.currentPathOrUri.isNotBlank() &&
                                        browserState.currentPathOrUri != "/storage/emulated/0"),
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("browser_up_button")
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                    contentDescription = "Thư mục cha",
                                    tint = colors.textPrimary
                                )
                            }
                            IconButton(
                                onClick = onJumpToGameDir,
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("browser_home_kgvn_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.SportsEsports,
                                    contentDescription = "Về thư mục com.garena.game.kgvn",
                                    tint = colors.accentText
                                )
                            }
                            IconButton(
                                onClick = onRefreshDir,
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("browser_refresh_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Refresh,
                                    contentDescription = "Tải lại thư mục",
                                    tint = colors.textSecondary
                                )
                            }
                        }
                    }

                    // Quick Shortcut Chips
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        QuickShortcutChip(
                            label = "com.garena.game.kgvn",
                            onClick = { onJumpToSpecificPath("") }
                        )
                        QuickShortcutChip(
                            label = "files",
                            onClick = { onJumpToSpecificPath("files") }
                        )
                        QuickShortcutChip(
                            label = "Resources",
                            onClick = { onJumpToSpecificPath("files/Resources") }
                        )
                        QuickShortcutChip(
                            label = "Extra",
                            onClick = { onJumpToSpecificPath("files/Extra") }
                        )
                    }

                    when {
                        browserState.isLoading -> {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 16.dp),
                                horizontalArrangement = Arrangement.Center,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(22.dp),
                                    color = colors.accentText,
                                    strokeWidth = 2.dp
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                Text(
                                    text = "Đang đọc danh sách thư mục...",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.textSecondary
                                )
                            }
                        }

                        browserState.errorMessage != null -> {
                            Text(
                                text = browserState.errorMessage,
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.error
                            )
                        }

                        browserState.currentPathOrUri.isBlank() -> {
                            Text(
                                text = when (preferences.executionMethod) {
                                    ExecutionMethod.SHIZUKU ->
                                        "Bấm \"Kết nối Shizuku & Mở kgvn\" ở trên — app sẽ tự động mở thẳng /storage/emulated/0/Android/data/com.garena.game.kgvn."
                                    ExecutionMethod.ADB_WIFI ->
                                        "Bấm \"Kết nối ADB\" để duyệt trực tiếp thư mục com.garena.game.kgvn."
                                    ExecutionMethod.STANDARD_SAF ->
                                        "Cấp quyền SAF để xem và chỉnh sửa trực tiếp thư mục Liên Quân."
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.textSecondary
                            )
                        }

                        browserState.entries.isEmpty() -> {
                            Text(
                                text = "Thư mục đang trống.",
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.textMuted
                            )
                        }

                        else -> {
                            val visibleEntries = browserState.entries.take(40)
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                visibleEntries.forEach { entry ->
                                    BrowserEntryRow(
                                        entry = entry,
                                        busy = bridgeBusy,
                                        onOpen = { onOpenBrowserEntry(entry) },
                                        onDelete = { pendingDeleteEntry = entry }
                                    )
                                }
                                if (browserState.entries.size > visibleEntries.size) {
                                    Text(
                                        text = "...và ${browserState.entries.size - visibleEntries.size} mục khác",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = colors.textMuted
                                    )
                                }
                            }
                        }
                    }
                    }
                }
            }

            // NEW: FIX AUTO PRO (mod.tar) + Live Bloom 0-100% Progress Card
            item {
                val canonicalDest = "/storage/emulated/0/Android/data/${gameStatus.packageName ?: "com.garena.game.kgvn"}"
                val isModTarTransferring = modTarDownloadState is DownloadState.Downloading ||
                    modTarDownloadState is DownloadState.Resolving
                StaggeredEntrance(index = 2) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .animateContentSize(spring(dampingRatio = 0.85f, stiffness = Spring.StiffnessMediumLow))
                            .clip(RoundedCornerShape(24.dp))
                            .background(colors.surfaceCard)
                            .shimmerBorder(
                                colors = listOf(
                                    colors.surfaceBorder,
                                    colors.accentFill.copy(alpha = 0.85f),
                                    colors.bloomGlow.copy(alpha = 0.85f),
                                    colors.surfaceBorder
                                ),
                                strokeWidth = 1.6.dp,
                                cornerRadius = 24.dp,
                                durationMillis = 2500
                            )
                            .padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.AutoFixHigh,
                                    contentDescription = null,
                                    tint = colors.accentText
                                )
                                Text(
                                    text = "FIX AUTO PRO",
                                    style = MaterialTheme.typography.titleLarge,
                                    color = colors.textPrimary,
                                    fontWeight = FontWeight.ExtraBold
                                )
                            }
                            AnimatedPulseBadge(
                                text = "NEW",
                                containerColor = colors.accentFill,
                                contentColor = colors.onAccent
                            )
                        }

                        Text(
                            text = if (localModTarAvailable) {
                                "Đã có Resources.zip trên máy • Bấm FIX AUTO PRO để giải nén tìm thư mục & ghi đè vào $canonicalDest"
                            } else {
                                "Bấm FIX AUTO PRO để tải thẳng Resources.zip chạy ngầm, tự giải nén, tìm thư mục và ghi đè vào $canonicalDest."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = if (localModTarAvailable) colors.success else colors.textSecondary
                        )

                        AnimatedVisibility(
                            visible = isModTarTransferring,
                            enter = expandVertically() + fadeIn(),
                            exit = shrinkVertically() + fadeOut()
                        ) {
                            BloomDownloadProgressCard(
                                downloadState = modTarDownloadState,
                                onCancel = onCancelModTarDownload
                            )
                        }

                        if (modTarDownloadState is DownloadState.Error) {
                            InlineDownloadErrorCard(
                                error = modTarDownloadState,
                                onRetryDirect = onStartDirectModTarDownload,
                                onOpenWebVerify = onOpenModTarSheet
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Button(
                                onClick = onFixAutoProClicked,
                                enabled = !bridgeBusy && !isModTarTransferring,
                                modifier = Modifier
                                    .weight(1f)
                                    .minimumInteractiveComponentSize()
                                    .height(48.dp)
                                    .testTag("fix_auto_pro_button"),
                                shape = RoundedCornerShape(50),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = colors.accentFill,
                                    contentColor = colors.onAccent
                                )
                            ) {
                                if (bridgeBusy || isModTarTransferring) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(18.dp),
                                        color = colors.onAccent,
                                        strokeWidth = 2.dp
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = if (isModTarTransferring) "Đang tải ngầm..." else "Đang giải nén...",
                                        fontWeight = FontWeight.Bold
                                    )
                                } else {
                                    Text(
                                        text = if (localModTarAvailable) "FIX AUTO PRO • Nạp ngay" else "FIX AUTO PRO",
                                        fontWeight = FontWeight.ExtraBold
                                    )
                                }
                            }

                            OutlinedButton(
                                onClick = onOpenModTarSheet,
                                enabled = !bridgeBusy,
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .height(48.dp)
                                    .testTag("fix_auto_pro_setup_button"),
                                shape = RoundedCornerShape(50)
                            ) {
                                Text("Tùy chọn", color = colors.accentText, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }

            // Direct Injection for downloaded Allain pack
            item {
                val featured = builtInPacks.firstOrNull()
                if (featured != null) {
                    val destLabel = browserState.displayPath.ifBlank {
                        "/storage/emulated/0/Android/data/${gameStatus.packageName ?: "com.garena.game.kgvn"}"
                    }
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(24.dp))
                            .background(colors.surfaceCard)
                            .border(1.dp, colors.accentFill.copy(alpha = 0.35f), RoundedCornerShape(24.dp))
                            .padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Bolt,
                                contentDescription = null,
                                tint = colors.accentText
                            )
                            Text(
                                text = "Nạp nhanh gói mod đã tải",
                                style = MaterialTheme.typography.titleMedium,
                                color = colors.textPrimary
                            )
                        }
                        Text(
                            text = featured.fileName,
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.accentText,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = "Giải nén qua ${preferences.executionMethod.shortBadge} vào thư mục đang mở:\n$destLabel",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.textSecondary
                        )
                        Button(
                            onClick = { onInjectPack(featured) },
                            enabled = !bridgeBusy,
                            modifier = Modifier
                                .fillMaxWidth()
                                .minimumInteractiveComponentSize()
                                .height(48.dp)
                                .testTag("fix_lq_inject_button"),
                            shape = RoundedCornerShape(50),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = colors.accentFill,
                                contentColor = colors.onAccent
                            )
                        ) {
                            if (bridgeBusy) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(20.dp),
                                    color = colors.onAccent,
                                    strokeWidth = 2.dp
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Đang xử lý...")
                            } else {
                                Text("Giải nén & Nạp vào thư mục này", fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }

            // Fix Tools
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .animateContentSize(spring(dampingRatio = 0.85f, stiffness = Spring.StiffnessMediumLow))
                        .clip(RoundedCornerShape(24.dp))
                        .background(colors.surfaceCard)
                        .border(1.dp, colors.surfaceBorder, RoundedCornerShape(24.dp))
                        .padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = "Công cụ sửa lỗi Liên Quân",
                        style = MaterialTheme.typography.titleMedium,
                        color = colors.textPrimary
                    )

                    FixActionTile(
                        icon = Icons.Rounded.Build,
                        title = if (localFix0ZipAvailable) {
                            "Fix Update • 0.zip (Đã có sẵn -> Tự cài)"
                        } else {
                            "Fix Update • 0.zip (Tải ngầm & Tự cài)"
                        },
                        subtitle = "Gói vá lỗi mục Update & khôi phục dữ liệu cập nhật Liên Quân",
                        enabled = !bridgeBusy &&
                            fix0ZipDownloadState !is DownloadState.Downloading &&
                            fix0ZipDownloadState !is DownloadState.Resolving,
                        onClick = onFixUpdate0ZipClicked,
                        testTag = "fix_lq_0zip_button"
                    )
                    AnimatedVisibility(
                        visible = fix0ZipDownloadState is DownloadState.Downloading ||
                            fix0ZipDownloadState is DownloadState.Resolving,
                        enter = expandVertically() + fadeIn(),
                        exit = shrinkVertically() + fadeOut()
                    ) {
                        BloomDownloadProgressCard(
                            downloadState = fix0ZipDownloadState,
                            onCancel = { onCancelPackDownload(BuiltInModCatalog.fixUpdate0ZipPack.id) }
                        )
                    }
                    if (fix0ZipDownloadState is DownloadState.Error) {
                        InlineDownloadErrorCard(
                            error = fix0ZipDownloadState,
                            onRetryDirect = onFixUpdate0ZipClicked,
                            onOpenWebVerify = { onVerifyPackDownload(BuiltInModCatalog.fixUpdate0ZipPack) }
                        )
                    }

                    FixActionTile(
                        icon = Icons.Rounded.AutoFixHigh,
                        title = if (localResourcesZipAvailable) {
                            "Fix Mod Skin • Resources.zip (Đã có -> Tự cài)"
                        } else {
                            "Fix Mod Skin • Resources.zip (Tải ngầm & Tự cài)"
                        },
                        subtitle = "Khôi phục thư mục Resources khi Mod Skin bị lỗi hiệu ứng hoặc mạng",
                        enabled = !bridgeBusy &&
                            resourcesZipDownloadState !is DownloadState.Downloading &&
                            resourcesZipDownloadState !is DownloadState.Resolving,
                        onClick = onFixSkinResourcesClicked,
                        testTag = "fix_lq_resources_button"
                    )
                    AnimatedVisibility(
                        visible = resourcesZipDownloadState is DownloadState.Downloading ||
                            resourcesZipDownloadState is DownloadState.Resolving,
                        enter = expandVertically() + fadeIn(),
                        exit = shrinkVertically() + fadeOut()
                    ) {
                        BloomDownloadProgressCard(
                            downloadState = resourcesZipDownloadState,
                            onCancel = { onCancelPackDownload(BuiltInModCatalog.fixSkinResourcesPack.id) }
                        )
                    }
                    if (resourcesZipDownloadState is DownloadState.Error) {
                        InlineDownloadErrorCard(
                            error = resourcesZipDownloadState,
                            onRetryDirect = onFixSkinResourcesClicked,
                            onOpenWebVerify = { onVerifyPackDownload(BuiltInModCatalog.fixSkinResourcesPack) }
                        )
                    }

                    FixActionTile(
                        icon = Icons.Rounded.CleaningServices,
                        title = "Dọn tệp tạm & bộ nhớ đệm Mod",
                        subtitle = "Xóa các thư mục Cache, Temp, ShaderCache gây giật lag hoặc màn hình đen",
                        enabled = !bridgeBusy,
                        onClick = {
                            pendingConfirmClean = "dọn cache & tệp tạm" to setOf("Cache", "Temp", "ShaderCache")
                        },
                        testTag = "fix_clean_cache_button"
                    )

                    FixActionTile(
                        icon = Icons.Rounded.Restore,
                        title = "Gỡ tệp Mod gây lỗi mạng 20%",
                        subtitle = "Dọn thư mục Extra, Mod, CustomSkin trong game để khôi phục ổn định",
                        enabled = !bridgeBusy,
                        onClick = {
                            pendingConfirmClean = "gỡ tệp mod gây lỗi mạng" to setOf("Extra", "Mod", "CustomSkin")
                        },
                        testTag = "fix_remove_mod_button"
                    )

                    if (gameStatus.installed && gameStatus.packageName != null) {
                        OutlinedButton(
                            onClick = {
                                runCatching {
                                    context.startActivity(
                                        bridge.buildAppDetailsIntent(gameStatus.packageName)
                                    )
                                }
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .minimumInteractiveComponentSize()
                                .height(48.dp)
                                .testTag("open_lq_app_info_button"),
                            shape = RoundedCornerShape(50)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Build,
                                contentDescription = null,
                                tint = colors.textPrimary,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Mở thông tin ứng dụng Liên Quân", color = colors.textPrimary)
                        }
                    }
                }
            }

            // Execution Logs / Output
            if (bridgeActionResult != null) {
                item {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(22.dp))
                            .background(
                                if (bridgeActionResult.success) {
                                    colors.success.copy(alpha = 0.12f)
                                } else {
                                    colors.error.copy(alpha = 0.12f)
                                }
                            )
                            .border(
                                1.dp,
                                if (bridgeActionResult.success) colors.success.copy(alpha = 0.4f) else colors.error.copy(alpha = 0.4f),
                                RoundedCornerShape(22.dp)
                            )
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = if (bridgeActionResult.success) Icons.Rounded.Terminal else Icons.Rounded.WarningAmber,
                                    contentDescription = null,
                                    tint = if (bridgeActionResult.success) colors.success else colors.error
                                )
                                Text(
                                    text = "Kết quả thực thi",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = colors.textPrimary
                                )
                            }
                            TextButton(onClick = onClearResult) {
                                Text("Ẩn", color = colors.textSecondary)
                            }
                        }

                        Text(
                            text = bridgeActionResult.summary,
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.textPrimary
                        )

                        bridgeActionResult.logs.forEach { logLine ->
                            Text(
                                text = "• $logLine",
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.textSecondary
                            )
                        }
                    }
                }
            }
        }
    }

    val confirmTarget = pendingConfirmClean
    if (confirmTarget != null) {
        AlertDialog(
            onDismissRequest = { pendingConfirmClean = null },
            containerColor = colors.surfaceCard,
            titleContentColor = colors.textPrimary,
            textContentColor = colors.textSecondary,
            title = { Text("Xác nhận ${confirmTarget.first}") },
            text = {
                Text("Thao tác này sẽ xóa các thư mục ${confirmTarget.second.joinToString(", ")} qua ${preferences.executionMethod.shortBadge}. Bạn chắc chắn muốn tiếp tục?")
            },
            confirmButton = {
                Button(
                    onClick = {
                        val (label, folders) = confirmTarget
                        pendingConfirmClean = null
                        onRunCleanAction(folders, label)
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = colors.accentFill,
                        contentColor = colors.onAccent
                    )
                ) {
                    Text("Thực hiện", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingConfirmClean = null }) {
                    Text("Hủy", color = colors.textSecondary)
                }
            }
        )
    }

    val deleteTarget = pendingDeleteEntry
    if (deleteTarget != null) {
        AlertDialog(
            onDismissRequest = { pendingDeleteEntry = null },
            containerColor = colors.surfaceCard,
            titleContentColor = colors.textPrimary,
            textContentColor = colors.textSecondary,
            title = { Text("Xóa ${if (deleteTarget.isDirectory) "thư mục" else "tệp"}?") },
            text = {
                Text("Bạn có chắc muốn xóa \"${deleteTarget.name}\" khỏi dữ liệu game bằng ${preferences.executionMethod.shortBadge}?")
            },
            confirmButton = {
                Button(
                    onClick = {
                        val target = deleteTarget
                        pendingDeleteEntry = null
                        onDeleteBrowserEntry(target)
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = colors.error,
                        contentColor = Color.White
                    )
                ) {
                    Text("Xóa", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDeleteEntry = null }) {
                    Text("Hủy", color = colors.textSecondary)
                }
            }
        )
    }

    if (showModTarSheet) {
        val targetLabel = "/storage/emulated/0/Android/data/${gameStatus.packageName ?: "com.garena.game.kgvn"}"
        ModTarAutoProSheet(
            localModTarFound = localModTarAvailable,
            downloadState = modTarDownloadState,
            executionMethod = preferences.executionMethod,
            targetDirLabel = targetLabel,
            bridgeBusy = bridgeBusy,
            onDismiss = onDismissModTarSheet,
            onStartDirectDownload = onStartDirectModTarDownload,
            onDirectDownloadResolved = onModTarDirectResolved,
            onCancelDownload = onCancelModTarDownload,
            onModTarFilePicked = onModTarFilePicked,
            onApplyModTarNow = onApplyModTarNow
        )
    }
}

@Composable
private fun QuickShortcutChip(
    label: String,
    onClick: () -> Unit
) {
    val colors = ProModTheme.colors
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(colors.surfaceElevated)
            .border(1.dp, colors.surfaceBorder, RoundedCornerShape(50))
            .bouncyClickable(pressedScale = 0.94f, onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Icon(
            imageVector = Icons.Rounded.Folder,
            contentDescription = null,
            tint = colors.accentText,
            modifier = Modifier.size(14.dp)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = colors.textPrimary,
            fontWeight = FontWeight.Medium
        )
    }
}

@Composable
private fun BrowserEntryRow(
    entry: RemoteDirEntry,
    busy: Boolean,
    onOpen: () -> Unit,
    onDelete: () -> Unit
) {
    val colors = ProModTheme.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(14.dp))
            .background(colors.surfaceElevated)
            .bouncyClickable(enabled = entry.isDirectory && !busy, pressedScale = 0.98f, onClick = onOpen)
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Icon(
            imageVector = if (entry.isDirectory) Icons.Rounded.Folder else Icons.Rounded.Description,
            contentDescription = null,
            tint = if (entry.isDirectory) colors.accentText else colors.textSecondary,
            modifier = Modifier.size(22.dp)
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = entry.name,
                style = MaterialTheme.typography.bodyMedium,
                color = colors.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = if (entry.isDirectory) "Thư mục" else formatBytesCompact(entry.sizeBytes),
                style = MaterialTheme.typography.labelSmall,
                color = colors.textMuted
            )
        }
        IconButton(
            onClick = onDelete,
            enabled = !busy,
            modifier = Modifier.minimumInteractiveComponentSize()
        ) {
            Icon(
                imageVector = Icons.Rounded.DeleteOutline,
                contentDescription = "Xóa ${entry.name}",
                tint = colors.error,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

private fun formatBytesCompact(bytes: Long): String {
    if (bytes < 1024L) return "$bytes B"
    val kb = bytes / 1024.0
    if (kb < 1024.0) return String.format(Locale.US, "%.1f KB", kb)
    val mb = kb / 1024.0
    return String.format(Locale.US, "%.2f MB", mb)
}

@Composable
private fun FixActionTile(
    icon: ImageVector,
    title: String,
    subtitle: String,
    enabled: Boolean,
    onClick: () -> Unit,
    testTag: String
) {
    val colors = ProModTheme.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(18.dp))
            .background(colors.surfaceElevated)
            .bouncyClickable(enabled = enabled, pressedScale = 0.975f, onClick = onClick)
            .padding(14.dp)
            .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Box(
            modifier = Modifier
                .size(44.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(colors.accentFill.copy(alpha = 0.16f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = colors.accentText,
                modifier = Modifier.size(22.dp)
            )
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = colors.textPrimary
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = colors.textSecondary
            )
        }
    }
}
