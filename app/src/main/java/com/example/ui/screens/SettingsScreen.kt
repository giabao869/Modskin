package com.example.ui.screens

import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.automirrored.rounded.Subject
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.RadioButtonChecked
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material.icons.rounded.WifiTethering
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import com.example.R
import com.example.auth.LocalAccountSession
import com.example.auth.onGoogleSignInClicked
import com.example.auth.signOut
import com.example.data.AdbProbeResult
import com.example.data.ExecutionMethod
import com.example.data.GamePackageStatus
import com.example.data.LocalAppPreferences
import com.example.data.LqEnvironmentBridge
import com.example.data.ShizukuAppStatus
import com.example.shizuku.ShizukuConnectionState
import com.example.ui.components.AnimatedPulseBadge
import com.example.ui.components.HeroMosaicBackground
import com.example.ui.components.PulsingStatusBeacon
import com.example.ui.components.StaggeredEntrance
import com.example.ui.components.bouncyClickable
import com.example.ui.components.shimmerBorder
import com.example.ui.theme.GoogleBlue
import com.example.ui.theme.ProModTheme
import com.google.firebase.auth.FirebaseUser

@Composable
fun SettingsScreen(
    currentUser: FirebaseUser?,
    localAccount: LocalAccountSession?,
    authBusy: Boolean,
    authError: String?,
    preferences: LocalAppPreferences,
    downloadedPackCount: Int,
    gameStatus: GamePackageStatus,
    shizukuStatus: ShizukuAppStatus,
    shizukuConnectionState: ShizukuConnectionState,
    adbProbeResult: AdbProbeResult?,
    isProbingAdb: Boolean,
    bridge: LqEnvironmentBridge,
    onLoginLocal: (usernameOrEmail: String, password: String) -> Unit,
    onRegisterLocal: (usernameOrEmail: String, displayName: String, password: String) -> Unit,
    onLogoutLocal: () -> Unit,
    onClearAuthError: () -> Unit,
    onSelectExecutionMethod: (ExecutionMethod) -> Unit,
    onConnectShizuku: () -> Unit,
    onTestAdbEndpoint: (host: String, port: Int) -> Unit,
    onSafTreeSelected: (android.net.Uri?) -> Unit,
    onToggleDarkTheme: (Boolean) -> Unit,
    onSaveProfile: (displayName: String, bio: String) -> Unit,
    onToggleNotify: (Boolean) -> Unit,
    onToggleAutoResolve: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = ProModTheme.colors
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    var isSigningIn by remember { mutableStateOf(false) }
    var googleErrorMessage by remember { mutableStateOf<String?>(null) }
    var showEditProfileDialog by remember { mutableStateOf(false) }

    var isRegisterMode by rememberSaveable { mutableStateOf(false) }
    var usernameInput by rememberSaveable { mutableStateOf("") }
    var displayNameInput by rememberSaveable { mutableStateOf("") }
    var passwordInput by rememberSaveable { mutableStateOf("") }
    var showPassword by rememberSaveable { mutableStateOf(false) }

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

    val resolvedDisplayName = preferences.customDisplayName.ifBlank {
        localAccount?.displayName?.takeIf { it.isNotBlank() }
            ?: currentUser?.displayName?.takeIf { it.isNotBlank() }
            ?: "Thành viên Pro Mod"
    }
    val resolvedBio = preferences.customBio.ifBlank {
        localAccount?.bio?.takeIf { it.isNotBlank() }
            ?: if (currentUser != null) "Đã kết nối đồng bộ đám mây Google" else "Chưa đặt tiểu sử..."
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
                Column(modifier = Modifier.padding(top = 4.dp)) {
                    Text(
                        text = stringResource(R.string.tab_settings),
                        style = MaterialTheme.typography.headlineMedium,
                        color = colors.textPrimary
                    )
                    Text(
                        text = "Giao diện Đen / Sáng, phương thức chạy & hồ sơ",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.textSecondary
                    )
                }
            }

            // Brand Dot-Grid Header Card
            item {
                val infinite = rememberInfiniteTransition(label = "brand_hero_anim")
                val logoPulse by infinite.animateFloat(
                    initialValue = 0.96f,
                    targetValue = 1.04f,
                    animationSpec = infiniteRepeatable(
                        animation = tween(2000, easing = FastOutSlowInEasing),
                        repeatMode = RepeatMode.Reverse
                    ),
                    label = "brand_logo_pulse"
                )
                StaggeredEntrance(index = 0) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(26.dp))
                            .background(colors.surfaceCard)
                            .shimmerBorder(
                                colors = listOf(
                                    colors.surfaceBorder,
                                    colors.accentFill.copy(alpha = 0.72f),
                                    colors.bloomGlow.copy(alpha = 0.65f),
                                    colors.surfaceBorder
                                ),
                                strokeWidth = 1.4.dp,
                                cornerRadius = 26.dp,
                                durationMillis = 3200
                            )
                    ) {
                        HeroMosaicBackground(
                            modifier = Modifier.matchParentSize(),
                            tileColor = if (colors.isDark) Color.White else colors.accentText,
                            fadeColor = colors.surfaceCard
                        )
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 20.dp, horizontal = 18.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(68.dp)
                                    .graphicsLayer {
                                        scaleX = logoPulse
                                        scaleY = logoPulse
                                    }
                                    .clip(CircleShape)
                                    .background(
                                        Brush.linearGradient(
                                            listOf(colors.accentFill, colors.bloomGlow)
                                        )
                                    )
                                    .border(2.dp, colors.surfaceCard, CircleShape),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.AutoAwesome,
                                    contentDescription = null,
                                    tint = colors.onAccent,
                                    modifier = Modifier.size(34.dp)
                                )
                            }
                            Text(
                                text = "PRO MOD SKIN",
                                style = MaterialTheme.typography.titleLarge,
                                color = colors.textPrimary,
                                fontWeight = FontWeight.ExtraBold
                            )
                            AnimatedPulseBadge(
                                text = "Phiên bản 1.5.0",
                                containerColor = colors.accentFill.copy(alpha = 0.22f),
                                contentColor = colors.accentText
                            )
                        }
                    }
                }
            }

            // Chung: Dark / Light Theme Switcher ONLY
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(24.dp))
                        .background(colors.surfaceCard)
                        .border(1.dp, colors.surfaceBorder, RoundedCornerShape(24.dp))
                        .padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = "Chung",
                        style = MaterialTheme.typography.titleMedium,
                        color = colors.textPrimary
                    )

                    SettingToggleRow(
                        icon = if (preferences.isDarkTheme) Icons.Rounded.DarkMode else Icons.Rounded.LightMode,
                        title = "Giao diện tối (Đen / Sáng)",
                        subtitle = if (preferences.isDarkTheme) {
                            "Đang bật giao diện Đen"
                        } else {
                            "Đang bật giao diện Sáng"
                        },
                        checked = preferences.isDarkTheme,
                        onCheckedChange = onToggleDarkTheme,
                        testTag = "toggle_dark_theme"
                    )
                }
            }

            // Profile & Ring Status Card + Edit Profile Modal trigger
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
                        text = "Tài khoản & Hồ sơ",
                        style = MaterialTheme.typography.titleMedium,
                        color = colors.textPrimary
                    )

                    // Profile Hero Banner with dot grid
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(22.dp))
                            .background(colors.surfaceElevated)
                            .border(1.dp, colors.surfaceBorder, RoundedCornerShape(22.dp))
                    ) {
                        HeroMosaicBackground(
                            modifier = Modifier.matchParentSize(),
                            tileColor = if (colors.isDark) Color.White else colors.accentText,
                            fadeColor = colors.surfaceElevated
                        )
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(18.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(64.dp)
                                    .clip(CircleShape)
                                    .background(colors.accentFill),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = resolvedDisplayName.trim().firstOrNull()?.uppercase() ?: "P",
                                    style = MaterialTheme.typography.headlineSmall,
                                    color = colors.onAccent,
                                    fontWeight = FontWeight.ExtraBold
                                )
                            }
                            Text(
                                text = resolvedDisplayName,
                                style = MaterialTheme.typography.titleMedium,
                                color = colors.textPrimary,
                                fontWeight = FontWeight.Bold
                            )
                            if (localAccount != null) {
                                Text(
                                    text = localAccount.usernameOrEmail,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.textSecondary
                                )
                            } else if (currentUser?.email?.isNotBlank() == true) {
                                Text(
                                    text = currentUser.email.orEmpty(),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.textSecondary
                                )
                            }
                            Text(
                                text = resolvedBio,
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.textMuted,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    // Stats / Status Card with circular accent ring
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(22.dp))
                            .background(colors.surfaceElevated)
                            .border(1.dp, colors.surfaceBorder, RoundedCornerShape(22.dp))
                    ) {
                        HeroMosaicBackground(
                            modifier = Modifier.matchParentSize(),
                            tileColor = if (colors.isDark) Color.White else colors.accentText,
                            fadeColor = colors.surfaceElevated
                        )
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        text = "Trạng thái hồ sơ",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = colors.textSecondary
                                    )
                                    PulsingStatusBeacon(
                                        color = if (localAccount != null || currentUser != null) colors.success else colors.accentFill,
                                        active = localAccount != null || currentUser != null,
                                        size = 7.dp
                                    )
                                }
                                Text(
                                    text = when {
                                        localAccount != null && currentUser != null -> "Tài khoản + Cloud Sync"
                                        localAccount != null -> "Đã đăng nhập tài khoản"
                                        currentUser != null -> "Đã đồng bộ Google"
                                        else -> "Chế độ khách"
                                    },
                                    style = MaterialTheme.typography.titleMedium,
                                    color = colors.textPrimary,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "$downloadedPackCount gói đã tải • ${preferences.executionMethod.shortBadge}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.textSecondary
                                )
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(50))
                                        .background(colors.accentFill.copy(alpha = 0.2f))
                                        .padding(horizontal = 10.dp, vertical = 4.dp)
                                ) {
                                    Text(
                                        text = if (currentUser != null) "Cloud Sync" else if (localAccount != null) "Thành viên" else "Miễn phí",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = colors.accentText,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }

                            Box(
                                modifier = Modifier.size(72.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                val targetSweepFraction = ((downloadedPackCount.coerceAtMost(5) + 1) / 6f)
                                val animatedSweepFraction by animateFloatAsState(
                                    targetValue = targetSweepFraction,
                                    animationSpec = tween(durationMillis = 820, easing = FastOutSlowInEasing),
                                    label = "profile_ring_sweep"
                                )
                                Canvas(modifier = Modifier.matchParentSize()) {
                                    val strokeW = 5.dp.toPx()
                                    val radius = (size.minDimension / 2f) - 4.dp.toPx()
                                    val center = Offset(size.width / 2f, size.height / 2f)
                                    drawCircle(
                                        color = colors.surfaceBorder,
                                        radius = radius,
                                        style = Stroke(width = strokeW)
                                    )
                                    drawArc(
                                        brush = Brush.sweepGradient(
                                            colors = listOf(colors.bloomCore, colors.bloomGlow, colors.accentFill),
                                            center = center
                                        ),
                                        startAngle = -90f,
                                        sweepAngle = 360f * animatedSweepFraction,
                                        useCenter = false,
                                        topLeft = Offset(center.x - radius, center.y - radius),
                                        size = Size(radius * 2f, radius * 2f),
                                        style = Stroke(width = strokeW, cap = StrokeCap.Round)
                                    )
                                }
                                Box(
                                    modifier = Modifier
                                        .size(44.dp)
                                        .clip(CircleShape)
                                        .background(colors.accentFill),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Person,
                                        contentDescription = null,
                                        tint = colors.onAccent,
                                        modifier = Modifier.size(22.dp)
                                    )
                                }
                            }
                        }
                    }

                    // Edit Profile Button Row
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .minimumInteractiveComponentSize()
                            .clip(RoundedCornerShape(18.dp))
                            .background(colors.surfaceElevated)
                            .bouncyClickable(pressedScale = 0.975f) { showEditProfileDialog = true }
                            .padding(horizontal = 14.dp, vertical = 12.dp)
                            .testTag("edit_profile_button"),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(colors.success.copy(alpha = 0.16f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Edit,
                                contentDescription = null,
                                tint = colors.success,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        Text(
                            text = "Chỉnh sửa hồ sơ",
                            style = MaterialTheme.typography.titleMedium,
                            color = colors.textPrimary,
                            modifier = Modifier.weight(1f)
                        )
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                            contentDescription = null,
                            tint = colors.textMuted,
                            modifier = Modifier.size(18.dp)
                        )
                    }

                    // Đăng ký / Đăng nhập tài khoản riêng (Hoạt động ổn định trên mọi APK chia sẻ)
                    if (localAccount == null) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(50))
                                .background(colors.surfaceElevated)
                                .border(1.dp, colors.surfaceBorder, RoundedCornerShape(50))
                                .padding(4.dp),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .minimumInteractiveComponentSize()
                                    .height(40.dp)
                                    .clip(RoundedCornerShape(50))
                                    .background(if (!isRegisterMode) colors.accentFill else Color.Transparent)
                                    .bouncyClickable(pressedScale = 0.94f) {
                                        isRegisterMode = false
                                        onClearAuthError()
                                    }
                                    .testTag("auth_mode_login"),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = stringResource(R.string.auth_login),
                                    style = MaterialTheme.typography.labelLarge,
                                    color = if (!isRegisterMode) colors.onAccent else colors.textSecondary,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .minimumInteractiveComponentSize()
                                    .height(40.dp)
                                    .clip(RoundedCornerShape(50))
                                    .background(if (isRegisterMode) colors.accentFill else Color.Transparent)
                                    .bouncyClickable(pressedScale = 0.94f) {
                                        isRegisterMode = true
                                        onClearAuthError()
                                    }
                                    .testTag("auth_mode_register"),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = stringResource(R.string.auth_register),
                                    style = MaterialTheme.typography.labelLarge,
                                    color = if (isRegisterMode) colors.onAccent else colors.textSecondary,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }

                        OutlinedTextField(
                            value = usernameInput,
                            onValueChange = {
                                usernameInput = it
                                if (authError != null) onClearAuthError()
                            },
                            label = { Text("Tên đăng nhập hoặc Email") },
                            leadingIcon = {
                                Icon(imageVector = Icons.Rounded.Person, contentDescription = null)
                            },
                            singleLine = true,
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("auth_username_input")
                        )

                        AnimatedVisibility(
                            visible = isRegisterMode,
                            enter = expandVertically() + fadeIn(),
                            exit = shrinkVertically() + fadeOut()
                        ) {
                            OutlinedTextField(
                                value = displayNameInput,
                                onValueChange = { displayNameInput = it },
                                label = { Text("Tên hiển thị (tuỳ chọn)") },
                                leadingIcon = {
                                    Icon(imageVector = Icons.AutoMirrored.Rounded.Subject, contentDescription = null)
                                },
                                singleLine = true,
                                shape = RoundedCornerShape(16.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("auth_display_name_input")
                            )
                        }

                        OutlinedTextField(
                            value = passwordInput,
                            onValueChange = {
                                passwordInput = it
                                if (authError != null) onClearAuthError()
                            },
                            label = { Text("Mật khẩu (ít nhất 6 ký tự)") },
                            leadingIcon = {
                                Icon(imageVector = Icons.Rounded.Lock, contentDescription = null)
                            },
                            trailingIcon = {
                                IconButton(
                                    onClick = { showPassword = !showPassword },
                                    modifier = Modifier.minimumInteractiveComponentSize()
                                ) {
                                    Icon(
                                        imageVector = if (showPassword) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                        contentDescription = if (showPassword) "Ẩn mật khẩu" else "Hiện mật khẩu"
                                    )
                                }
                            },
                            visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
                            singleLine = true,
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("auth_password_input")
                        )

                        if (authError != null) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(colors.error.copy(alpha = 0.14f))
                                    .padding(12.dp)
                            ) {
                                Text(
                                    text = authError,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.error
                                )
                            }
                        }

                        Button(
                            onClick = {
                                if (isRegisterMode) {
                                    onRegisterLocal(usernameInput, displayNameInput, passwordInput)
                                } else {
                                    onLoginLocal(usernameInput, passwordInput)
                                }
                            },
                            enabled = !authBusy,
                            modifier = Modifier
                                .fillMaxWidth()
                                .minimumInteractiveComponentSize()
                                .height(50.dp)
                                .testTag("auth_submit_button"),
                            shape = RoundedCornerShape(50),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = colors.accentFill,
                                contentColor = colors.onAccent
                            )
                        ) {
                            if (authBusy) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(20.dp),
                                    color = colors.onAccent,
                                    strokeWidth = 2.dp
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Đang xử lý...")
                            } else {
                                Text(
                                    text = if (isRegisterMode) "Đăng ký tài khoản" else "Đăng nhập",
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    } else {
                        OutlinedButton(
                            onClick = onLogoutLocal,
                            modifier = Modifier
                                .fillMaxWidth()
                                .minimumInteractiveComponentSize()
                                .height(48.dp)
                                .testTag("local_logout_button"),
                            shape = RoundedCornerShape(50)
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.Logout,
                                contentDescription = null,
                                tint = colors.error,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Đăng xuất (${localAccount.usernameOrEmail})",
                                color = colors.error,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }

                    // Optional Google Cloud Sync (Secondary)
                    if (googleErrorMessage != null) {
                        Text(
                            text = googleErrorMessage!!,
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.error
                        )
                    }

                    if (currentUser == null) {
                        OutlinedButton(
                            onClick = {
                                googleErrorMessage = null
                                isSigningIn = true
                                onGoogleSignInClicked(
                                    context = context,
                                    credentialManager = credentialManager,
                                    scope = scope,
                                    onAuthSuccess = {
                                        isSigningIn = false
                                        googleErrorMessage = null
                                    },
                                    onAuthError = { msg ->
                                        isSigningIn = false
                                        googleErrorMessage = msg
                                    },
                                    onAuthCancelled = { cancelMsg ->
                                        isSigningIn = false
                                        googleErrorMessage = cancelMsg
                                    }
                                )
                            },
                            enabled = !isSigningIn,
                            modifier = Modifier
                                .fillMaxWidth()
                                .minimumInteractiveComponentSize()
                                .height(46.dp)
                                .testTag("google_sign_in_button"),
                            shape = RoundedCornerShape(50)
                        ) {
                            if (isSigningIn) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(18.dp),
                                    color = GoogleBlue,
                                    strokeWidth = 2.dp
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Đang đồng bộ Google...", color = colors.textPrimary)
                            } else {
                                Icon(
                                    imageVector = Icons.Rounded.Public,
                                    contentDescription = null,
                                    tint = GoogleBlue,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = stringResource(R.string.sign_in_google),
                                    color = colors.textSecondary,
                                    fontWeight = FontWeight.Medium
                                )
                            }
                        }
                    } else {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.CloudDone,
                                    contentDescription = null,
                                    tint = colors.success,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = "Cloud Sync: ${currentUser.email ?: "Google"}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = colors.success,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            TextButton(
                                onClick = { signOut(credentialManager, scope) },
                                modifier = Modifier.testTag("sign_out_button")
                            ) {
                                Text("Ngắt Google", color = colors.error)
                            }
                        }
                    }
                }
            }

            // Execution Mode Settings (SAF / Shizuku / ADB WiFi)
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(24.dp))
                        .background(colors.surfaceCard)
                        .border(1.dp, colors.accentFill.copy(alpha = 0.3f), RoundedCornerShape(24.dp))
                        .padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = "Cài đặt phương thức chạy",
                        style = MaterialTheme.typography.titleMedium,
                        color = colors.textPrimary
                    )
                    Text(
                        text = "Chọn cách truy cập thư mục Android/data để nạp mod và sửa lỗi trực tiếp vào Liên Quân.",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.textSecondary
                    )

                    ExecutionMethod.entries.forEach { method ->
                        val isSelected = preferences.executionMethod == method
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .animateContentSize(spring(dampingRatio = 0.85f, stiffness = Spring.StiffnessMediumLow))
                                .clip(RoundedCornerShape(18.dp))
                                .background(
                                    if (isSelected) colors.accentFill.copy(alpha = 0.12f) else colors.surfaceElevated
                                )
                                .border(
                                    width = if (isSelected) 1.4.dp else 1.dp,
                                    color = if (isSelected) colors.accentText else colors.surfaceBorder,
                                    shape = RoundedCornerShape(18.dp)
                                )
                                .bouncyClickable(pressedScale = 0.978f) { onSelectExecutionMethod(method) }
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
                                    tint = if (isSelected) colors.accentText else colors.textMuted
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = method.title,
                                        style = MaterialTheme.typography.titleMedium,
                                        color = colors.textPrimary
                                    )
                                    Text(
                                        text = method.subtitle,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = colors.textSecondary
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
                                        containerColor = if (hasSafGrant) colors.surfaceCard else colors.accentFill,
                                        contentColor = if (hasSafGrant) colors.success else colors.onAccent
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
                                        "Chưa cài ứng dụng Shizuku trên thiết bị." to colors.error
                                    ShizukuConnectionState.ServiceNotRunning ->
                                        "Đã cài Shizuku (${shizukuStatus.versionName ?: "OK"}), nhưng dịch vụ Shizuku chưa chạy." to colors.error
                                    ShizukuConnectionState.PermissionRequired ->
                                        "Dịch vụ Shizuku đang chạy. Bấm nút bên dưới để cấp quyền & tự mở com.garena.game.kgvn." to colors.accentText
                                    ShizukuConnectionState.Binding ->
                                        "Đang kết nối UserService Shizuku..." to colors.accentText
                                    is ShizukuConnectionState.Connected ->
                                        "Đã kết nối Shizuku (UID ${shizukuConnectionState.uid} • API v${shizukuConnectionState.apiVersion})." to colors.success
                                    is ShizukuConnectionState.Error ->
                                        shizukuConnectionState.message to colors.error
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
                                            colors.surfaceCard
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
                                    if (shizukuConnectionState is ShizukuConnectionState.Binding) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(18.dp),
                                            color = colors.onAccent,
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
                                            runCatching {
                                                context.startActivity(bridge.buildOpenShizukuIntent())
                                            }
                                        }
                                    ) {
                                        Text(
                                            text = if (shizukuStatus.installed) "Mở app Shizuku" else "Tải Shizuku",
                                            color = colors.accentText,
                                            fontWeight = FontWeight.Bold
                                        )
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Icon(
                                            imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                                            contentDescription = null,
                                            tint = colors.accentText,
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
                                        containerColor = colors.accentFill,
                                        contentColor = colors.onAccent
                                    )
                                ) {
                                    if (isProbingAdb) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(18.dp),
                                            color = colors.onAccent,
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
                                        color = if (adbProbeResult.reachable) colors.success else colors.error
                                    )
                                }
                            }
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
                        .background(colors.surfaceCard)
                        .border(1.dp, colors.surfaceBorder, RoundedCornerShape(24.dp))
                        .padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = "Tùy chọn tải xuống",
                        style = MaterialTheme.typography.titleMedium,
                        color = colors.textPrimary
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
                        subtitle = "Hiển thị thông báo trạng thái khi tải chạy ngầm hoàn tất",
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
                        .background(colors.surfaceCard)
                        .border(1.dp, colors.surfaceBorder, RoundedCornerShape(24.dp))
                        .padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = "Thông tin ứng dụng",
                        style = MaterialTheme.typography.titleMedium,
                        color = colors.textPrimary
                    )
                    InfoRow(
                        icon = Icons.Rounded.FolderOpen,
                        label = "Thư mục lưu tệp",
                        value = "Downloads/ProModSkin"
                    )
                    InfoRow(
                        icon = Icons.Rounded.Info,
                        label = "Phiên bản",
                        value = "Pro Mod Skin v1.5.0"
                    )
                }
            }
        }
    }

    if (showEditProfileDialog) {
        EditProfileDialog(
            initialName = resolvedDisplayName,
            initialBio = preferences.customBio,
            onDismiss = { showEditProfileDialog = false },
            onSave = { name, bio ->
                showEditProfileDialog = false
                onSaveProfile(name, bio)
            }
        )
    }
}

@Composable
private fun EditProfileDialog(
    initialName: String,
    initialBio: String,
    onDismiss: () -> Unit,
    onSave: (displayName: String, bio: String) -> Unit
) {
    val colors = ProModTheme.colors
    var nameInput by remember { mutableStateOf(initialName) }
    var bioInput by remember { mutableStateOf(initialBio) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = colors.surfaceCard,
        titleContentColor = colors.textPrimary,
        textContentColor = colors.textSecondary,
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(colors.success.copy(alpha = 0.16f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Edit,
                        contentDescription = null,
                        tint = colors.success,
                        modifier = Modifier.size(18.dp)
                    )
                }
                Column {
                    Text(
                        text = "Chỉnh sửa hồ sơ",
                        style = MaterialTheme.typography.titleMedium,
                        color = colors.textPrimary,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Cập nhật thông tin cá nhân",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.textSecondary
                    )
                }
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = nameInput,
                    onValueChange = { nameInput = it },
                    label = { Text("Tên hiển thị") },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Rounded.Person,
                            contentDescription = null
                        )
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = bioInput,
                    onValueChange = { bioInput = it },
                    label = { Text("Tiểu sử") },
                    placeholder = { Text("Nhập tiểu sử...") },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.Subject,
                            contentDescription = null
                        )
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSave(nameInput.ifBlank { initialName }, bioInput)
                },
                shape = RoundedCornerShape(50),
                colors = ButtonDefaults.buttonColors(
                    containerColor = colors.accentFill,
                    contentColor = colors.onAccent
                ),
                modifier = Modifier.testTag("save_profile_button")
            ) {
                Text("Lưu", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            OutlinedButton(
                onClick = onDismiss,
                shape = RoundedCornerShape(50)
            ) {
                Text("Hủy", color = colors.textPrimary)
            }
        }
    )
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
    val colors = ProModTheme.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(colors.surfaceElevated)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = colors.accentText,
            modifier = Modifier.size(22.dp)
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge,
                color = colors.textPrimary
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = colors.textMuted
            )
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            modifier = Modifier.testTag(testTag),
            colors = SwitchDefaults.colors(
                checkedThumbColor = colors.onAccent,
                checkedTrackColor = colors.accentFill,
                uncheckedThumbColor = colors.textSecondary,
                uncheckedTrackColor = colors.surfaceCard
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
    val colors = ProModTheme.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(colors.surfaceElevated)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = colors.textSecondary,
            modifier = Modifier.size(20.dp)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = colors.textSecondary,
            modifier = Modifier.weight(1f)
        )
        Text(
            text = value,
            style = MaterialTheme.typography.labelLarge,
            color = colors.textPrimary
        )
    }
}
