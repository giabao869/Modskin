package com.example.ui.components

import android.annotation.SuppressLint
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.RenderProcessGoneDetail
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.RequiresApi
import androidx.core.net.toUri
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CloudDownload
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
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
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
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
    onStartDirectDownload: () -> Unit,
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
                        text = "Gói khôi phục chuẩn Liên Quân (~2.33 GB)",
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
                        "Đã tìm thấy mod.tar sẵn sàng trên máy. Bấm nút bên dưới để dọn tệp lỗi và nạp thẳng vào Liên Quân."
                    } else {
                        "Bấm 1 chạm để app tự tách link MediaFire và tải ngầm mod.tar (0–100%), xong sẽ tự giải nén vào Liên Quân."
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
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = downloadState.message,
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.error
                        )
                        if (downloadState.needsBrowserVerification) {
                            OutlinedButton(
                                onClick = { showWebViewResolver = true },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .minimumInteractiveComponentSize()
                                    .height(42.dp),
                                shape = RoundedCornerShape(50)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Language,
                                    contentDescription = null,
                                    tint = colors.accentText,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Xác minh WebView (Nếu cần CAPTCHA)", color = colors.accentText)
                            }
                        }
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
                    onClick = onStartDirectDownload,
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
                    Text(
                        text = if (downloadState is DownloadState.Error) {
                            "Thử tải lại mod.tar ngay"
                        } else {
                            "Tải ngầm mod.tar ngay"
                        },
                        fontWeight = FontWeight.Bold
                    )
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
                        runCatching {
                            val intent = Intent(
                                Intent.ACTION_VIEW,
                                LqEnvironmentBridge.MOD_TAR_MEDIAFIRE_URL.toUri()
                            )
                            context.startActivity(intent)
                        }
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
            title = "Tải mod.tar từ MediaFire",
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
fun MediaFireWebResolverDialog(
    pageUrl: String,
    title: String = "Tải tệp từ MediaFire",
    onDismiss: () -> Unit,
    onDownloadUrlCaptured: (directUrl: String, cookie: String?, userAgent: String?) -> Unit
) {
    val colors = ProModTheme.colors
    val context = LocalContext.current
    var captured by remember { mutableStateOf(false) }
    var webViewCrashed by remember { mutableStateOf(false) }
    var reloadKey by remember { mutableIntStateOf(0) }
    var pageProgress by remember { mutableIntStateOf(0) }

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
                                text = title,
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
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("webview_close_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Đóng",
                            tint = colors.textPrimary
                        )
                    }
                }

                if (!webViewCrashed && pageProgress in 1..99) {
                    LinearProgressIndicator(
                        progress = { pageProgress / 100f },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(2.dp),
                        color = colors.accentFill,
                        trackColor = colors.surfaceElevated
                    )
                }

                if (webViewCrashed) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(24.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(20.dp))
                                .background(colors.surfaceCard)
                                .border(1.dp, colors.surfaceBorder, RoundedCornerShape(20.dp))
                                .padding(20.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(52.dp)
                                    .clip(CircleShape)
                                    .background(colors.error.copy(alpha = 0.14f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.ErrorOutline,
                                    contentDescription = null,
                                    tint = colors.error,
                                    modifier = Modifier.size(28.dp)
                                )
                            }
                            Text(
                                text = "Trình duyệt gặp sự cố hiển thị",
                                style = MaterialTheme.typography.titleMedium,
                                color = colors.textPrimary,
                                fontWeight = FontWeight.Bold,
                                textAlign = TextAlign.Center
                            )
                            Text(
                                text = "Trang MediaFire vừa làm tiến trình WebView bị dừng. Bạn có thể tải lại trang trong app hoặc mở trực tiếp bằng Chrome.",
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.textSecondary,
                                textAlign = TextAlign.Center
                            )
                            Button(
                                onClick = {
                                    captured = false
                                    pageProgress = 0
                                    webViewCrashed = false
                                    reloadKey++
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .minimumInteractiveComponentSize()
                                    .height(48.dp)
                                    .testTag("webview_retry_button"),
                                shape = RoundedCornerShape(50),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = colors.accentFill,
                                    contentColor = colors.onAccent
                                )
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Refresh,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Tải lại trong app", fontWeight = FontWeight.Bold)
                            }
                            OutlinedButton(
                                onClick = {
                                    runCatching {
                                        context.startActivity(
                                            Intent(Intent.ACTION_VIEW, pageUrl.toUri())
                                        )
                                    }
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .minimumInteractiveComponentSize()
                                    .height(48.dp)
                                    .testTag("webview_open_chrome_button"),
                                shape = RoundedCornerShape(50)
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                                    contentDescription = null,
                                    tint = colors.textPrimary,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Mở bằng Chrome", color = colors.textPrimary)
                            }
                        }
                    }
                } else {
                    key(reloadKey) {
                        AndroidView(
                            modifier = Modifier.fillMaxSize(),
                            factory = { ctx ->
                                WebView(ctx).apply {
                                    settings.apply {
                                        javaScriptEnabled = true
                                        domStorageEnabled = true
                                        useWideViewPort = true
                                        loadWithOverviewMode = true
                                        setSupportMultipleWindows(false)
                                        javaScriptCanOpenWindowsAutomatically = false
                                        mediaPlaybackRequiresUserGesture = true
                                        allowFileAccess = false
                                        allowContentAccess = false
                                        cacheMode = WebSettings.LOAD_DEFAULT
                                    }
                                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                                        setRendererPriorityPolicy(
                                            WebView.RENDERER_PRIORITY_IMPORTANT,
                                            false
                                        )
                                    }
                                    CookieManager.getInstance().setAcceptCookie(true)
                                    CookieManager.getInstance().setAcceptThirdPartyCookies(this, true)

                                    webChromeClient = object : WebChromeClient() {
                                        override fun onProgressChanged(view: WebView?, newProgress: Int) {
                                            pageProgress = newProgress
                                        }
                                    }

                                    webViewClient = object : WebViewClient() {
                                        override fun shouldOverrideUrlLoading(
                                            view: WebView?,
                                            request: WebResourceRequest?
                                        ): Boolean {
                                            val target = request?.url?.toString().orEmpty()
                                            if (target.isBlank()) return false
                                            val scheme = request?.url?.scheme?.lowercase().orEmpty()
                                            if (scheme != "http" && scheme != "https") {
                                                return true
                                            }
                                            if (!captured && target.contains("download", ignoreCase = true) &&
                                                target.contains("mediafire.com", ignoreCase = true)
                                            ) {
                                                captured = true
                                                val cookie = CookieManager.getInstance().getCookie(target)
                                                val ua = view?.settings?.userAgentString
                                                (view ?: this@apply).post {
                                                    onDownloadUrlCaptured(target, cookie, ua)
                                                }
                                                return true
                                            }
                                            if (request?.isForMainFrame == true && !isAllowedMediaFireHost(request.url?.host)) {
                                                return true
                                            }
                                            return false
                                        }

                                        @RequiresApi(Build.VERSION_CODES.O)
                                        override fun onRenderProcessGone(
                                            view: WebView?,
                                            detail: RenderProcessGoneDetail?
                                        ): Boolean {
                                            if (view != null) {
                                                view.tag = WEBVIEW_DESTROYED_TAG
                                                runCatching { view.stopLoading() }
                                                runCatching { (view.parent as? ViewGroup)?.removeView(view) }
                                                runCatching { view.destroy() }
                                            }
                                            webViewCrashed = true
                                            return true
                                        }
                                    }

                                    setDownloadListener { url, userAgent, _, _, _ ->
                                        if (!captured && url.isNotBlank()) {
                                            captured = true
                                            val cookie = CookieManager.getInstance().getCookie(url)
                                            post {
                                                onDownloadUrlCaptured(url, cookie, userAgent)
                                            }
                                        }
                                    }

                                    loadUrl(pageUrl)
                                }
                            },
                            onRelease = { webView ->
                                if (webView.tag != WEBVIEW_DESTROYED_TAG) {
                                    webView.tag = WEBVIEW_DESTROYED_TAG
                                    runCatching { webView.stopLoading() }
                                    runCatching { webView.setDownloadListener(null) }
                                    runCatching { webView.webViewClient = WebViewClient() }
                                    runCatching { webView.webChromeClient = null }
                                    runCatching { webView.loadUrl("about:blank") }
                                    runCatching { webView.clearHistory() }
                                    runCatching { webView.removeAllViews() }
                                    runCatching { (webView.parent as? ViewGroup)?.removeView(webView) }
                                    runCatching { webView.destroy() }
                                }
                            }
                        )
                    }
                }
            }
        }
    }
}

private const val WEBVIEW_DESTROYED_TAG = "webview_destroyed"

private fun isAllowedMediaFireHost(host: String?): Boolean {
    val normalized = host?.lowercase().orEmpty()
    if (normalized.isEmpty()) return false
    return normalized == "mediafire.com" ||
        normalized.endsWith(".mediafire.com") ||
        normalized.endsWith(".cloudflare.com") ||
        normalized == "cloudflare.com" ||
        normalized.endsWith(".hcaptcha.com") ||
        normalized == "hcaptcha.com" ||
        normalized.endsWith(".recaptcha.net") ||
        normalized.endsWith(".gstatic.com") ||
        normalized.endsWith(".googleapis.com")
}
