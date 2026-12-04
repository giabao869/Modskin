package com.example.shizuku

import android.content.ComponentName
import android.content.Context
import android.content.ServiceConnection
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.IBinder
import com.example.BuildConfig
import com.example.data.BridgeActionResult
import com.example.data.RemoteDirEntry
import java.util.Locale
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import org.json.JSONObject
import rikka.shizuku.Shizuku

sealed interface ShizukuConnectionState {
    data object NotInstalled : ShizukuConnectionState
    data object ServiceNotRunning : ShizukuConnectionState
    data object PermissionRequired : ShizukuConnectionState
    data object Binding : ShizukuConnectionState
    data class Connected(val uid: Int, val apiVersion: Int) : ShizukuConnectionState
    data class Error(val message: String) : ShizukuConnectionState
}

class ShizukuBridgeManager(private val appContext: Context) {

    private val _connectionState = MutableStateFlow<ShizukuConnectionState>(
        ShizukuConnectionState.ServiceNotRunning
    )
    val connectionState: StateFlow<ShizukuConnectionState> = _connectionState.asStateFlow()

    @Volatile
    private var fileService: IShizukuFileService? = null

    @Volatile
    private var pendingBindDeferred: CompletableDeferred<Boolean>? = null

    @Volatile
    private var isDisposed = false

    private val userServiceArgs: Shizuku.UserServiceArgs by lazy {
        Shizuku.UserServiceArgs(
            ComponentName(appContext.packageName, ShizukuFileService::class.java.name)
        )
            .daemon(false)
            .processNameSuffix("shizuku_file_service")
            .debuggable(BuildConfig.DEBUG)
            .version(BuildConfig.VERSION_CODE)
    }

    private val serviceConnection = object : ServiceConnection {
        override fun onServiceConnected(name: ComponentName?, service: IBinder?) {
            val stub = IShizukuFileService.Stub.asInterface(service)
            fileService = stub
            if (stub != null) {
                val uid = runCatching { Shizuku.getUid() }.getOrDefault(-1)
                val ver = runCatching { Shizuku.getVersion() }.getOrDefault(0)
                _connectionState.value = ShizukuConnectionState.Connected(uid = uid, apiVersion = ver)
                pendingBindDeferred?.complete(true)
            } else {
                _connectionState.value = ShizukuConnectionState.Error("Không thể khởi tạo ShizukuFileService.")
                pendingBindDeferred?.complete(false)
            }
            pendingBindDeferred = null
        }

        override fun onServiceDisconnected(name: ComponentName?) {
            fileService = null
            pendingBindDeferred?.complete(false)
            pendingBindDeferred = null
            refreshState(autoBindIfPermitted = false)
        }
    }

    private val binderReceivedListener = Shizuku.OnBinderReceivedListener {
        if (!isDisposed) {
            refreshState(autoBindIfPermitted = true)
        }
    }

    private val binderDeadListener = Shizuku.OnBinderDeadListener {
        fileService = null
        if (!isDisposed) {
            refreshState(autoBindIfPermitted = false)
        }
    }

    private val permissionResultListener =
        Shizuku.OnRequestPermissionResultListener { requestCode, grantResult ->
            if (requestCode == REQUEST_CODE_SHIZUKU && !isDisposed) {
                if (grantResult == PackageManager.PERMISSION_GRANTED) {
                    bindUserService()
                } else {
                    _connectionState.value = ShizukuConnectionState.PermissionRequired
                    pendingBindDeferred?.complete(false)
                    pendingBindDeferred = null
                }
            }
        }

    init {
        Shizuku.addBinderReceivedListenerSticky(binderReceivedListener)
        Shizuku.addBinderDeadListener(binderDeadListener)
        Shizuku.addRequestPermissionResultListener(permissionResultListener)
        refreshState(autoBindIfPermitted = true)
    }

    fun isShizukuAppInstalled(): Boolean {
        val pm = appContext.packageManager
        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.getPackageInfo(SHIZUKU_PACKAGE, PackageManager.PackageInfoFlags.of(0))
            } else {
                @Suppress("DEPRECATION")
                pm.getPackageInfo(SHIZUKU_PACKAGE, 0)
            }
            true
        } catch (_: PackageManager.NameNotFoundException) {
            false
        }
    }

    fun refreshState(autoBindIfPermitted: Boolean = true) {
        if (!isShizukuAppInstalled()) {
            fileService = null
            _connectionState.value = ShizukuConnectionState.NotInstalled
            return
        }
        val alive = runCatching { Shizuku.pingBinder() }.getOrDefault(false)
        if (!alive) {
            fileService = null
            _connectionState.value = ShizukuConnectionState.ServiceNotRunning
            return
        }
        val granted = runCatching {
            Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED
        }.getOrDefault(false)

        if (!granted) {
            fileService = null
            _connectionState.value = ShizukuConnectionState.PermissionRequired
            return
        }

        if (fileService != null) {
            val uid = runCatching { Shizuku.getUid() }.getOrDefault(-1)
            val ver = runCatching { Shizuku.getVersion() }.getOrDefault(0)
            _connectionState.value = ShizukuConnectionState.Connected(uid = uid, apiVersion = ver)
        } else if (autoBindIfPermitted) {
            bindUserService()
        } else {
            _connectionState.value = ShizukuConnectionState.PermissionRequired
        }
    }

    fun requestPermissionOrBind() {
        if (!isShizukuAppInstalled()) {
            _connectionState.value = ShizukuConnectionState.NotInstalled
            return
        }
        val alive = runCatching { Shizuku.pingBinder() }.getOrDefault(false)
        if (!alive) {
            _connectionState.value = ShizukuConnectionState.ServiceNotRunning
            return
        }
        val granted = runCatching {
            Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED
        }.getOrDefault(false)

        if (!granted) {
            try {
                Shizuku.requestPermission(REQUEST_CODE_SHIZUKU)
            } catch (t: Throwable) {
                _connectionState.value = ShizukuConnectionState.Error(
                    t.localizedMessage ?: "Không thể yêu cầu quyền Shizuku."
                )
            }
        } else {
            bindUserService()
        }
    }

    suspend fun bindAndAwait(timeoutMs: Long = 8000L): Boolean {
        if (fileService != null) return true
        val alive = runCatching { Shizuku.pingBinder() }.getOrDefault(false)
        val granted = runCatching {
            Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED
        }.getOrDefault(false)
        if (!alive || !granted) {
            requestPermissionOrBind()
            return false
        }
        val deferred = CompletableDeferred<Boolean>()
        pendingBindDeferred = deferred
        bindUserService()
        return withTimeoutOrNull(timeoutMs) { deferred.await() } ?: (fileService != null)
    }

    private fun bindUserService() {
        if (fileService != null) {
            val uid = runCatching { Shizuku.getUid() }.getOrDefault(-1)
            val ver = runCatching { Shizuku.getVersion() }.getOrDefault(0)
            _connectionState.value = ShizukuConnectionState.Connected(uid = uid, apiVersion = ver)
            pendingBindDeferred?.complete(true)
            pendingBindDeferred = null
            return
        }
        _connectionState.value = ShizukuConnectionState.Binding
        try {
            Shizuku.bindUserService(userServiceArgs, serviceConnection)
        } catch (t: Throwable) {
            _connectionState.value = ShizukuConnectionState.Error(
                t.localizedMessage ?: "Lỗi kết nối UserService Shizuku."
            )
            pendingBindDeferred?.complete(false)
            pendingBindDeferred = null
        }
    }

    suspend fun resolveAutoTargetDirectory(packageName: String): String = withContext(Dispatchers.IO) {
        val service = fileService ?: return@withContext "$ANDROID_DATA_ROOT/$packageName"
        val candidates = listOf(
            "$ANDROID_DATA_ROOT/$packageName",
            ANDROID_DATA_ROOT,
            STORAGE_ROOT
        )
        for (candidate in candidates) {
            val exists = runCatching { service.exists(candidate) }.getOrDefault(false)
            if (exists) return@withContext candidate
        }
        "$ANDROID_DATA_ROOT/$packageName"
    }

    suspend fun listDirectory(path: String): Result<Pair<String, List<RemoteDirEntry>>> =
        withContext(Dispatchers.IO) {
            val service = fileService ?: return@withContext Result.failure(
                IllegalStateException("Shizuku chưa kết nối UserService.")
            )
            try {
                val rawJson = service.listDirectory(path)
                val obj = JSONObject(rawJson)
                if (!obj.optBoolean("ok", false)) {
                    val err = obj.optString("error").ifBlank { "Không thể mở thư mục $path" }
                    return@withContext Result.failure(IllegalStateException(err))
                }
                val resolvedPath = obj.optString("path", path)
                val arr = obj.optJSONArray("entries")
                val items = buildList {
                    if (arr != null) {
                        for (i in 0 until arr.length()) {
                            val item = arr.getJSONObject(i)
                            add(
                                RemoteDirEntry(
                                    name = item.getString("name"),
                                    pathOrUri = item.getString("path"),
                                    isDirectory = item.getBoolean("isDir"),
                                    sizeBytes = item.optLong("size", 0L)
                                )
                            )
                        }
                    }
                }
                Result.success(resolvedPath to items)
            } catch (t: Throwable) {
                Result.failure(t)
            }
        }

    suspend fun extractZip(
        zipFilePath: String,
        destDirPath: String,
        cleanModDirsFirst: Boolean = false
    ): BridgeActionResult = withContext(Dispatchers.IO) {
        val service = fileService ?: return@withContext BridgeActionResult(
            success = false,
            summary = "Shizuku chưa kết nối.",
            logs = listOf("Hãy mở Shizuku, khởi động dịch vụ và cấp quyền cho Pro Mod Skin.")
        )
        try {
            val rawJson = service.extractArchiveFromPathDetailed(zipFilePath, destDirPath, cleanModDirsFirst)
            parseDetailedExtractionJson(
                rawJson = rawJson,
                sourceLabel = zipFilePath,
                destDirPath = destDirPath,
                actionTitle = "Shizuku"
            )
        } catch (t: Throwable) {
            BridgeActionResult(
                success = false,
                summary = t.localizedMessage ?: "Lỗi Shizuku khi giải nén.",
                logs = listOf("Chi tiết: ${t.message}")
            )
        }
    }

    suspend fun extractTarFromUriOrPath(
        tarUri: Uri,
        physicalPath: String?,
        destDirPath: String,
        cleanModDirsFirst: Boolean = true
    ): BridgeActionResult = withContext(Dispatchers.IO) {
        val service = fileService ?: return@withContext BridgeActionResult(
            success = false,
            summary = "Shizuku chưa kết nối để giải nén mod.tar.",
            logs = listOf("Hãy bấm \"Kết nối Shizuku\" trước.")
        )
        try {
            val canReadPhysical = !physicalPath.isNullOrBlank() &&
                runCatching { service.exists(physicalPath) }.getOrDefault(false)

            val rawJson = if (canReadPhysical) {
                service.extractArchiveFromPathDetailed(physicalPath, destDirPath, cleanModDirsFirst)
            } else if (tarUri.scheme == "file" && !tarUri.path.isNullOrBlank()) {
                service.extractArchiveFromPathDetailed(tarUri.path, destDirPath, cleanModDirsFirst)
            } else {
                val pfd = appContext.contentResolver.openFileDescriptor(tarUri, "r")
                    ?: return@withContext BridgeActionResult(
                        success = false,
                        summary = "Không thể mở tệp mod.tar để truyền cho Shizuku.",
                        logs = listOf("URI: $tarUri")
                    )
                pfd.use { descriptor ->
                    service.extractArchiveFromFdDetailed(descriptor, destDirPath, cleanModDirsFirst)
                }
            }

            parseDetailedExtractionJson(
                rawJson = rawJson,
                sourceLabel = physicalPath ?: tarUri.toString(),
                destDirPath = destDirPath,
                actionTitle = "FIX AUTO PRO (Shizuku)"
            )
        } catch (t: Throwable) {
            BridgeActionResult(
                success = false,
                summary = t.localizedMessage ?: "Lỗi Shizuku khi giải nén mod.tar.",
                logs = listOf("Chi tiết: ${t.message}")
            )
        }
    }

    private fun parseDetailedExtractionJson(
        rawJson: String,
        sourceLabel: String,
        destDirPath: String,
        actionTitle: String
    ): BridgeActionResult {
        val obj = JSONObject(rawJson)
        val ok = obj.optBoolean("ok", false)
        val count = obj.optInt("count", 0)
        val bytesWritten = obj.optLong("bytesWritten", 0L)
        val format = obj.optString("format", "ARCHIVE")
        val error = obj.optString("error").trim()
        val arr = obj.optJSONArray("logs")
        val sampleLogs = buildList {
            if (arr != null) {
                for (i in 0 until arr.length()) {
                    add(arr.getString(i))
                }
            }
        }
        val sizeMb = String.format(Locale.US, "%.1f MB", bytesWritten / (1024.0 * 1024.0))
        return if (ok) {
            BridgeActionResult(
                success = true,
                summary = "$actionTitle đã giải nén & nạp $count tệp ($format • $sizeMb) vào $destDirPath.",
                logs = listOf(
                    "Nguồn: $sourceLabel",
                    "Đích: $destDirPath",
                    "Định dạng: $format • Tổng ghi: $sizeMb ($count tệp)"
                ) + sampleLogs
            )
        } else {
            BridgeActionResult(
                success = false,
                summary = error.ifBlank { "Giải nén qua $actionTitle thất bại ($destDirPath)." },
                logs = listOf("Nguồn: $sourceLabel", "Đích: $destDirPath") + sampleLogs
            )
        }
    }

    suspend fun deletePath(targetPath: String): BridgeActionResult = withContext(Dispatchers.IO) {
        val service = fileService ?: return@withContext BridgeActionResult(
            success = false,
            summary = "Shizuku chưa kết nối.",
            logs = emptyList()
        )
        try {
            val ok = service.deletePath(targetPath)
            if (ok) {
                BridgeActionResult(
                    success = true,
                    summary = "Shizuku đã xóa: $targetPath",
                    logs = listOf("Đã xóa vĩnh viễn qua Shizuku: $targetPath")
                )
            } else {
                BridgeActionResult(
                    success = false,
                    summary = "Không thể xóa mục được chọn ($targetPath).",
                    logs = listOf("Mục không tồn tại hoặc là thư mục hệ thống được bảo vệ.")
                )
            }
        } catch (t: Throwable) {
            BridgeActionResult(
                success = false,
                summary = t.localizedMessage ?: "Lỗi xóa mục qua Shizuku.",
                logs = emptyList()
            )
        }
    }

    suspend fun deleteMatchingSubdirs(
        baseDirPath: String,
        targetFolderNames: Set<String>,
        actionLabel: String
    ): BridgeActionResult = withContext(Dispatchers.IO) {
        val service = fileService ?: return@withContext BridgeActionResult(
            success = false,
            summary = "Shizuku chưa kết nối để $actionLabel.",
            logs = listOf("Hãy kết nối Shizuku trước khi thực hiện.")
        )
        try {
            val count = service.deleteMatchingSubdirs(baseDirPath, targetFolderNames.toTypedArray())
            BridgeActionResult(
                success = true,
                summary = if (count > 0) {
                    "Shizuku đã dọn $count thư mục (${targetFolderNames.joinToString(", ")}) trong $baseDirPath."
                } else {
                    "Không tìm thấy thư mục ${targetFolderNames.joinToString(", ")} trong $baseDirPath."
                },
                logs = listOf("Thư mục kiểm tra: $baseDirPath (và thư mục con files/Resources)")
            )
        } catch (t: Throwable) {
            BridgeActionResult(
                success = false,
                summary = t.localizedMessage ?: "Lỗi Shizuku khi $actionLabel.",
                logs = emptyList()
            )
        }
    }

    fun dispose() {
        isDisposed = true
        runCatching { Shizuku.unbindUserService(userServiceArgs, serviceConnection, true) }
        runCatching { Shizuku.removeBinderReceivedListener(binderReceivedListener) }
        runCatching { Shizuku.removeBinderDeadListener(binderDeadListener) }
        runCatching { Shizuku.removeRequestPermissionResultListener(permissionResultListener) }
        fileService = null
    }

    companion object {
        const val SHIZUKU_PACKAGE = "moe.shizuku.privileged.api"
        const val STORAGE_ROOT = "/storage/emulated/0"
        const val ANDROID_DATA_ROOT = "/storage/emulated/0/Android/data"
        private const val REQUEST_CODE_SHIZUKU = 4102
    }
}
