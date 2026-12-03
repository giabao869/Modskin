package com.example.ui.screens

import android.content.Intent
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.AccountCircle
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.RadioButtonChecked
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.WifiTethering
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import com.example.R
import com.example.auth.onGoogleSignInClicked
import com.example.auth.signOut
import com.example.data.AdbProbeResult
import com.example.data.ExecutionMethod
import com.example.data.GamePackageStatus
import com.example.data.LocalAppPreferences
import com.example.data.LqEnvironmentBridge
import com.example.data.ShizukuAppStatus
import com.example.shizuku.ShizukuConnectionState
import com.example.ui.theme.ErrorCoral
import com.example.ui.theme.FacebookBlue
import com.example.ui.theme.GoogleBlue
import com.example.ui.theme.LimeVolt
import com.example.ui.theme.OnLimeVolt
import com.example.ui.theme.SuccessMint
import com.example.ui.theme.SurfaceBorder
import com.example.ui.theme.SurfaceCard
import com.example.ui.theme.SurfaceElevated
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.google.firebase.auth.FirebaseUser

@Composable
fun SettingsScreen(
    currentUser: FirebaseUser?,
    preferences: LocalAppPreferences,
    gameStatus: GamePackageStatus,
    shizukuStatus: ShizukuAppStatus,
    shizukuConnectionState: ShizukuConnectionState,
    adbProbeResult: AdbProbeResult?,
    isProbingAdb: Boolean,
    bridge: LqEnvironmentBridge,
    onSelectExecutionMethod: (ExecutionMethod) -> Unit,
    onConnectShizuku: () -> Unit,
    onTestAdbEndpoint: (host: String, port: Int) -> Unit,
    onSafTreeSelected: (android.net.Uri?) -> Unit,
    onToggleNotify: (Boolean) -> Unit,
    onToggleAutoResolve: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    var isSigningIn by remember { mutableStateOf(false) }
    var authErrorMessage by remember { mutableStateOf<String?>(null) }
    var showFacebookNotice by remember { mutableStateOf(false) }

    var adbHostInput by remember(preferences.adbHost) { mutableStateOf(preferences.adbHost) }
    var adbPortInput by remember(preferences.adbPort) { mutableStateOf(preferences.adbPort.toString()) }

    val hasSafGrant = remember(preferences.safTreeUri) {
        bridge.hasPersistedSafGrant(preferences.safTreeUri)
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
                // Provider may not offer persistable grants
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
                Column(modifier = Modifier.padding(top = 4.dp)) {
                    Text(
                        text = stringResource(R.string.tab_settings),
                        style = MaterialTheme.typography.headlineMedium,
                        color = TextPrimary
                    )
                    Text(
                        text = "Phương thức chạy (SAF / Shizuku / ADB WiFi) & tài khoản",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                }
            }

            // Execution Mode Settings (SAF / Shizuku / ADB WiFi)
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(24.dp))
                        .background(SurfaceCard)
                        .border(1.dp, LimeVolt.copy(alpha = 0.28f), RoundedCornerShape(24.dp))
                        .padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = "Cài đặt phương thức chạy",
                        style = MaterialTheme.typography.titleMedium,
                        color = TextPrimary
                    )
                    Text(
                        text = "Chọn cách truy cập thư mục Android/data để nạp mod và sửa lỗi trực tiếp vào Liên Quân.",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )

                    ExecutionMethod.entries.forEach { method ->
                        val isSelected = preferences.executionMethod == method
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(18.dp))
                                .background(
                                    if (isSelected) LimeVolt.copy(alpha = 0.12f) else SurfaceElevated
                                )
                                .border(
                                    width = 1.dp,
                                    color = if (isSelected) LimeVolt else SurfaceBorder,
                                    shape = RoundedCornerShape(18.dp)
                                )
                                .clickable { onSelectExecutionMethod(method) }
                                .padding(14.dp)
                                .testTag("exec_method_${method.name.lowercase()}"),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(
                                    imageVector = if (isSelected) {
                                        Icons.Rounded.RadioButtonChecked
                                    } else {
                                        Icons.Rounded.RadioButtonUnchecked
                                    },
                                    contentDescription = null,
                                    tint = if (isSelected) LimeVolt else TextMuted
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = method.title,
                                        style = MaterialTheme.typography.titleMedium,
                                        color = TextPrimary
                                    )
                                    Text(
                                        text = method.subtitle,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = TextSecondary
                                    )
                                }
                            }

                            if (isSelected && method == ExecutionMethod.STANDARD_SAF) {
                                Button(
                                    onClick = {
                                        safLauncher.launch(
                                            bridge.buildSafTreePickerIntent(gameStatus.packageName)
                                        )
                                    },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .minimumInteractiveComponentSize()
                                        .height(48.dp),
                                    shape = RoundedCornerShape(50),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = if (hasSafGrant) SurfaceCard else LimeVolt,
                                        contentColor = if (hasSafGrant) SuccessMint else OnLimeVolt
                                    )
                                ) {
                                    Icon(
                                        imageVector = if (hasSafGrant) Icons.Rounded.CheckCircle else Icons.Rounded.FolderOpen,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = if (hasSafGrant) {
                                            "Đã cấp quyền SAF (Chọn lại)"
                                        } else {
                                            "Chọn thư mục Android/data LQ"
                                        },
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }

                            if (isSelected && method == ExecutionMethod.SHIZUKU) {
                                val (statusText, statusColor) = when (shizukuConnectionState) {
                                    ShizukuConnectionState.NotInstalled ->
                                        "Chưa cài ứng dụng Shizuku trên thiết bị." to ErrorCoral
                                    ShizukuConnectionState.ServiceNotRunning ->
                                        "Đã cài Shizuku (${shizukuStatus.versionName ?: "OK"}), nhưng dịch vụ Shizuku chưa chạy." to ErrorCoral
                                    ShizukuConnectionState.PermissionRequired ->
                                        "Dịch vụ Shizuku đang chạy. Bấm nút bên dưới để cấp quyền & tự mở com.garena.game.kgvn." to LimeVolt
                                    ShizukuConnectionState.Binding ->
                                        "Đang kết nối UserService Shizuku..." to LimeVolt
                                    is ShizukuConnectionState.Connected ->
                                        "Đã kết nối Shizuku (UID ${shizukuConnectionState.uid} • API v${shizukuConnectionState.apiVersion})." to SuccessMint
                                    is ShizukuConnectionState.Error ->
                                        shizukuConnectionState.message to ErrorCoral
                                }

                                Text(
                                    text = statusText,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = statusColor
                                )

                                Button(
                                    onClick = onConnectShizuku,
                                    enabled = shizukuConnectionState !is ShizukuConnectionState.Binding,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .minimumInteractiveComponentSize()
                                        .height(48.dp)
                                        .testTag("connect_shizuku_button"),
                                    shape = RoundedCornerShape(50),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = if (shizukuConnectionState is ShizukuConnectionState.Connected) {
                                            SurfaceCard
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
                                    if (shizukuConnectionState is ShizukuConnectionState.Binding) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(18.dp),
                                            color = OnLimeVolt,
                                            strokeWidth = 2.dp
                                        )
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text("Đang kết nối Shizuku...")
                                    } else {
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
                                                "Đã kết nối • Mở com.garena.game.kgvn"
                                            } else {
                                                "Kết nối Shizuku & Mở com.garena.game.kgvn"
                                            },
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.End
                                ) {
                                    TextButton(
                                        onClick = {
                                            context.startActivity(bridge.buildOpenShizukuIntent())
                                        }
                                    ) {
                                        Text(
                                            text = if (shizukuStatus.installed) "Mở app Shizuku" else "Tải Shizuku",
                                            color = LimeVolt,
                                            fontWeight = FontWeight.Bold
                                        )
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Icon(
                                            imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                                            contentDescription = null,
                                            tint = LimeVolt,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                }
                            }

                            if (isSelected && method == ExecutionMethod.ADB_WIFI) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    OutlinedTextField(
                                        value = adbHostInput,
                                        onValueChange = { adbHostInput = it },
                                        label = { Text("IP máy") },
                                        singleLine = true,
                                        modifier = Modifier.weight(1.4f)
                                    )
                                    OutlinedTextField(
                                        value = adbPortInput,
                                        onValueChange = { value ->
                                            adbPortInput = value.filter { it.isDigit() }.take(5)
                                        },
                                        label = { Text("Cổng") },
                                        singleLine = true,
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                        modifier = Modifier.weight(1f)
                                    )
                                }

                                Button(
                                    onClick = {
                                        val parsedPort = adbPortInput.toIntOrNull() ?: 5555
                                        onTestAdbEndpoint(adbHostInput, parsedPort)
                                    },
                                    enabled = !isProbingAdb,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .minimumInteractiveComponentSize()
                                        .height(48.dp)
                                        .testTag("test_adb_wifi_button"),
                                    shape = RoundedCornerShape(50),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = LimeVolt,
                                        contentColor = OnLimeVolt
                                    )
                                ) {
                                    if (isProbingAdb) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(18.dp),
                                            color = OnLimeVolt,
                                            strokeWidth = 2.dp
                                        )
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text("Đang bắt tay RSA & kết nối ADB...")
                                    } else {
                                        Icon(
                                            imageVector = Icons.Rounded.WifiTethering,
                                            contentDescription = null,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("Kết nối ADB WiFi & Mở LQ", fontWeight = FontWeight.Bold)
                                    }
                                }

                                if (adbProbeResult != null) {
                                    Text(
                                        text = if (!adbProbeResult.shellIdentity.isNullOrBlank()) {
                                            "${adbProbeResult.message} (${adbProbeResult.shellIdentity})"
                                        } else {
                                            adbProbeResult.message
                                        },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = if (adbProbeResult.reachable) SuccessMint else ErrorCoral
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Account card: Google Sign-In & Facebook
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(24.dp))
                        .background(SurfaceCard)
                        .border(1.dp, SurfaceBorder, RoundedCornerShape(24.dp))
                        .padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Text(
                        text = "Tài khoản & Đồng bộ",
                        style = MaterialTheme.typography.titleMedium,
                        color = TextPrimary
                    )

                    if (currentUser == null) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(CircleShape)
                                    .background(SurfaceElevated),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.AccountCircle,
                                    contentDescription = null,
                                    tint = TextSecondary,
                                    modifier = Modifier.size(28.dp)
                                )
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Chưa đăng nhập",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = TextPrimary
                                )
                                Text(
                                    text = "Đăng nhập để lưu danh sách mod cá nhân và đồng bộ cài đặt.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = TextSecondary
                                )
                            }
                        }

                        if (authErrorMessage != null) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(ErrorCoral.copy(alpha = 0.14f))
                                    .padding(12.dp)
                            ) {
                                Text(
                                    text = authErrorMessage!!,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = ErrorCoral
                                )
                            }
                        }

                        Button(
                            onClick = {
                                authErrorMessage = null
                                isSigningIn = true
                                onGoogleSignInClicked(
                                    context = context,
                                    credentialManager = credentialManager,
                                    scope = scope,
                                    onAuthSuccess = {
                                        isSigningIn = false
                                        authErrorMessage = null
                                    },
                                    onAuthError = { msg ->
                                        isSigningIn = false
                                        authErrorMessage = msg
                                    },
                                    onAuthCancelled = { cancelMsg ->
                                        isSigningIn = false
                                        authErrorMessage = cancelMsg
                                    }
                                )
                            },
                            enabled = !isSigningIn,
                            modifier = Modifier
                                .fillMaxWidth()
                                .minimumInteractiveComponentSize()
                                .height(50.dp)
                                .testTag("google_sign_in_button"),
                            shape = RoundedCornerShape(50),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = Color.White,
                                contentColor = Color(0xFF15161C)
                            )
                        ) {
                            if (isSigningIn) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(20.dp),
                                    color = GoogleBlue,
                                    strokeWidth = 2.dp
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Đang kết nối Google...")
                            } else {
                                Icon(
                                    imageVector = Icons.Rounded.Public,
                                    contentDescription = null,
                                    tint = GoogleBlue,
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = stringResource(R.string.sign_in_google),
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }

                        Button(
                            onClick = { showFacebookNotice = true },
                            modifier = Modifier
                                .fillMaxWidth()
                                .minimumInteractiveComponentSize()
                                .height(50.dp)
                                .testTag("facebook_sign_in_button"),
                            shape = RoundedCornerShape(50),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = FacebookBlue,
                                contentColor = Color.White
                            )
                        ) {
                            Text(
                                text = "f",
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.ExtraBold,
                                color = Color.White
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = stringResource(R.string.sign_in_facebook),
                                fontWeight = FontWeight.Bold
                            )
                        }
                    } else {
                        val displayName = currentUser.displayName?.takeIf { it.isNotBlank() }
                            ?: "Người dùng Google"
                        val email = currentUser.email.orEmpty()
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(18.dp))
                                .background(SurfaceElevated)
                                .padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(CircleShape)
                                    .background(LimeVolt),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = displayName.first().uppercase(),
                                    style = MaterialTheme.typography.titleLarge,
                                    color = OnLimeVolt,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = displayName,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = TextPrimary
                                )
                                if (email.isNotEmpty()) {
                                    Text(
                                        text = email,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = TextSecondary
                                    )
                                }
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.CloudDone,
                                        contentDescription = null,
                                        tint = SuccessMint,
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Text(
                                        text = "Đã đồng bộ với Google",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = SuccessMint
                                    )
                                }
                            }
                        }

                        OutlinedButton(
                            onClick = { signOut(credentialManager, scope) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .minimumInteractiveComponentSize()
                                .height(48.dp)
                                .testTag("sign_out_button"),
                            shape = RoundedCornerShape(50)
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.Logout,
                                contentDescription = null,
                                tint = ErrorCoral,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = stringResource(R.string.sign_out),
                                color = ErrorCoral,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }
            }

            // Download settings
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
                        text = "Tùy chọn tải xuống",
                        style = MaterialTheme.typography.titleMedium,
                        color = TextPrimary
                    )

                    SettingToggleRow(
                        icon = Icons.Rounded.Link,
                        title = "Tự động lấy link MediaFire",
                        subtitle = "Giải mã liên kết tải trực tiếp trước khi lưu về máy",
                        checked = preferences.autoResolveDirectLink,
                        onCheckedChange = onToggleAutoResolve,
                        testTag = "toggle_auto_resolve"
                    )

                    SettingToggleRow(
                        icon = Icons.Rounded.NotificationsActive,
                        title = "Thông báo khi tải xong",
                        subtitle = "Hiển thị thanh xác nhận khi tệp ZIP hoàn tất",
                        checked = preferences.notifyOnComplete,
                        onCheckedChange = onToggleNotify,
                        testTag = "toggle_notify_complete"
                    )
                }
            }

            // App info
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
                        text = "Thông tin ứng dụng",
                        style = MaterialTheme.typography.titleMedium,
                        color = TextPrimary
                    )
                    InfoRow(
                        icon = Icons.Rounded.FolderOpen,
                        label = "Thư mục lưu tệp",
                        value = "Downloads/ProModSkin"
                    )
                    InfoRow(
                        icon = Icons.Rounded.Info,
                        label = "Phiên bản",
                        value = "Pro Mod Skin v1.2.0"
                    )
                }
            }
        }
    }

    if (showFacebookNotice) {
        AlertDialog(
            onDismissRequest = { showFacebookNotice = false },
            containerColor = SurfaceCard,
            titleContentColor = TextPrimary,
            textContentColor = TextSecondary,
            title = { Text("Đăng nhập Facebook") },
            text = {
                Text(
                    "Đăng nhập bằng Facebook cần cấu hình Facebook App ID, Client Token và Key Hash chữ ký APK trên Meta for Developers. Hiện tại Google Sign-In đã được tích hợp sẵn trong app."
                )
            },
            confirmButton = {
                TextButton(onClick = { showFacebookNotice = false }) {
                    Text("Đã hiểu", color = LimeVolt, fontWeight = FontWeight.Bold)
                }
            }
        )
    }
}

@Composable
private fun SettingToggleRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    testTag: String
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(SurfaceElevated)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = LimeVolt,
            modifier = Modifier.size(22.dp)
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge,
                color = TextPrimary
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = TextMuted
            )
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            modifier = Modifier.testTag(testTag),
            colors = SwitchDefaults.colors(
                checkedThumbColor = OnLimeVolt,
                checkedTrackColor = LimeVolt,
                uncheckedThumbColor = TextSecondary,
                uncheckedTrackColor = SurfaceCard
            )
        )
    }
}

@Composable
private fun InfoRow(
    icon: ImageVector,
    label: String,
    value: String
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(SurfaceElevated)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = TextSecondary,
            modifier = Modifier.size(20.dp)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = TextSecondary,
            modifier = Modifier.weight(1f)
        )
        Text(
            text = value,
            style = MaterialTheme.typography.labelLarge,
            color = TextPrimary
        )
    }
}
