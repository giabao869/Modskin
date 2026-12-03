package com.example.ui.components

import android.annotation.SuppressLint
import android.content.Intent
import android.net.Uri
import android.webkit.CookieManager
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CloudDownload
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.DownloadState
import com.example.data.ExecutionMethod
import com.example.data.LqEnvironmentBridge
import com.example.ui.theme.ProModTheme

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ModTarAutoProSheet(
    localModTarFound: Boolean,
    downloadState: DownloadState,
    executionMethod: ExecutionMethod,
    targetDirLabel: String,
    bridgeBusy: Boolean,
    onDismiss: () -> Unit,
    onDirectDownloadResolved: (directUrl: String, cookie: String?, userAgent: String?) -> Unit,
    onCancelDownload: () -> Unit,
    onModTarFilePicked: (Uri) -> Unit,
    onApplyModTarNow: () -> Unit
) {
    val colors = ProModTheme.colors
    val context = LocalContext.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var showWebViewResolver by remember { mutableStateOf(false) }

    val filePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            try {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            } catch (_: SecurityException) {
                // Persistable permission may not be offered by every provider
            }
            onModTarFilePicked(uri)
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = colors.surfaceCard,
        contentColor = colors.textPrimary
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(colors.accentFill.copy(alpha = 0.18f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.AutoFixHigh,
                        contentDescription = null,
                        tint = colors.accentText
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "FIX AUTO PRO • mod.tar",
                        style = MaterialTheme.typography.titleLarge,
                        color = colors.textPrimary,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Gói sửa lỗi & dữ liệu chuẩn Liên Quân (~2.33 GB)",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.textSecondary
                    )
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(colors.surfaceElevated)
                    .border(1.dp, colors.surfaceBorder, RoundedCornerShape(16.dp))
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = "Phương thức: ${executionMethod.shortBadge} • Đích: $targetDirLabel",
                    style = MaterialTheme.typography.labelLarge,
                    color = colors.accentText
                )
                Text(
                    text = if (localModTarFound) {
                        "Đã tìm thấy mod.tar sẵn sàng trên máy. Bấm nút bên dưới để giải nén & nạp thẳng vào Liên Quân."
                    } else {
                        "Tải chạy ngầm qua dịch vụ nền (hỗ trợ thu nhỏ màn hình hoặc tắt màn hình) hoặc chọn tệp mod.tar đã tải sẵn."
                    },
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

                is DownloadState.Error -> {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(colors.error.copy(alpha = 0.14f))
                            .padding(12.dp)
                    ) {
                        Text(
                            text = downloadState.message,
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.error
                        )
                    }
                }

                is DownloadState.Completed, DownloadState.Idle -> Unit
            }

            if (localModTarFound) {
                Button(
                    onClick = onApplyModTarNow,
                    enabled = !bridgeBusy,
                    modifier = Modifier
                        .fillMaxWidth()
                        .minimumInteractiveComponentSize()
                        .height(50.dp)
                        .testTag("fix_auto_pro_apply_button"),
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
                        Text("Đang giải nén mod.tar...")
                    } else {
                        Icon(
                            imageVector = Icons.Rounded.CheckCircle,
                            contentDescription = null,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Giải nén & Nạp FIX AUTO PRO", fontWeight = FontWeight.Bold)
                    }
                }
            } else {
                Button(
                    onClick = { showWebViewResolver = true },
                    enabled = downloadState !is DownloadState.Downloading && downloadState !is DownloadState.Resolving,
                    modifier = Modifier
                        .fillMaxWidth()
                        .minimumInteractiveComponentSize()
                        .height(50.dp)
                        .testTag("fix_auto_pro_webview_download_button"),
                    shape = RoundedCornerShape(50),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = colors.accentFill,
                        contentColor = colors.onAccent
                    )
                ) {
                    Icon(
                        imageVector = Icons.Rounded.CloudDownload,
                        contentDescription = null,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Tải ngầm mod.tar (MediaFire)", fontWeight = FontWeight.Bold)
                }
            }

            OutlinedButton(
                onClick = { filePickerLauncher.launch(arrayOf("*/*")) },
                enabled = !bridgeBusy,
                modifier = Modifier
                    .fillMaxWidth()
                    .minimumInteractiveComponentSize()
                    .height(48.dp)
                    .testTag("fix_auto_pro_pick_file_button"),
                shape = RoundedCornerShape(50)
            ) {
                Icon(
                    imageVector = Icons.Rounded.FolderOpen,
                    contentDescription = null,
                    tint = colors.textPrimary,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = if (localModTarFound) "Chọn tệp mod.tar khác" else "Chọn tệp mod.tar đã tải sẵn",
                    color = colors.textPrimary
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                TextButton(
                    onClick = {
                        val intent = Intent(
                            Intent.ACTION_VIEW,
                            Uri.parse(LqEnvironmentBridge.MOD_TAR_MEDIAFIRE_URL)
                        )
                        context.startActivity(intent)
                    }
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                        contentDescription = null,
                        tint = colors.textSecondary,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Mở bằng Chrome", color = colors.textSecondary)
                }

                TextButton(onClick = onDismiss) {
                    Text(
                        text = if (downloadState is DownloadState.Downloading) "Thu nhỏ" else "Đóng",
                        color = colors.textMuted
                    )
                }
            }
        }
    }

    if (showWebViewResolver) {
        MediaFireWebResolverDialog(
            pageUrl = LqEnvironmentBridge.MOD_TAR_MEDIAFIRE_URL,
            onDismiss = { showWebViewResolver = false },
            onDownloadUrlCaptured = { directUrl, cookie, userAgent ->
                showWebViewResolver = false
                onDirectDownloadResolved(directUrl, cookie, userAgent)
            }
        )
    }
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
private fun MediaFireWebResolverDialog(
    pageUrl: String,
    onDismiss: () -> Unit,
    onDownloadUrlCaptured: (directUrl: String, cookie: String?, userAgent: String?) -> Unit
) {
    val colors = ProModTheme.colors
    var captured by remember { mutableStateOf(false) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxSize()
                .padding(12.dp),
            shape = RoundedCornerShape(24.dp),
            color = colors.canvasMid
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(colors.surfaceCard)
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Language,
                            contentDescription = null,
                            tint = colors.accentText
                        )
                        Column {
                            Text(
                                text = "Tải mod.tar từ MediaFire",
                                style = MaterialTheme.typography.titleMedium,
                                color = colors.textPrimary
                            )
                            Text(
                                text = "Nhấn Download trên trang để app tự bắt link & chạy ngầm",
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.textSecondary
                            )
                        }
                    }
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.minimumInteractiveComponentSize()
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Đóng",
                            tint = colors.textPrimary
                        )
                    }
                }

                AndroidView(
                    modifier = Modifier.fillMaxSize(),
                    factory = { ctx ->
                        WebView(ctx).apply {
                            settings.javaScriptEnabled = true
                            settings.domStorageEnabled = true
                            settings.useWideViewPort = true
                            settings.loadWithOverviewMode = true
                            CookieManager.getInstance().setAcceptCookie(true)
                            CookieManager.getInstance().setAcceptThirdPartyCookies(this, true)

                            webViewClient = object : WebViewClient() {
                                override fun shouldOverrideUrlLoading(
                                    view: WebView?,
                                    request: WebResourceRequest?
                                ): Boolean {
                                    val target = request?.url?.toString().orEmpty()
                                    if (!captured && target.contains("download", ignoreCase = true) &&
                                        target.contains("mediafire.com", ignoreCase = true)
                                    ) {
                                        captured = true
                                        val cookie = CookieManager.getInstance().getCookie(target)
                                        onDownloadUrlCaptured(target, cookie, settings.userAgentString)
                                        return true
                                    }
                                    return false
                                }
                            }

                            setDownloadListener { url, userAgent, _, _, _ ->
                                if (!captured && url.isNotBlank()) {
                                    captured = true
                                    val cookie = CookieManager.getInstance().getCookie(url)
                                    onDownloadUrlCaptured(url, cookie, userAgent)
                                }
                            }

                            loadUrl(pageUrl)
                        }
                    }
                )
            }
        }
    }
}
