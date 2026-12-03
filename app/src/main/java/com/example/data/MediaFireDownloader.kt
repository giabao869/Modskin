package com.example.data

import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import java.io.File
import java.io.FileOutputStream
import java.io.OutputStream
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.withContext
import okhttp3.Call
import okhttp3.OkHttpClient
import okhttp3.Request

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
        val fallbackUrl: String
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

class MediaFireDownloader(private val appContext: Context) {
    private val client = OkHttpClient.Builder()
        .connectTimeout(25, TimeUnit.SECONDS)
        .readTimeout(90, TimeUnit.SECONDS)
        .followRedirects(true)
        .build()

    private val activeCalls = ConcurrentHashMap<String, Call>()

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
        activeCalls.remove(packId)?.cancel()
        _states.update { current -> current - packId }
    }

    suspend fun downloadPack(pack: SkinPackItem, autoResolveMediaFire: Boolean): Result<DownloadState.Completed> {
        return withContext(Dispatchers.IO) {
            var pendingUri: Uri? = null
            try {
                updatePackState(pack.id, DownloadState.Resolving(pack.id, pack.fileName))

                val targetUrl = if (autoResolveMediaFire && isMediaFirePage(pack.downloadUrl)) {
                    resolveMediaFireDirectLink(pack.downloadUrl)
                        ?: throw IllegalStateException(
                            "MediaFire yêu cầu xác minh trình duyệt. Hãy nhấn \"Mở trình duyệt\" để tải trực tiếp tệp."
                        )
                } else {
                    pack.downloadUrl
                }

                val downloadRequest = Request.Builder()
                    .url(targetUrl)
                    .header("User-Agent", USER_AGENT)
                    .build()

                val call = client.newCall(downloadRequest)
                activeCalls[pack.id] = call

                call.execute().use { response ->
                    if (!response.isSuccessful) {
                        throw IllegalStateException("Máy chủ trả về mã lỗi ${response.code}.")
                    }
                    val contentType = response.header("Content-Type").orEmpty()
                    if (contentType.contains("text/html", ignoreCase = true)) {
                        throw IllegalStateException(
                            "Liên kết trả về trang web thay vì tệp ZIP. Hãy mở bằng trình duyệt để tải."
                        )
                    }

                    val body = response.body ?: throw IllegalStateException("Không nhận được dữ liệu tệp.")
                    val totalBytes = body.contentLength()
                    val safeName = sanitizeFileName(pack.fileName)

                    val (outputStream, savedLabel, resultUri) = openDestinationStream(safeName, "application/zip")
                    pendingUri = resultUri
                    streamResponseBody(
                        packId = pack.id,
                        fileName = safeName,
                        totalBytes = totalBytes,
                        bodyStream = body.byteStream(),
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
            } catch (e: Exception) {
                cleanupAbortedUri(pendingUri)
                if (e.message?.contains("Canceled", ignoreCase = true) == true) {
                    updatePackState(pack.id, DownloadState.Idle)
                    return@withContext Result.failure(e)
                }
                val msg = e.localizedMessage ?: "Không thể tải tệp về máy."
                updatePackState(
                    pack.id,
                    DownloadState.Error(
                        packId = pack.id,
                        message = msg,
                        fallbackUrl = pack.downloadUrl
                    )
                )
                Result.failure(e)
            } finally {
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
            var pendingUri: Uri? = null
            try {
                updatePackState(packId, DownloadState.Resolving(packId, fileName))

                val builder = Request.Builder()
                    .url(directUrl)
                    .header("User-Agent", userAgent?.takeIf { it.isNotBlank() } ?: USER_AGENT)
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
                        throw IllegalStateException(
                            "MediaFire yêu cầu xác nhận lại. Hãy tải trong WebView hoặc trình duyệt."
                        )
                    }

                    val body = response.body ?: throw IllegalStateException("Không nhận được dữ liệu tệp.")
                    val totalBytes = body.contentLength()
                    val safeName = sanitizeFileName(fileName)
                    val mime = if (safeName.endsWith(".tar", ignoreCase = true)) {
                        "application/x-tar"
                    } else {
                        "application/zip"
                    }

                    val (outputStream, savedLabel, resultUri) = openDestinationStream(safeName, mime)
                    pendingUri = resultUri
                    streamResponseBody(
                        packId = packId,
                        fileName = safeName,
                        totalBytes = totalBytes,
                        bodyStream = body.byteStream(),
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
                if (e.message?.contains("Canceled", ignoreCase = true) == true) {
                    updatePackState(packId, DownloadState.Idle)
                    return@withContext Result.failure(e)
                }
                val msg = e.localizedMessage ?: "Không thể tải $fileName về máy."
                updatePackState(
                    packId,
                    DownloadState.Error(
                        packId = packId,
                        message = msg,
                        fallbackUrl = fallbackPageUrl
                    )
                )
                Result.failure(e)
            } finally {
                activeCalls.remove(packId)
            }
        }
    }

    private fun streamResponseBody(
        packId: String,
        fileName: String,
        totalBytes: Long,
        bodyStream: java.io.InputStream,
        outputStream: OutputStream
    ) {
        var copiedBytes = 0L
        var lastReportedPercent = -1
        var lastReportTimeMs = System.currentTimeMillis()
        var lastReportBytes = 0L

        outputStream.use { out ->
            bodyStream.use { input ->
                val buffer = ByteArray(64 * 1024)
                var bytesRead = input.read(buffer)
                while (bytesRead >= 0) {
                    out.write(buffer, 0, bytesRead)
                    copiedBytes += bytesRead
                    val now = System.currentTimeMillis()
                    val elapsedMs = (now - lastReportTimeMs).coerceAtLeast(1L)
                    val percent = if (totalBytes > 0L) {
                        ((copiedBytes * 100L) / totalBytes).toInt().coerceIn(0, 100)
                    } else {
                        -1
                    }

                    if (percent != lastReportedPercent || elapsedMs >= 300L) {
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
            }
        }
    }

    private fun cleanupAbortedUri(uri: Uri?) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && uri != null) {
            runCatching { appContext.contentResolver.delete(uri, null, null) }
        }
    }

    private fun isMediaFirePage(url: String): Boolean {
        return url.contains("mediafire.com/file/", ignoreCase = true) ||
            url.contains("mediafire.com/?", ignoreCase = true)
    }

    private fun resolveMediaFireDirectLink(pageUrl: String): String? {
        val request = Request.Builder()
            .url(pageUrl)
            .header("User-Agent", USER_AGENT)
            .header("Accept", "text/html,application/xhtml+xml,application/xml;q=0.9,*/*;q=0.8")
            .build()

        client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) return null
            val html = response.body?.string().orEmpty()
            val directPatterns = listOf(
                Regex("""aria-label=["']Download file["'][^>]*href=["'](https://download[^"']+)["']""", RegexOption.IGNORE_CASE),
                Regex("""id=["']downloadButton["'][^>]*href=["'](https://download[^"']+)["']""", RegexOption.IGNORE_CASE),
                Regex("""href=["'](https://download[0-9]*\.mediafire\.com/[^"']+)["']""", RegexOption.IGNORE_CASE)
            )
            for (pattern in directPatterns) {
                val match = pattern.find(html)
                val url = match?.groupValues?.getOrNull(1)
                if (!url.isNullOrBlank()) {
                    return url.replace("&amp;", "&")
                }
            }
        }
        return null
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
            return DestinationTarget(
                outputStream = FileOutputStream(outFile),
                label = outFile.absolutePath,
                uri = Uri.fromFile(outFile)
            )
        }
    }

    private fun finalizePendingDownload(uri: Uri?) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && uri != null) {
            val values = ContentValues().apply {
                put(MediaStore.Downloads.IS_PENDING, 0)
            }
            appContext.contentResolver.update(uri, values, null, null)
        }
    }

    private fun sanitizeFileName(name: String): String {
        val cleaned = name.replace(Regex("[\\\\/:*?\"<>|]"), "_").trim()
        return cleaned.ifBlank { "mod_skin_pack.zip" }
    }

    private companion object {
        const val USER_AGENT =
            "Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.0.0 Mobile Safari/537.36"
    }
}
