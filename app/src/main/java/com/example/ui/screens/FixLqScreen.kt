package com.example.ui.screens

import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.AdbProbeResult
import com.example.data.BridgeActionResult
import com.example.data.ExecutionMethod
import com.example.data.GamePackageStatus
import com.example.data.LocalAppPreferences
import com.example.data.LqEnvironmentBridge
import com.example.data.RemoteDirEntry
import com.example.data.ShizukuAppStatus
import com.example.data.SkinPackItem
import com.example.shizuku.ShizukuConnectionState
import com.example.ui.DirectoryBrowserState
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
    bridgeActionResult: BridgeActionResult?,
    builtInPacks: List<SkinPackItem>,
    bridge: LqEnvironmentBridge,
    onRefreshStatus: () -> Unit,
    onConnectShizuku: () -> Unit,
    onConnectAdb: () -> Unit,
    onSafTreeSelected: (android.net.Uri?) -> Unit,
    onJumpToGameDir: () -> Unit,
    onOpenBrowserEntry: (RemoteDirEntry) -> Unit,
    onNavigateUpDir: () -> Unit,
    onRefreshDir: () -> Unit,
    onDeleteBrowserEntry: (RemoteDirEntry) -> Unit,
    onInjectPack: (SkinPackItem) -> Unit,
    onRunCleanAction: (Set<String>, String) -> Unit,
    onOpenExecutionSettings: () -> Unit,
    onClearResult: () -> Unit,
    modifier: Modifier = Modifier
) {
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
                bottom = 116.dp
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
                            color = TextPrimary
                        )
                        Text(
                            text = "Truy cập com.garena.game.kgvn, nạp tệp & sửa lỗi",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary
                        )
                    }
                    IconButton(
                        onClick = onRefreshStatus,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clip(CircleShape)
                            .background(SurfaceCard)
                            .testTag("fix_lq_refresh_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Refresh,
                            contentDescription = "Làm mới trạng thái",
                            tint = LimeVolt
                        )
                    }
                }
            }

            // Detected Game & Active Method Connection Card
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(24.dp))
                        .background(SurfaceCard)
                        .border(1.dp, SurfaceBorder, RoundedCornerShape(24.dp))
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
                            tint = if (gameStatus.installed) SuccessMint else ErrorCoral
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (gameStatus.installed) {
                                    "Đã tìm thấy Liên Quân Mobile"
                                } else {
                                    "Chưa phát hiện gói Liên Quân"
                                },
                                style = MaterialTheme.typography.titleMedium,
                                color = TextPrimary
                            )
                            Text(
                                text = if (gameStatus.installed) {
                                    "${gameStatus.packageName} • v${gameStatus.versionName}"
                                } else {
                                    "Mục tiêu mặc định: com.garena.game.kgvn"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = if (gameStatus.installed) SuccessMint else TextMuted
                            )
                        }
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(SurfaceElevated)
                            .clickable(onClick = onOpenExecutionSettings)
                            .padding(12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Phương thức: ${preferences.executionMethod.title}",
                                style = MaterialTheme.typography.labelLarge,
                                color = LimeVolt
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
                                color = TextSecondary
                            )
                        }
                        Text(
                            text = "Đổi",
                            style = MaterialTheme.typography.labelLarge,
                            color = LimeVolt,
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
                                            SurfaceElevated
                                        } else {
                                            LimeVolt
                                        },
                                        contentColor = if (shizukuConnectionState is ShizukuConnectionState.Connected) {
                                            SuccessMint
                                        } else {
                                            OnLimeVolt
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
                                        onClick = { context.startActivity(bridge.buildOpenShizukuIntent()) },
                                        modifier = Modifier
                                            .minimumInteractiveComponentSize()
                                            .height(48.dp),
                                        shape = RoundedCornerShape(50)
                                    ) {
                                        Icon(
                                            imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                                            contentDescription = "Mở Shizuku",
                                            tint = LimeVolt,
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
                                    containerColor = if (adbProbeResult?.reachable == true) SurfaceElevated else LimeVolt,
                                    contentColor = if (adbProbeResult?.reachable == true) SuccessMint else OnLimeVolt
                                )
                            ) {
                                if (isProbingAdb) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(18.dp),
                                        color = OnLimeVolt,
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
                                    containerColor = if (hasSafGrant) SurfaceElevated else LimeVolt,
                                    contentColor = if (hasSafGrant) SuccessMint else OnLimeVolt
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

            // Live LQ Directory Browser (Auto-navigates to com.garena.game.kgvn when Shizuku/ADB connects)
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(24.dp))
                        .background(SurfaceCard)
                        .border(1.dp, SurfaceBorder, RoundedCornerShape(24.dp))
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
                                color = TextPrimary
                            )
                            Text(
                                text = browserState.displayPath.ifBlank {
                                    "Chưa mở thư mục (${preferences.executionMethod.shortBadge})"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = if (browserState.displayPath.isNotBlank()) LimeVolt else TextMuted,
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
                                    tint = TextPrimary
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
                                    tint = LimeVolt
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
                                    tint = TextSecondary
                                )
                            }
                        }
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
                                    color = LimeVolt,
                                    strokeWidth = 2.dp
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                Text(
                                    text = "Đang đọc danh sách thư mục...",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = TextSecondary
                                )
                            }
                        }

                        browserState.errorMessage != null -> {
                            Text(
                                text = browserState.errorMessage,
                                style = MaterialTheme.typography.bodySmall,
                                color = ErrorCoral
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
                                color = TextSecondary
                            )
                        }

                        browserState.entries.isEmpty() -> {
                            Text(
                                text = "Thư mục đang trống.",
                                style = MaterialTheme.typography.bodySmall,
                                color = TextMuted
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
                                        color = TextMuted
                                    )
                                }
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
                            .background(SurfaceCard)
                            .border(1.dp, LimeVolt.copy(alpha = 0.3f), RoundedCornerShape(24.dp))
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
                                tint = LimeVolt
                            )
                            Text(
                                text = "Nạp nhanh gói mod đã tải",
                                style = MaterialTheme.typography.titleMedium,
                                color = TextPrimary
                            )
                        }
                        Text(
                            text = featured.fileName,
                            style = MaterialTheme.typography.bodyMedium,
                            color = LimeVolt,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = "Giải nén qua ${preferences.executionMethod.shortBadge} vào thư mục đang mở:\n$destLabel",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary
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
                                containerColor = LimeVolt,
                                contentColor = OnLimeVolt
                            )
                        ) {
                            if (bridgeBusy) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(20.dp),
                                    color = OnLimeVolt,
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
                        .clip(RoundedCornerShape(24.dp))
                        .background(SurfaceCard)
                        .border(1.dp, SurfaceBorder, RoundedCornerShape(24.dp))
                        .padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = "Công cụ sửa lỗi Liên Quân",
                        style = MaterialTheme.typography.titleMedium,
                        color = TextPrimary
                    )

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
                                context.startActivity(
                                    bridge.buildAppDetailsIntent(gameStatus.packageName)
                                )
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
                                tint = TextPrimary,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Mở thông tin ứng dụng Liên Quân", color = TextPrimary)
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
                                    SuccessMint.copy(alpha = 0.12f)
                                } else {
                                    ErrorCoral.copy(alpha = 0.12f)
                                }
                            )
                            .border(
                                1.dp,
                                if (bridgeActionResult.success) SuccessMint.copy(alpha = 0.4f) else ErrorCoral.copy(alpha = 0.4f),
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
                                    tint = if (bridgeActionResult.success) SuccessMint else ErrorCoral
                                )
                                Text(
                                    text = "Kết quả thực thi",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = TextPrimary
                                )
                            }
                            TextButton(onClick = onClearResult) {
                                Text("Ẩn", color = TextSecondary)
                            }
                        }

                        Text(
                            text = bridgeActionResult.summary,
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextPrimary
                        )

                        bridgeActionResult.logs.forEach { logLine ->
                            Text(
                                text = "• $logLine",
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary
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
            containerColor = SurfaceCard,
            titleContentColor = TextPrimary,
            textContentColor = TextSecondary,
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
                        containerColor = LimeVolt,
                        contentColor = OnLimeVolt
                    )
                ) {
                    Text("Thực hiện", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingConfirmClean = null }) {
                    Text("Hủy", color = TextSecondary)
                }
            }
        )
    }

    val deleteTarget = pendingDeleteEntry
    if (deleteTarget != null) {
        AlertDialog(
            onDismissRequest = { pendingDeleteEntry = null },
            containerColor = SurfaceCard,
            titleContentColor = TextPrimary,
            textContentColor = TextSecondary,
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
                        containerColor = ErrorCoral,
                        contentColor = TextPrimary
                    )
                ) {
                    Text("Xóa", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDeleteEntry = null }) {
                    Text("Hủy", color = TextSecondary)
                }
            }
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
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(14.dp))
            .background(SurfaceElevated)
            .clickable(enabled = entry.isDirectory && !busy, onClick = onOpen)
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Icon(
            imageVector = if (entry.isDirectory) Icons.Rounded.Folder else Icons.Rounded.Description,
            contentDescription = null,
            tint = if (entry.isDirectory) LimeVolt else TextSecondary,
            modifier = Modifier.size(22.dp)
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = entry.name,
                style = MaterialTheme.typography.bodyMedium,
                color = TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = if (entry.isDirectory) "Thư mục" else formatBytesCompact(entry.sizeBytes),
                style = MaterialTheme.typography.labelSmall,
                color = TextMuted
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
                tint = ErrorCoral,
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
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(18.dp))
            .background(SurfaceElevated)
            .clickable(enabled = enabled, onClick = onClick)
            .padding(14.dp)
            .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Box(
            modifier = Modifier
                .size(44.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(LimeVolt.copy(alpha = 0.14f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = LimeVolt,
                modifier = Modifier.size(22.dp)
            )
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = TextPrimary
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = TextSecondary
            )
        }
    }
}
