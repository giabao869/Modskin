package com.example.ui.components

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CloudDownload
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.FolderZip
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import com.example.R
import com.example.data.DownloadState
import com.example.data.ModCategoryKey
import com.example.data.SkinPackItem
import com.example.ui.theme.ProModTheme

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DownloadConfirmBottomSheet(
    pack: SkinPackItem,
    downloadState: DownloadState,
    alreadyDownloadedOnDevice: Boolean = false,
    onDismiss: () -> Unit,
    onConfirmDownload: () -> Unit,
    onInstallNow: () -> Unit = {},
    onCancelDownload: () -> Unit,
    onDirectDownloadResolved: ((String, String?, String?) -> Unit)? = null
) {
    val colors = ProModTheme.colors
    val context = LocalContext.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var showWebViewResolver by remember { mutableStateOf(false) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = colors.surfaceCard,
        contentColor = colors.textPrimary,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(colors.accentFill.copy(alpha = 0.18f)),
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
                        text = if (alreadyDownloadedOnDevice && downloadState !is DownloadState.Downloading) {
                            "Đã có sẵn trên máy"
                        } else {
                            stringResource(R.string.confirm_download_title)
                        },
                        style = MaterialTheme.typography.titleLarge,
                        color = colors.textPrimary
                    )
                    Text(
                        text = "${pack.category.title} • ${pack.versionTag}",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.textSecondary
                    )
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .background(colors.surfaceElevated)
                    .border(1.dp, colors.surfaceBorder, RoundedCornerShape(18.dp))
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = pack.fileName,
                    style = MaterialTheme.typography.titleMedium,
                    color = colors.textPrimary,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = pack.heroName,
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.accentText
                )
                Text(
                    text = "Nguồn: ${pack.displayUrl}",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.textMuted,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "Lưu tại: Downloads/ProModSkin/ (Tải xong tự động nạp vào Liên Quân)",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.textSecondary
                )
            }

            when (downloadState) {
                is DownloadState.Resolving, is DownloadState.Downloading -> {
                    BloomDownloadProgressCard(
                        downloadState = downloadState,
                        onCancel = onCancelDownload
                    )
                }

                is DownloadState.Completed -> {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(colors.success.copy(alpha = 0.14f))
                            .padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.CheckCircle,
                            contentDescription = null,
                            tint = colors.success
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Tải xuống hoàn tất 100%!",
                                style = MaterialTheme.typography.labelLarge,
                                color = colors.success
                            )
                            Text(
                                text = downloadState.savedPathLabel,
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.textSecondary
                            )
                        }
                    }
                }

                is DownloadState.Error -> {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(colors.error.copy(alpha = 0.14f))
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.ErrorOutline,
                                contentDescription = null,
                                tint = colors.error
                            )
                            Text(
                                text = if (downloadState.needsBrowserVerification) {
                                    "MediaFire yêu cầu xác minh nhanh"
                                } else {
                                    "Tải xuống gặp gián đoạn"
                                },
                                style = MaterialTheme.typography.labelLarge,
                                color = colors.error
                            )
                        }
                        Text(
                            text = downloadState.message,
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.textSecondary
                        )
                        if (onDirectDownloadResolved != null) {
                            OutlinedButton(
                                onClick = { showWebViewResolver = true },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .minimumInteractiveComponentSize()
                                    .height(44.dp),
                                shape = RoundedCornerShape(50)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Language,
                                    contentDescription = null,
                                    tint = colors.accentText,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "Mở xác minh WebView",
                                    color = colors.accentText,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }

                DownloadState.Idle -> {
                    if (alreadyDownloadedOnDevice) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(colors.success.copy(alpha = 0.14f))
                                .padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.CheckCircle,
                                contentDescription = null,
                                tint = colors.success
                            )
                            Text(
                                text = "Tệp đã có sẵn trong máy — không cần tải lại, bấm Cài ngay vào Liên Quân.",
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.textPrimary
                            )
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                OutlinedButton(
                    onClick = {
                        if (alreadyDownloadedOnDevice &&
                            downloadState !is DownloadState.Downloading &&
                            downloadState !is DownloadState.Resolving
                        ) {
                            onConfirmDownload()
                        } else {
                            onDismiss()
                        }
                    },
                    modifier = Modifier
                        .weight(1f)
                        .minimumInteractiveComponentSize()
                        .height(50.dp)
                        .testTag("download_cancel_button"),
                    shape = RoundedCornerShape(50)
                ) {
                    Text(
                        text = when {
                            alreadyDownloadedOnDevice &&
                                downloadState !is DownloadState.Downloading &&
                                downloadState !is DownloadState.Resolving -> "Tải lại"
                            downloadState is DownloadState.Completed ||
                                downloadState is DownloadState.Downloading -> "Thu nhỏ"
                            else -> stringResource(R.string.cancel)
                        },
                        color = colors.textPrimary
                    )
                }

                when {
                    downloadState is DownloadState.Error -> {
                        Button(
                            onClick = {
                                if (!downloadState.needsBrowserVerification) {
                                    onConfirmDownload()
                                } else if (onDirectDownloadResolved != null) {
                                    showWebViewResolver = true
                                } else {
                                    runCatching {
                                        val intent = Intent(Intent.ACTION_VIEW, downloadState.fallbackUrl.toUri())
                                        context.startActivity(intent)
                                    }
                                }
                            },
                            modifier = Modifier
                                .weight(1.3f)
                                .minimumInteractiveComponentSize()
                                .height(50.dp)
                                .testTag("download_browser_fallback_button"),
                            shape = RoundedCornerShape(50),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = colors.accentFill,
                                contentColor = colors.onAccent
                            )
                        ) {
                            Icon(
                                imageVector = if (downloadState.needsBrowserVerification && onDirectDownloadResolved != null) {
                                    Icons.Rounded.Language
                                } else {
                                    Icons.Rounded.CloudDownload
                                },
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = if (downloadState.needsBrowserVerification && onDirectDownloadResolved != null) {
                                    "Xác minh tải"
                                } else {
                                    "Thử tải lại"
                                },
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }

                    downloadState is DownloadState.Resolving || downloadState is DownloadState.Downloading -> {
                        Button(
                            onClick = onDismiss,
                            modifier = Modifier
                                .weight(1.3f)
                                .minimumInteractiveComponentSize()
                                .height(50.dp),
                            shape = RoundedCornerShape(50),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = colors.accentFill,
                                contentColor = colors.onAccent
                            )
                        ) {
                            Text("Ẩn (Chạy ngầm)", fontWeight = FontWeight.Bold)
                        }
                    }

                    alreadyDownloadedOnDevice -> {
                        Button(
                            onClick = onInstallNow,
                            modifier = Modifier
                                .weight(1.3f)
                                .minimumInteractiveComponentSize()
                                .height(50.dp)
                                .testTag("install_cached_pack_button"),
                            shape = RoundedCornerShape(50),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = colors.accentFill,
                                contentColor = colors.onAccent
                            )
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Bolt,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Cài ngay vào LQ", fontWeight = FontWeight.Bold)
                        }
                    }

                    else -> {
                        Button(
                            onClick = onConfirmDownload,
                            modifier = Modifier
                                .weight(1.3f)
                                .minimumInteractiveComponentSize()
                                .height(50.dp)
                                .testTag("confirm_download_button"),
                            shape = RoundedCornerShape(50),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = colors.accentFill,
                                contentColor = colors.onAccent
                            )
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.CloudDownload,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = stringResource(R.string.confirm_download_cta),
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
        }
    }

    if (showWebViewResolver && onDirectDownloadResolved != null) {
        MediaFireWebResolverDialog(
            pageUrl = pack.downloadUrl,
            title = "Tải ${pack.fileName} từ MediaFire",
            onDismiss = { showWebViewResolver = false },
            onDownloadUrlCaptured = { directUrl, cookie, userAgent ->
                showWebViewResolver = false
                onDirectDownloadResolved(directUrl, cookie, userAgent)
            }
        )
    }
}

@Composable
fun AddCustomModDialog(
    initialCategory: ModCategoryKey,
    onDismiss: () -> Unit,
    onSave: (title: String, fileName: String, downloadUrl: String, note: String?) -> Unit
) {
    val colors = ProModTheme.colors
    var title by remember { mutableStateOf("") }
    var fileName by remember { mutableStateOf("") }
    var url by remember { mutableStateOf("") }
    var note by remember { mutableStateOf("") }
    var errorText by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = colors.surfaceCard,
        titleContentColor = colors.textPrimary,
        textContentColor = colors.textSecondary,
        title = {
            Text(
                text = "Thêm gói mod (${initialCategory.title})",
                style = MaterialTheme.typography.titleMedium
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it; errorText = null },
                    label = { Text("Tên skin / gói mod") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = fileName,
                    onValueChange = { fileName = it; errorText = null },
                    label = { Text("Tên tệp (.zip)") },
                    placeholder = { Text("vd: allain_mod.zip") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = url,
                    onValueChange = { url = it; errorText = null },
                    label = { Text("Liên kết tải (MediaFire / URL)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    label = { Text("Ghi chú (tuỳ chọn)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                if (errorText != null) {
                    Text(
                        text = errorText!!,
                        color = colors.error,
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val cleanTitle = title.trim()
                    val cleanUrl = url.trim()
                    val cleanFile = fileName.trim().ifEmpty {
                        "${cleanTitle.replace(" ", "_")}.zip"
                    }
                    when {
                        cleanTitle.isEmpty() -> errorText = "Vui lòng nhập tên gói mod."
                        !cleanUrl.startsWith("http") -> errorText = "Liên kết phải bắt đầu bằng http:// hoặc https://"
                        else -> onSave(cleanTitle, cleanFile, cleanUrl, note.trim().ifEmpty { null })
                    }
                },
                colors = ButtonDefaults.buttonColors(
                    containerColor = colors.accentFill,
                    contentColor = colors.onAccent
                )
            ) {
                Text("Lưu gói mod", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Hủy", color = colors.textSecondary)
            }
        }
    )
}
