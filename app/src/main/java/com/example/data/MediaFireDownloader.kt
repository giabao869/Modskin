package com.example.data

import android.annotation.SuppressLint
import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.RenderProcessGoneDetail
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.annotation.RequiresApi
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.io.InputStream
import java.io.OutputStream
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import okhttp3.Call
import okhttp3.Cookie
import okhttp3.CookieJar
import okhttp3.HttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import kotlin.coroutines.resume

sealed interface DownloadState {
    data object Idle : DownloadState
    data class Resolving(
        val packId: String,
        val fileName: String = ""
    ) : DownloadState

    data class Downloading(
        val packId: String,
        val progressPercent: Int,
        val downloadedBytes: Long,
        val totalBytes: Long,
        val fileName: String = "",
        val speedBytesPerSec: Long = 0L
    ) : DownloadState

    data class Completed(
        val packId: String,
        val fileName: String,
        val savedPathLabel: String,
        val contentUri: Uri?
    ) : DownloadState

    data class Error(
        val packId: String,
        val message: String,
        val fallbackUrl: String,
        val needsBrowserVerification: Boolean = false
    ) : DownloadState
}

object DownloadCoordinator {
    @Volatile
    private var instance: MediaFireDownloader? = null

    fun getDownloader(context: Context): MediaFireDownloader {
        return instance ?: synchronized(this) {
            instance ?: MediaFireDownloader(context.applicationContext).also { instance = it }
        }
    }
}

private data class ResolvedMediaFireTarget(
    val directUrl: String?,
    val cookieHeader: String? = null,
    val userAgent: String? = null,
    val refererUrl: String? = null,
    val needsInteractiveCaptcha: Boolean = false
)

private class InMemoryCookieJar : CookieJar {
    private val store = ConcurrentHashMap<String, MutableList<Cookie>>()

    override fun saveFromResponse(url: HttpUrl, cookies: List<Cookie>) {
        if (cookies.isEmpty()) return
        val host = url.host.lowercase()
        val list = store.getOrPut(host) { mutableListOf() }
        synchronized(list) {
            for (c in cookies) {
                list.removeAll { it.name == c.name && it.domain == c.domain && it.path == c.path }
                if (c.expiresAt > System.currentTimeMillis()) {
                    list.add(c)
                }
            }
        }
    }

    override fun loadForRequest(url: HttpUrl): List<Cookie> {
        val now = System.currentTimeMillis()
        val result = mutableListOf<Cookie>()
        for ((_, list) in store) {
            synchronized(list) {
                list.removeAll { it.expiresAt <= now }
                for (c in list) {
                    if (c.matches(url)) {
                        result.add(c)
                    }
                }
            }
        }
        return result
    }
}

class MediaFireDownloader(private val appContext: Context) {

    private val cookieJar = InMemoryCookieJar()

    private val client = OkHttpClient.Builder()
        .cookieJar(cookieJar)
        .connectTimeout(25, TimeUnit.SECONDS)
        .readTimeout(120, TimeUnit.SECONDS)
        .followRedirects(true)
        .followSslRedirects(true)
        .build()

    private val activeCalls = ConcurrentHashMap<String, Call>()
    private val canceledIds = ConcurrentHashMap.newKeySet<String>()

    private val _states = MutableStateFlow<Map<String, DownloadState>>(emptyMap())
    val states: StateFlow<Map<String, DownloadState>> = _states.asStateFlow()

    private val _completedEvents = MutableSharedFlow<DownloadState.Completed>(extraBufferCapacity = 8)
    val completedEvents: SharedFlow<DownloadState.Completed> = _completedEvents.asSharedFlow()

    private fun updatePackState(packId: String, state: DownloadState) {
        _states.update { current -> current + (packId to state) }
    }

    fun clearError(packId: String) {
        _states.update { current ->
            if (current[packId] is DownloadState.Error) current - packId else current
        }
    }

    fun cancelDownload(packId: String) {
        canceledIds.add(packId)
        activeCalls.remove(packId)?.cancel()
        _states.update { current -> current - packId }
    }

    suspend fun downloadPack(pack: SkinPackItem, autoResolveMediaFire: Boolean): Result<DownloadState.Completed> {
        return withContext(Dispatchers.IO) {
            canceledIds.remove(pack.id)
            var pendingUri: Uri? = null
            try {
                val safeName = sanitizeFileName(pack.fileName)
                val mimeType = mimeTypeForFileName(safeName)
                updatePackState(pack.id, DownloadState.Resolving(pack.id, safeName))

                var targetUrl = pack.downloadUrl
                var extraCookie: String? = null
                var extraUa: String = DESKTOP_USER_AGENT
                var refererUrl: String? = null

                if (autoResolveMediaFire && isMediaFirePage(pack.downloadUrl)) {
                    val resolved = resolveMediaFireAutomatically(pack.id, pack.downloadUrl)
                    if (canceledIds.contains(pack.id)) {
                        throw CancellationException("Canceled by user")
                    }
                    if (!resolved.directUrl.isNullOrBlank()) {
                        targetUrl = resolved.directUrl
                        extraCookie = resolved.cookieHeader
                        extraUa = resolved.userAgent?.takeIf { it.isNotBlank() } ?: DESKTOP_USER_AGENT
                        refererUrl = resolved.refererUrl ?: pack.downloadUrl
                    } else {
                        throw CaptchaRequiredException(
                            needsVerification = resolved.needsInteractiveCaptcha,
                            message = if (resolved.needsInteractiveCaptcha) {
                                "MediaFire yêu cầu xác minh CAPTCHA. Bấm \"Xác minh tải\" để vượt 1 bước rồi app tự tải ngầm."
                            } else {
                                "Chưa tách được link tải trực tiếp từ MediaFire. Bấm \"Thử lại\" hoặc xác minh nhanh trong app."
                            }
                        )
                    }
                }

                val reqBuilder = Request.Builder()
                    .url(targetUrl)
                    .header("User-Agent", extraUa)
                    .header("Accept", "*/*")
                if (!extraCookie.isNullOrBlank()) {
                    reqBuilder.header("Cookie", extraCookie)
                }
                if (!refererUrl.isNullOrBlank()) {
                    reqBuilder.header("Referer", refererUrl)
                }

                val call = client.newCall(reqBuilder.build())
                activeCalls[pack.id] = call

                call.execute().use { response ->
                    if (!response.isSuccessful) {
                        throw IllegalStateException("Máy chủ MediaFire trả về mã lỗi ${response.code}.")
                    }
                    val contentType = response.header("Content-Type").orEmpty()
                    if (contentType.contains("text/html", ignoreCase = true)) {
                        throw CaptchaRequiredException(
                            needsVerification = true,
                            message = "Liên kết tải đã hết hạn hoặc trả về trang web. Bấm \"Thử lại\" để lấy link mới."
                        )
                    }

                    val body = response.body ?: throw IllegalStateException("Không nhận được dữ liệu tệp.")
                    val totalBytes = body.contentLength()
                    val rawStream = body.byteStream()
                    val verifiedStream = verifyBinaryPayloadHeader(rawStream)

                    val (outputStream, savedLabel, resultUri) = openDestinationStream(safeName, mimeType)
                    pendingUri = resultUri
                    streamResponseBody(
                        packId = pack.id,
                        fileName = safeName,
                        totalBytes = totalBytes,
                        bodyStream = verifiedStream,
                        outputStream = outputStream
                    )

                    finalizePendingDownload(resultUri)
                    val completed = DownloadState.Completed(
                        packId = pack.id,
                        fileName = safeName,
                        savedPathLabel = savedLabel,
                        contentUri = resultUri
                    )
                    updatePackState(pack.id, completed)
                    _completedEvents.tryEmit(completed)
                    Result.success(completed)
                }
            } catch (ce: CancellationException) {
                cleanupAbortedUri(pendingUri)
                updatePackState(pack.id, DownloadState.Idle)
                Result.failure(ce)
            } catch (e: CaptchaRequiredException) {
                cleanupAbortedUri(pendingUri)
                updatePackState(
                    pack.id,
                    DownloadState.Error(
                        packId = pack.id,
                        message = e.message ?: "Không thể lấy link MediaFire.",
                        fallbackUrl = pack.downloadUrl,
                        needsBrowserVerification = e.needsVerification
                    )
                )
                Result.failure(e)
            } catch (e: Exception) {
                cleanupAbortedUri(pendingUri)
                if (canceledIds.contains(pack.id) || e.message?.contains("Canceled", ignoreCase = true) == true) {
                    updatePackState(pack.id, DownloadState.Idle)
                    return@withContext Result.failure(e)
                }
                val msg = e.localizedMessage ?: "Không thể tải tệp về máy."
                updatePackState(
                    pack.id,
                    DownloadState.Error(
                        packId = pack.id,
                        message = msg,
                        fallbackUrl = pack.downloadUrl,
                        needsBrowserVerification = false
                    )
                )
                Result.failure(e)
            } finally {
                canceledIds.remove(pack.id)
                activeCalls.remove(pack.id)
            }
        }
    }

    suspend fun downloadDirectUrlToDownloads(
        packId: String,
        fileName: String,
        directUrl: String,
        fallbackPageUrl: String,
        cookieHeader: String?,
        userAgent: String?
    ): Result<DownloadState.Completed> {
        return withContext(Dispatchers.IO) {
            canceledIds.remove(packId)
            var pendingUri: Uri? = null
            try {
                val safeName = sanitizeFileName(fileName)
                val mime = mimeTypeForFileName(safeName)
                updatePackState(packId, DownloadState.Resolving(packId, safeName))

                val builder = Request.Builder()
                    .url(directUrl)
                    .header("User-Agent", userAgent?.takeIf { it.isNotBlank() } ?: DESKTOP_USER_AGENT)
                    .header("Accept", "*/*")
                    .header("Referer", fallbackPageUrl)
                if (!cookieHeader.isNullOrBlank()) {
                    builder.header("Cookie", cookieHeader)
                }

                val call = client.newCall(builder.build())
                activeCalls[packId] = call

                call.execute().use { response ->
                    if (!response.isSuccessful) {
                        throw IllegalStateException("Máy chủ trả về mã lỗi ${response.code}.")
                    }
                    val contentType = response.header("Content-Type").orEmpty()
                    if (contentType.contains("text/html", ignoreCase = true)) {
                        throw CaptchaRequiredException(
                            needsVerification = true,
                            message = "Liên kết MediaFire yêu cầu xác nhận lại."
                        )
                    }

                    val body = response.body ?: throw IllegalStateException("Không nhận được dữ liệu tệp.")
                    val totalBytes = body.contentLength()
                    val verifiedStream = verifyBinaryPayloadHeader(body.byteStream())

                    val (outputStream, savedLabel, resultUri) = openDestinationStream(safeName, mime)
                    pendingUri = resultUri
                    streamResponseBody(
                        packId = packId,
                        fileName = safeName,
                        totalBytes = totalBytes,
                        bodyStream = verifiedStream,
                        outputStream = outputStream
                    )

                    finalizePendingDownload(resultUri)
                    val completed = DownloadState.Completed(
                        packId = packId,
                        fileName = safeName,
                        savedPathLabel = savedLabel,
                        contentUri = resultUri
                    )
                    updatePackState(packId, completed)
                    _completedEvents.tryEmit(completed)
                    Result.success(completed)
                }
            } catch (ce: CancellationException) {
                cleanupAbortedUri(pendingUri)
                updatePackState(packId, DownloadState.Idle)
                Result.failure(ce)
            } catch (e: Exception) {
                cleanupAbortedUri(pendingUri)
                if (canceledIds.contains(packId) || e.message?.contains("Canceled", ignoreCase = true) == true) {
                    updatePackState(packId, DownloadState.Idle)
                    return@withContext Result.failure(e)
                }
                val msg = e.localizedMessage ?: "Không thể tải $fileName về máy."
                updatePackState(
                    packId,
                    DownloadState.Error(
                        packId = packId,
                        message = msg,
                        fallbackUrl = fallbackPageUrl,
                        needsBrowserVerification = e is CaptchaRequiredException && e.needsVerification
                    )
                )
                Result.failure(e)
            } finally {
                canceledIds.remove(packId)
                activeCalls.remove(packId)
            }
        }
    }

    private fun verifyBinaryPayloadHeader(rawStream: InputStream): InputStream {
        val buffered = rawStream.buffered(64 * 1024)
        val probe = ByteArray(128)
        buffered.mark(132)
        var totalRead = 0
        while (totalRead < probe.size) {
            val n = buffered.read(probe, totalRead, probe.size - totalRead)
            if (n <= 0) break
            totalRead += n
        }
        buffered.reset()

        if (totalRead <= 0) {
            throw IllegalStateException("Tệp tải về rỗng (0 byte).")
        }
        val snippet = String(probe, 0, totalRead, Charsets.UTF_8).trimStart().lowercase()
        if (snippet.startsWith("<!doctype") || snippet.startsWith("<html") || snippet.startsWith("{\"error")) {
            throw CaptchaRequiredException(
                needsVerification = true,
                message = "MediaFire trả về trang HTML thay vì tệp nén. Hãy thử lại hoặc xác minh nhanh."
            )
        }
        return buffered
    }

    private fun streamResponseBody(
        packId: String,
        fileName: String,
        totalBytes: Long,
        bodyStream: InputStream,
        outputStream: OutputStream
    ) {
        var copiedBytes = 0L
        var lastReportedPercent = -1
        var lastReportTimeMs = System.currentTimeMillis()
        var lastReportBytes = 0L

        outputStream.use { out ->
            bodyStream.use { input ->
                val buffer = ByteArray(128 * 1024)
                var bytesRead = input.read(buffer)
                while (bytesRead >= 0) {
                    if (canceledIds.contains(packId)) {
                        throw CancellationException("Canceled by user")
                    }
                    out.write(buffer, 0, bytesRead)
                    copiedBytes += bytesRead
                    val now = System.currentTimeMillis()
                    val elapsedMs = (now - lastReportTimeMs).coerceAtLeast(1L)
                    val percent = if (totalBytes > 0L) {
                        ((copiedBytes * 100L) / totalBytes).toInt().coerceIn(0, 100)
                    } else {
                        -1
                    }

                    if (percent != lastReportedPercent || elapsedMs >= 280L) {
                        val deltaBytes = copiedBytes - lastReportBytes
                        val speed = if (elapsedMs > 0L) (deltaBytes * 1000L) / elapsedMs else 0L
                        lastReportedPercent = percent
                        lastReportTimeMs = now
                        lastReportBytes = copiedBytes
                        updatePackState(
                            packId,
                            DownloadState.Downloading(
                                packId = packId,
                                progressPercent = percent,
                                downloadedBytes = copiedBytes,
                                totalBytes = totalBytes,
                                fileName = fileName,
                                speedBytesPerSec = speed.coerceAtLeast(0L)
                            )
                        )
                    }
                    bytesRead = input.read(buffer)
                }
                out.flush()
            }
        }
    }

    private fun cleanupAbortedUri(uri: Uri?) {
        if (uri == null) return
        if (uri.scheme == "file" && !uri.path.isNullOrBlank()) {
            runCatching { File(uri.path!!).delete() }
        } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            runCatching { appContext.contentResolver.delete(uri, null, null) }
        }
    }

    private fun isMediaFirePage(url: String): Boolean {
        return url.contains("mediafire.com/file/", ignoreCase = true) ||
            url.contains("mediafire.com/?", ignoreCase = true) ||
            url.contains("mediafire.com/download/", ignoreCase = true)
    }

    private suspend fun resolveMediaFireAutomatically(
        packId: String,
        pageUrl: String
    ): ResolvedMediaFireTarget {
        // Phase 1: Fast OkHttp HTML + Base64 data-scrambled-url extraction (Desktop + Mobile UAs)
        val userAgents = listOf(DESKTOP_USER_AGENT, MOBILE_USER_AGENT)
        for (ua in userAgents) {
            if (canceledIds.contains(packId)) return ResolvedMediaFireTarget(null)
            val found = runCatching { resolveMediaFireViaHttp(pageUrl, ua) }.getOrNull()
            if (!found.isNullOrBlank()) {
                return ResolvedMediaFireTarget(
                    directUrl = found,
                    userAgent = ua,
                    refererUrl = pageUrl
                )
            }
        }

        // Phase 2: Silent Headless WebView auto-clicker & extractor (no user interaction required)
        if (canceledIds.contains(packId)) return ResolvedMediaFireTarget(null)
        return resolveMediaFireViaHeadlessWebView(packId, pageUrl)
    }

    private fun resolveMediaFireViaHttp(pageUrl: String, userAgent: String): String? {
        val request = Request.Builder()
            .url(pageUrl)
            .header("User-Agent", userAgent)
            .header("Accept", "text/html,application/xhtml+xml,application/xml;q=0.9,*/*;q=0.8")
            .header("Accept-Language", "vi-VN,vi;q=0.9,en-US;q=0.8,en;q=0.7")
            .header("Upgrade-Insecure-Requests", "1")
            .build()

        client.newCall(request).execute().use { response ->
            val finalUrl = response.request.url.toString()
            if (isDirectMediaFireCdnUrl(finalUrl)) {
                return finalUrl
            }
            if (!response.isSuccessful) return null
            val contentType = response.header("Content-Type").orEmpty()
            if (!contentType.contains("text/html", ignoreCase = true) &&
                !contentType.contains("application/xhtml", ignoreCase = true) &&
                contentType.isNotBlank()
            ) {
                return finalUrl
            }
            val html = response.body?.string().orEmpty()
            return extractMediaFireDirectLinkFromHtml(html)
        }
    }

    @SuppressLint("SetJavaScriptEnabled")
    private suspend fun resolveMediaFireViaHeadlessWebView(
        packId: String,
        pageUrl: String
    ): ResolvedMediaFireTarget = withTimeoutOrNull(18_000L) {
        withContext(Dispatchers.Main) {
            suspendCancellableCoroutine { cont ->
                var activeWebView: WebView? = null
                val finished = AtomicBoolean(false)

                fun complete(result: ResolvedMediaFireTarget) {
                    if (!finished.compareAndSet(false, true)) return
                    val wv = activeWebView
                    activeWebView = null
                    destroyWebViewSafely(wv)
                    if (cont.isActive) cont.resume(result)
                }

                try {
                    val webView = WebView(appContext)
                    activeWebView = webView
                    webView.settings.apply {
                        javaScriptEnabled = true
                        domStorageEnabled = true
                        loadsImagesAutomatically = false
                        blockNetworkImage = true
                        setSupportMultipleWindows(false)
                        javaScriptCanOpenWindowsAutomatically = false
                        mediaPlaybackRequiresUserGesture = true
                        allowFileAccess = false
                        allowContentAccess = false
                        cacheMode = WebSettings.LOAD_DEFAULT
                        userAgentString = DESKTOP_USER_AGENT
                    }
                    CookieManager.getInstance().setAcceptCookie(true)
                    CookieManager.getInstance().setAcceptThirdPartyCookies(webView, true)

                    fun emitFound(url: String, ua: String?) {
                        val cookie = runCatching { CookieManager.getInstance().getCookie(url) }.getOrNull()
                        complete(
                            ResolvedMediaFireTarget(
                                directUrl = url,
                                cookieHeader = cookie,
                                userAgent = ua ?: DESKTOP_USER_AGENT,
                                refererUrl = pageUrl,
                                needsInteractiveCaptcha = false
                            )
                        )
                    }

                    webView.setDownloadListener { url, userAgent, _, _, _ ->
                        if (url.isNotBlank() && url.startsWith("http")) {
                            emitFound(url, userAgent)
                        }
                    }

                    webView.webViewClient = object : WebViewClient() {
                        override fun shouldInterceptRequest(
                            view: WebView?,
                            request: WebResourceRequest?
                        ): WebResourceResponse? {
                            val host = request?.url?.host?.lowercase().orEmpty()
                            if (isBlockedAdHost(host)) {
                                return WebResourceResponse(
                                    "text/plain",
                                    "utf-8",
                                    ByteArrayInputStream(ByteArray(0))
                                )
                            }
                            return super.shouldInterceptRequest(view, request)
                        }

                        override fun shouldOverrideUrlLoading(
                            view: WebView?,
                            request: WebResourceRequest?
                        ): Boolean {
                            val target = request?.url?.toString().orEmpty()
                            if (target.isBlank()) return false
                            val scheme = request?.url?.scheme?.lowercase().orEmpty()
                            if (scheme != "http" && scheme != "https") return true
                            if (isDirectMediaFireCdnUrl(target)) {
                                emitFound(target, view?.settings?.userAgentString)
                                return true
                            }
                            val host = request?.url?.host?.lowercase().orEmpty()
                            if (request?.isForMainFrame == true &&
                                !host.endsWith("mediafire.com") &&
                                !host.endsWith("cloudflare.com")
                            ) {
                                return true
                            }
                            return false
                        }

                        override fun onPageFinished(view: WebView?, url: String?) {
                            if (finished.get() || canceledIds.contains(packId)) return
                            val probeJs = """
                                (function() {
                                    try {
                                        var btn = document.querySelector('#downloadButton, a.input.popsok, a[aria-label="Download file"]');
                                        if (btn) {
                                            var scr = btn.getAttribute('data-scrambled-url');
                                            if (scr && scr.length > 8) {
                                                try {
                                                    var decoded = atob(scr);
                                                    if (decoded && decoded.indexOf('http') === 0) return 'URL:' + decoded;
                                                } catch(e) {}
                                            }
                                            var href = btn.getAttribute('href') || btn.href || '';
                                            if (href.indexOf('http') === 0 && href.indexOf('download') !== -1) {
                                                return 'URL:' + href;
                                            }
                                            btn.click();
                                            return 'CLICKED';
                                        }
                                        var html = document.documentElement ? document.documentElement.innerHTML : '';
                                        var m = html.match(/https:\/\/download[0-9]*\.mediafire\.com\/[^"'\\\s<>]+/i);
                                        if (m && m[0]) return 'URL:' + m[0];
                                        if (document.querySelector('#challenge-form, .cf-turnstile, iframe[src*="hcaptcha"], iframe[src*="recaptcha"]')) {
                                            return 'CAPTCHA';
                                        }
                                        return 'WAIT';
                                    } catch (err) {
                                        return 'ERR:' + err;
                                    }
                                })();
                            """.trimIndent()

                            kotlinx.coroutines.CoroutineScope(Dispatchers.Main).launch {
                                repeat(6) { attempt ->
                                    if (finished.get() || canceledIds.contains(packId)) return@launch
                                    val vw = activeWebView ?: return@launch
                                    vw.evaluateJavascript(probeJs) { raw ->
                                        val clean = raw?.trim()?.trim('"')
                                            ?.replace("\\u003C", "<")
                                            ?.replace("\\/", "/")
                                            .orEmpty()
                                        when {
                                            clean.startsWith("URL:") -> {
                                                val foundUrl = clean.removePrefix("URL:").replace("&amp;", "&")
                                                if (foundUrl.startsWith("http")) {
                                                    emitFound(foundUrl, vw.settings.userAgentString)
                                                }
                                            }
                                            clean == "CAPTCHA" && attempt >= 2 -> {
                                                complete(ResolvedMediaFireTarget(null, needsInteractiveCaptcha = true))
                                            }
                                        }
                                    }
                                    delay(900L)
                                }
                            }
                        }

                        @RequiresApi(Build.VERSION_CODES.O)
                        override fun onRenderProcessGone(
                            view: WebView?,
                            detail: RenderProcessGoneDetail?
                        ): Boolean {
                            complete(ResolvedMediaFireTarget(null, needsInteractiveCaptcha = false))
                            return true
                        }
                    }

                    cont.invokeOnCancellation {
                        val wv = activeWebView
                        activeWebView = null
                        if (wv != null) {
                            wv.post { destroyWebViewSafely(wv) }
                        }
                    }

                    webView.loadUrl(pageUrl)
                } catch (_: Throwable) {
                    complete(ResolvedMediaFireTarget(null, needsInteractiveCaptcha = false))
                }
            }
        }
    } ?: ResolvedMediaFireTarget(null, needsInteractiveCaptcha = false)

    private fun destroyWebViewSafely(webView: WebView?) {
        if (webView == null) return
        runCatching { webView.stopLoading() }
        runCatching { webView.setDownloadListener(null) }
        runCatching { webView.webViewClient = WebViewClient() }
        runCatching { webView.loadUrl("about:blank") }
        runCatching { webView.clearHistory() }
        runCatching { webView.removeAllViews() }
        runCatching { (webView.parent as? ViewGroup)?.removeView(webView) }
        runCatching { webView.destroy() }
    }

    private fun isBlockedAdHost(host: String): Boolean {
        if (host.isEmpty()) return false
        return host.contains("doubleclick") ||
            host.contains("googlesyndication") ||
            host.contains("googleadservices") ||
            host.contains("adservice") ||
            host.contains("popads") ||
            host.contains("facebook.net") ||
            host.contains("scorecardresearch") ||
            host.contains("pubmatic") ||
            host.contains("adnxs") ||
            host.contains("rubiconproject") ||
            host.contains("criteo")
    }

    private data class DestinationTarget(
        val outputStream: OutputStream,
        val label: String,
        val uri: Uri?
    )

    private fun openDestinationStream(
        fileName: String,
        mimeType: String = "application/zip"
    ): DestinationTarget {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val resolver = appContext.contentResolver
            // Remove older copies of the exact same filename inside Downloads/ProModSkin owned by this app
            runCatching {
                val selection = "${MediaStore.Downloads.DISPLAY_NAME} = ? AND ${MediaStore.Downloads.RELATIVE_PATH} LIKE ?"
                val args = arrayOf(fileName, "%ProModSkin%")
                resolver.query(
                    MediaStore.Downloads.EXTERNAL_CONTENT_URI,
                    arrayOf(MediaStore.Downloads._ID),
                    selection,
                    args,
                    null
                )?.use { cursor ->
                    while (cursor.moveToNext()) {
                        val id = cursor.getLong(0)
                        val oldUri = Uri.withAppendedPath(MediaStore.Downloads.EXTERNAL_CONTENT_URI, id.toString())
                        runCatching { resolver.delete(oldUri, null, null) }
                    }
                }
            }

            val values = ContentValues().apply {
                put(MediaStore.Downloads.DISPLAY_NAME, fileName)
                put(MediaStore.Downloads.MIME_TYPE, mimeType)
                put(
                    MediaStore.Downloads.RELATIVE_PATH,
                    "${Environment.DIRECTORY_DOWNLOADS}/ProModSkin"
                )
                put(MediaStore.Downloads.IS_PENDING, 1)
            }
            val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
                ?: throw IllegalStateException("Không thể tạo tệp trong thư mục Downloads.")
            val stream = resolver.openOutputStream(uri)
                ?: throw IllegalStateException("Không thể ghi vào thư mục Downloads.")
            return DestinationTarget(
                outputStream = stream,
                label = "Downloads/ProModSkin/$fileName",
                uri = uri
            )
        } else {
            val baseDir = appContext.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS)
                ?: appContext.filesDir
            val targetDir = File(baseDir, "ProModSkin").apply { mkdirs() }
            val outFile = File(targetDir, fileName)
            if (outFile.exists()) {
                outFile.delete()
            }
            return DestinationTarget(
                outputStream = FileOutputStream(outFile),
                label = outFile.absolutePath,
                uri = Uri.fromFile(outFile)
            )
        }
    }

    private fun finalizePendingDownload(uri: Uri?) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && uri != null && uri.scheme == "content") {
            val values = ContentValues().apply {
                put(MediaStore.Downloads.IS_PENDING, 0)
            }
            appContext.contentResolver.update(uri, values, null, null)
        }
    }

    private fun mimeTypeForFileName(safeName: String): String = when {
        safeName.endsWith(".tar", ignoreCase = true) -> "application/x-tar"
        safeName.endsWith(".tar.gz", ignoreCase = true) ||
            safeName.endsWith(".tgz", ignoreCase = true) -> "application/gzip"
        else -> "application/zip"
    }

    private fun sanitizeFileName(name: String): String {
        val cleaned = name.replace(Regex("[\\\\/:*?\"<>|]"), "_").trim()
        return cleaned.ifBlank { "mod_skin_pack.zip" }
    }

    private class CaptchaRequiredException(
        val needsVerification: Boolean,
        message: String
    ) : IllegalStateException(message)

    companion object {
        const val DESKTOP_USER_AGENT =
            "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/128.0.0.0 Safari/537.36"
        const val MOBILE_USER_AGENT =
            "Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/128.0.0.0 Mobile Safari/537.36"

        fun isDirectMediaFireCdnUrl(url: String): Boolean {
            val lower = url.lowercase()
            return (lower.startsWith("http://") || lower.startsWith("https://")) &&
                lower.contains(".mediafire.com/") &&
                (lower.contains("://download") || lower.contains("/download")) &&
                !lower.contains("mediafire.com/file/") &&
                !lower.contains("mediafire.com/download/")
        }

        fun extractMediaFireDirectLinkFromHtml(html: String): String? {
            if (html.isBlank()) return null

            // 1. Base64-obfuscated data-scrambled-url attribute (modern MediaFire primary link)
            val scrambledPattern = Regex(
                """data-scrambled-url=["']([A-Za-z0-9+/=_-]+)["']""",
                RegexOption.IGNORE_CASE
            )
            for (match in scrambledPattern.findAll(html)) {
                val b64 = match.groupValues.getOrNull(1).orEmpty()
                val decoded = decodeBase64UrlSafely(b64)
                if (decoded != null && (decoded.startsWith("https://") || decoded.startsWith("http://"))) {
                    return decoded.replace("&amp;", "&")
                }
            }

            // 2. Direct href patterns on #downloadButton or CDN links
            val directPatterns = listOf(
                Regex("""aria-label=["']Download file["'][^>]*href=["'](https?://[^"']+)["']""", RegexOption.IGNORE_CASE),
                Regex("""id=["']downloadButton["'][^>]*href=["'](https?://[^"']+)["']""", RegexOption.IGNORE_CASE),
                Regex("""href=["'](https?://[^"']+)["'][^>]*id=["']downloadButton["']""", RegexOption.IGNORE_CASE),
                Regex("""href=["'](https?://download[0-9]*\.mediafire\.com/[^"']+)["']""", RegexOption.IGNORE_CASE),
                Regex("""(https?://download[0-9]*\.mediafire\.com/[^\s"'<>\\]+)""", RegexOption.IGNORE_CASE)
            )
            for (pattern in directPatterns) {
                for (match in pattern.findAll(html)) {
                    val candidate = match.groupValues.getOrNull(1)?.trim().orEmpty()
                    if (candidate.startsWith("http", ignoreCase = true) &&
                        !candidate.equals("#") &&
                        !candidate.startsWith("javascript:", ignoreCase = true) &&
                        candidate.contains("mediafire", ignoreCase = true) &&
                        !candidate.contains("mediafire.com/file/", ignoreCase = true)
                    ) {
                        return candidate.replace("&amp;", "&")
                    }
                }
            }

            // 3. Escaped JS/JSON CDN URLs: https:\/\/downloadXXXX.mediafire.com\/...
            val escapedPattern = Regex(
                """(https?:\\/\\/download[0-9]*\.mediafire\.com\\/[^\s"'<>]+)""",
                RegexOption.IGNORE_CASE
            )
            val escapedMatch = escapedPattern.find(html)?.groupValues?.getOrNull(1)
            if (!escapedMatch.isNullOrBlank()) {
                return escapedMatch
                    .replace("\\/", "/")
                    .replace("\\u0026", "&")
                    .replace("&amp;", "&")
            }

            return null
        }

        private fun decodeBase64UrlSafely(encoded: String): String? {
            val trimmed = encoded.trim()
            if (trimmed.length < 8) return null
            return runCatching {
                val out = ByteArrayOutputStream(trimmed.length)
                var buffer = 0
                var bits = 0
                for (ch in trimmed) {
                    val v = when (ch) {
                        in 'A'..'Z' -> ch.code - 'A'.code
                        in 'a'..'z' -> ch.code - 'a'.code + 26
                        in '0'..'9' -> ch.code - '0'.code + 52
                        '+', '-' -> 62
                        '/', '_' -> 63
                        '=' -> break
                        else -> if (ch.isWhitespace()) continue else return null
                    }
                    buffer = (buffer shl 6) or v
                    bits += 6
                    if (bits >= 8) {
                        bits -= 8
                        out.write((buffer shr bits) and 0xFF)
                    }
                }
                String(out.toByteArray(), Charsets.UTF_8).trim()
            }.getOrNull()
        }
    }
}
