package com.example.ui.screens

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.HelpOutline
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.HealthAndSafety
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.SportsEsports
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.AiChatMessage
import com.example.data.ExecutionMethod
import com.example.data.GamePackageStatus
import com.example.ui.components.AnimatedThreeDotsWave
import com.example.ui.components.PulsingStatusBeacon
import com.example.ui.components.StaggeredEntrance
import com.example.ui.components.bouncyClickable
import com.example.ui.components.shimmerBorder
import com.example.ui.theme.ProModTheme

@Composable
fun AiAssistantScreen(
    messages: List<AiChatMessage>,
    isBusy: Boolean,
    errorMessage: String?,
    isApiKeyConfigured: Boolean,
    gameStatus: GamePackageStatus,
    executionMethod: ExecutionMethod,
    localFix0ZipAvailable: Boolean,
    localResourcesZipAvailable: Boolean,
    onAskPrompt: (String) -> Unit,
    onRunSystemCheck: () -> Unit,
    onDiagnoseError: () -> Unit,
    onBeginnerGuide: () -> Unit,
    onClearChat: () -> Unit,
    onTriggerFix0Zip: () -> Unit,
    onTriggerFixResources: () -> Unit,
    onOpenFixLqTab: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = ProModTheme.colors
    var inputText by rememberSaveable { mutableStateOf("") }
    val listState = rememberLazyListState()

    LaunchedEffect(messages.size, isBusy) {
        if (messages.isNotEmpty()) {
            listState.animateScrollToItem(messages.size - 1)
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .imePadding(),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 640.dp)
                .padding(horizontal = 16.dp)
        ) {
            // Header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 10.dp, bottom = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(
                                Brush.linearGradient(listOf(colors.accentFill, colors.bloomGlow))
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AutoAwesome,
                            contentDescription = null,
                            tint = colors.onAccent,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    Column {
                        Text(
                            text = "Trợ lý AI • Groq 120B",
                            style = MaterialTheme.typography.titleLarge,
                            color = colors.textPrimary,
                            fontWeight = FontWeight.Bold
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            PulsingStatusBeacon(
                                color = if (isApiKeyConfigured) colors.success else colors.error,
                                active = isApiKeyConfigured,
                                size = 7.dp
                            )
                            Text(
                                text = if (isApiKeyConfigured) {
                                    "openai/gpt-oss-120b • Sẵn sàng"
                                } else {
                                    "Cần đặt GROQ_API_KEY trong Secrets"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = if (isApiKeyConfigured) colors.success else colors.error,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                if (messages.isNotEmpty()) {
                    IconButton(
                        onClick = onClearChat,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clip(CircleShape)
                            .background(colors.surfaceCard)
                            .border(1.dp, colors.surfaceBorder, CircleShape)
                            .testTag("ai_clear_chat_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.DeleteSweep,
                            contentDescription = "Xóa hội thoại AI",
                            tint = colors.textSecondary
                        )
                    }
                }
            }

            // Primary 3 Quick Modes: Kiểm tra, Sửa lỗi, Hướng dẫn người mới
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                AiActionPill(
                    icon = Icons.Rounded.HealthAndSafety,
                    label = "Kiểm tra máy",
                    enabled = !isBusy,
                    onClick = onRunSystemCheck,
                    testTag = "ai_quick_check_button"
                )
                AiActionPill(
                    icon = Icons.Rounded.Build,
                    label = "Sửa lỗi ngay",
                    enabled = !isBusy,
                    onClick = onDiagnoseError,
                    testTag = "ai_quick_fix_button"
                )
                AiActionPill(
                    icon = Icons.Rounded.School,
                    label = "Hướng dẫn người mới",
                    enabled = !isBusy,
                    onClick = onBeginnerGuide,
                    testTag = "ai_quick_guide_button"
                )
            }

            Spacer(modifier = Modifier.height(8.dp))

            // 1-Tap Environment Fix Shortcuts
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ShortcutFixTag(
                    icon = Icons.Rounded.Build,
                    label = if (localFix0ZipAvailable) "Cài 0.zip (Sẵn)" else "Fix Update (0.zip)",
                    onClick = onTriggerFix0Zip
                )
                ShortcutFixTag(
                    icon = Icons.Rounded.AutoFixHigh,
                    label = if (localResourcesZipAvailable) "Cài Resources.zip (Sẵn)" else "Fix Skin (Resources.zip)",
                    onClick = onTriggerFixResources
                )
                ShortcutFixTag(
                    icon = Icons.Rounded.SportsEsports,
                    label = "Mở Fix LQ (${executionMethod.shortBadge})",
                    onClick = onOpenFixLqTab
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Messages or Welcome Overview
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentPadding = PaddingValues(vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (messages.isEmpty()) {
                    item {
                        StaggeredEntrance(index = 0) {
                            AiWelcomeCard(
                                gameStatus = gameStatus,
                                executionMethod = executionMethod,
                                localFix0ZipAvailable = localFix0ZipAvailable,
                                localResourcesZipAvailable = localResourcesZipAvailable,
                                onRunSystemCheck = onRunSystemCheck,
                                onDiagnoseError = onDiagnoseError,
                                onBeginnerGuide = onBeginnerGuide
                            )
                        }
                    }
                } else {
                    items(messages, key = { it.id }) { msg ->
                        StaggeredEntrance(index = 0) {
                            AiMessageBubble(message = msg)
                        }
                    }
                }

                if (isBusy) {
                    item {
                        AiThinkingBloomBubble()
                    }
                }

                if (!errorMessage.isNullOrBlank()) {
                    item {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(18.dp))
                                .background(colors.error.copy(alpha = 0.14f))
                                .border(1.dp, colors.error.copy(alpha = 0.4f), RoundedCornerShape(18.dp))
                                .padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.ErrorOutline,
                                contentDescription = null,
                                tint = colors.error
                            )
                            Text(
                                text = errorMessage,
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.textPrimary
                            )
                        }
                    }
                }
            }

            // Bottom Input Bar cleanly clearing FloatingPillBottomBar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 6.dp, bottom = 104.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = inputText,
                    onValueChange = { inputText = it },
                    placeholder = {
                        Text(
                            text = "Hỏi AI lỗi skin, cách dùng Shizuku, 0.zip...",
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(28.dp),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                    keyboardActions = KeyboardActions(
                        onSend = {
                            if (inputText.isNotBlank() && !isBusy) {
                                onAskPrompt(inputText)
                                inputText = ""
                            }
                        }
                    ),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = colors.accentText,
                        unfocusedBorderColor = colors.surfaceBorder,
                        focusedContainerColor = colors.surfaceCard,
                        unfocusedContainerColor = colors.surfaceCard,
                        focusedTextColor = colors.textPrimary,
                        unfocusedTextColor = colors.textPrimary
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("ai_prompt_input")
                )

                IconButton(
                    onClick = {
                        if (inputText.isNotBlank() && !isBusy) {
                            onAskPrompt(inputText)
                            inputText = ""
                        }
                    },
                    enabled = inputText.isNotBlank() && !isBusy,
                    modifier = Modifier
                        .size(50.dp)
                        .minimumInteractiveComponentSize()
                        .clip(CircleShape)
                        .background(
                            if (inputText.isNotBlank() && !isBusy) colors.accentFill
                            else colors.surfaceCard
                        )
                        .testTag("ai_send_button")
                ) {
                    if (isBusy) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(20.dp),
                            color = colors.accentText,
                            strokeWidth = 2.dp
                        )
                    } else {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.Send,
                            contentDescription = "Gửi câu hỏi tới Groq 120B",
                            tint = if (inputText.isNotBlank()) colors.onAccent else colors.textMuted
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun AiActionPill(
    icon: ImageVector,
    label: String,
    enabled: Boolean,
    onClick: () -> Unit,
    testTag: String
) {
    val colors = ProModTheme.colors
    Row(
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(50))
            .background(colors.accentFill)
            .bouncyClickable(enabled = enabled, pressedScale = 0.94f, onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 10.dp)
            .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = colors.onAccent,
            modifier = Modifier.size(16.dp)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            color = colors.onAccent,
            fontWeight = FontWeight.Bold
        )
    }
}

@Composable
private fun ShortcutFixTag(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit
) {
    val colors = ProModTheme.colors
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(colors.surfaceCard)
            .border(1.dp, colors.surfaceBorder, RoundedCornerShape(50))
            .bouncyClickable(pressedScale = 0.95f, onClick = onClick)
            .padding(horizontal = 11.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = colors.accentText,
            modifier = Modifier.size(14.dp)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = colors.textPrimary
        )
    }
}

@Composable
private fun AiWelcomeCard(
    gameStatus: GamePackageStatus,
    executionMethod: ExecutionMethod,
    localFix0ZipAvailable: Boolean,
    localResourcesZipAvailable: Boolean,
    onRunSystemCheck: () -> Unit,
    onDiagnoseError: () -> Unit,
    onBeginnerGuide: () -> Unit
) {
    val colors = ProModTheme.colors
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
            text = "Trợ lý AI Groq 120B có thể giúp gì?",
            style = MaterialTheme.typography.titleMedium,
            color = colors.textPrimary,
            fontWeight = FontWeight.Bold
        )
        Text(
            text = "AI đọc trực tiếp trạng thái Liên Quân (${gameStatus.packageName ?: "com.garena.game.kgvn"}), phương thức ${executionMethod.shortBadge}, và các tệp vá lỗi để hỗ trợ bạn:",
            style = MaterialTheme.typography.bodySmall,
            color = colors.textSecondary
        )

        WelcomeBulletRow(
            icon = Icons.Rounded.CheckCircle,
            tint = colors.success,
            title = "1. Kiểm tra cấu hình máy",
            subtitle = "Kiểm tra Shizuku / ADB WiFi / SAF, gói 0.zip (${if (localFix0ZipAvailable) "đã tải" else "chưa tải"}) & Resources.zip (${if (localResourcesZipAvailable) "đã tải" else "chưa tải"}).",
            onClick = onRunSystemCheck
        )
        WelcomeBulletRow(
            icon = Icons.Rounded.Build,
            tint = colors.accentText,
            title = "2. Sửa lỗi Update & Mod Skin",
            subtitle = "Phân tích lỗi mạng 20%, lỗi mất hiệu ứng, hoặc lỗi giải nén và đề xuất đúng gói cần cài.",
            onClick = onDiagnoseError
        )
        WelcomeBulletRow(
            icon = Icons.AutoMirrored.Rounded.HelpOutline,
            tint = colors.bloomGlow,
            title = "3. Hướng dẫn người mới từng bước",
            subtitle = "Chỉ dẫn chi tiết cho người mới từ lúc kết nối quyền cho đến tự động cài skin vào game.",
            onClick = onBeginnerGuide
        )
    }
}

@Composable
private fun WelcomeBulletRow(
    icon: ImageVector,
    tint: Color,
    title: String,
    subtitle: String,
    onClick: () -> Unit
) {
    val colors = ProModTheme.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(colors.surfaceElevated)
            .bouncyClickable(pressedScale = 0.975f, onClick = onClick)
            .padding(12.dp),
        verticalAlignment = Alignment.Top,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = tint,
            modifier = Modifier
                .padding(top = 2.dp)
                .size(18.dp)
        )
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelLarge,
                color = colors.textPrimary,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = colors.textSecondary
            )
        }
    }
}

@Composable
private fun AiMessageBubble(message: AiChatMessage) {
    val colors = ProModTheme.colors
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = if (message.isUser) Arrangement.End else Arrangement.Start
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 520.dp)
                .clip(
                    RoundedCornerShape(
                        topStart = 20.dp,
                        topEnd = 20.dp,
                        bottomStart = if (message.isUser) 20.dp else 6.dp,
                        bottomEnd = if (message.isUser) 6.dp else 20.dp
                    )
                )
                .background(if (message.isUser) colors.accentFill else colors.surfaceCard)
                .border(
                    width = if (message.isUser) 0.dp else 1.dp,
                    color = if (message.isUser) Color.Transparent else colors.surfaceBorder,
                    shape = RoundedCornerShape(
                        topStart = 20.dp,
                        topEnd = 20.dp,
                        bottomStart = if (message.isUser) 20.dp else 6.dp,
                        bottomEnd = if (message.isUser) 6.dp else 20.dp
                    )
                )
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            if (!message.isUser) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.AutoAwesome,
                        contentDescription = null,
                        tint = colors.accentText,
                        modifier = Modifier.size(14.dp)
                    )
                    Text(
                        text = "Groq 120B • ${message.timestampLabel}",
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.accentText,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
            Text(
                text = message.content,
                style = MaterialTheme.typography.bodyMedium,
                color = if (message.isUser) colors.onAccent else colors.textPrimary
            )
        }
    }
}

@Composable
private fun AiThinkingBloomBubble() {
    val colors = ProModTheme.colors
    val infinite = rememberInfiniteTransition(label = "ai_bloom_think")
    val pulse by infinite.animateFloat(
        initialValue = 0.65f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(
            animation = tween(900, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "ai_think_pulse"
    )

    val glowScale by infinite.animateFloat(
        initialValue = 0.96f,
        targetValue = 1.04f,
        animationSpec = infiniteRepeatable(
            animation = tween(900, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "ai_think_scale"
    )

    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(18.dp))
            .background(colors.surfaceCard)
            .shimmerBorder(
                colors = listOf(
                    colors.surfaceBorder,
                    colors.bloomCore,
                    colors.bloomGlow,
                    colors.surfaceBorder
                ),
                strokeWidth = 1.4.dp,
                cornerRadius = 18.dp,
                durationMillis = 1600
            )
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Icon(
            imageVector = Icons.Rounded.AutoAwesome,
            contentDescription = null,
            tint = colors.bloomCore,
            modifier = Modifier
                .size(16.dp)
                .graphicsLayer {
                    scaleX = glowScale
                    scaleY = glowScale
                    alpha = pulse
                }
        )
        Text(
            text = "Groq 120B đang phân tích",
            style = MaterialTheme.typography.labelMedium,
            color = colors.accentText,
            fontWeight = FontWeight.Bold
        )
        AnimatedThreeDotsWave(color = colors.bloomGlow)
    }
}
