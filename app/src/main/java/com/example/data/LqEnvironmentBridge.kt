package com.example.data

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.DocumentsContract
import android.provider.MediaStore
import android.provider.Settings
import androidx.core.net.toUri
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.InputStream
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

data class GamePackageStatus(
    val installed: Boolean,
    val packageName: String?,
    val versionName: String?
)

data class ShizukuAppStatus(
    val installed: Boolean,
    val versionName: String?
)

data class AdbProbeResult(
    val reachable: Boolean,
    val message: String,
    val shellIdentity: String? = null
)

data class BridgeActionResult(
    val success: Boolean,
    val summary: String,
    val logs: List<String>
)

class LqEnvironmentBridge(private val appContext: Context) {

    fun detectInstalledGame(): GamePackageStatus {
        val candidates = listOf(
            DEFAULT_LQ_PACKAGE,
            "com.garena.game.kgtw",
            "com.ngame.allstar.eu"
        )
        val pm = appContext.packageManager
        for (pkg in candidates) {
            try {
                val info = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    pm.getPackageInfo(pkg, PackageManager.PackageInfoFlags.of(0))
                } else {
                    @Suppress("DEPRECATION")
                    pm.getPackageInfo(pkg, 0)
                }
                return GamePackageStatus(
                    installed = true,
                    packageName = pkg,
                    versionName = info.versionName ?: "Không rõ phiên bản"
                )
            } catch (_: PackageManager.NameNotFoundException) {
                // Check next region package
            }
        }
        return GamePackageStatus(
            installed = false,
            packageName = null,
            versionName = null
        )
    }

    fun checkShizukuStatus(): ShizukuAppStatus {
        val pm = appContext.packageManager
        return try {
            val info = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.getPackageInfo(SHIZUKU_PACKAGE, PackageManager.PackageInfoFlags.of(0))
            } else {
                @Suppress("DEPRECATION")
                pm.getPackageInfo(SHIZUKU_PACKAGE, 0)
            }
            ShizukuAppStatus(installed = true, versionName = info.versionName ?: "Đã cài")
        } catch (_: PackageManager.NameNotFoundException) {
            ShizukuAppStatus(installed = false, versionName = null)
        }
    }

    fun buildOpenShizukuIntent(): Intent {
        val launch = appContext.packageManager.getLaunchIntentForPackage(SHIZUKU_PACKAGE)
        return launch ?: Intent(
            Intent.ACTION_VIEW,
            "https://shizuku.rikka.app/".toUri()
        )
    }

    fun buildAppDetailsIntent(packageName: String): Intent {
        return Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
            data = Uri.fromParts("package", packageName, null)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
    }

    fun buildSafTreePickerIntent(packageName: String?): Intent {
        val targetPkg = packageName ?: DEFAULT_LQ_PACKAGE
        return Intent(Intent.ACTION_OPEN_DOCUMENT_TREE).apply {
            addFlags(
                Intent.FLAG_GRANT_READ_URI_PERMISSION or
                    Intent.FLAG_GRANT_WRITE_URI_PERMISSION or
                    Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION or
                    Intent.FLAG_GRANT_PREFIX_URI_PERMISSION
            )
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val docId = "primary:Android/data/$targetPkg"
                val initialUri = DocumentsContract.buildDocumentUri(
                    "com.android.externalstorage.documents",
                    docId
                )
                putExtra(DocumentsContract.EXTRA_INITIAL_URI, initialUri)
            }
        }
    }

    fun hasPersistedSafGrant(treeUriString: String?): Boolean {
        if (treeUriString.isNullOrBlank()) return false
        val target = treeUriString.toUri()
        return appContext.contentResolver.persistedUriPermissions.any { perm ->
            perm.uri == target && perm.isReadPermission && perm.isWritePermission
        }
    }

    fun findDownloadedZipForPack(pack: SkinPackItem): Uri? =
        findDownloadedZipForFileName(pack.fileName)

    fun findDownloadedZipForFileName(fileName: String): Uri? {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val projection = arrayOf(
                MediaStore.Downloads._ID,
                MediaStore.Downloads.DISPLAY_NAME,
                MediaStore.Downloads.SIZE
            )
            val selection = "${MediaStore.Downloads.DISPLAY_NAME} = ? AND ${MediaStore.Downloads.IS_PENDING} = 0"
            val args = arrayOf(fileName)
            appContext.contentResolver.query(
                MediaStore.Downloads.EXTERNAL_CONTENT_URI,
                projection,
                selection,
                args,
                "${MediaStore.Downloads.DATE_MODIFIED} DESC"
            )?.use { cursor ->
                while (cursor.moveToNext()) {
                    val id = cursor.getLong(0)
                    val size = if (!cursor.isNull(2)) cursor.getLong(2) else 0L
                    if (size <= 64L) continue
                    val candidate = Uri.withAppendedPath(MediaStore.Downloads.EXTERNAL_CONTENT_URI, id.toString())
                    if (isLikelyValidArchiveUri(candidate)) {
                        return candidate
                    }
                }
            }
        }

        val candidates = listOf(
            File("/storage/emulated/0/${Environment.DIRECTORY_DOWNLOADS}/ProModSkin/$fileName"),
            File("/storage/emulated/0/${Environment.DIRECTORY_DOWNLOADS}/$fileName"),
            File(appContext.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS), "ProModSkin/$fileName")
        )
        for (file in candidates) {
            if (file.exists() && file.length() > 64L) {
                val uri = Uri.fromFile(file)
                if (isLikelyValidArchiveUri(uri)) {
                    return uri
                }
            }
        }
        return null
    }

    fun findLocalModTar(savedModTarUri: String?): Uri? {
        if (!savedModTarUri.isNullOrBlank()) {
            val parsed = savedModTarUri.toUri()
            if (isLikelyValidArchiveUri(parsed)) {
                return parsed
            }
        }
        return findDownloadedZipForFileName(MOD_TAR_FILENAME)
    }

    private fun isLikelyValidArchiveUri(uri: Uri): Boolean {
        return runCatching {
            val stream = if (uri.scheme == "file" && !uri.path.isNullOrBlank()) {
                val f = File(uri.path!!)
                if (!f.exists() || f.length() <= 64L) return false
                FileInputStream(f)
            } else {
                appContext.contentResolver.openInputStream(uri) ?: return false
            }
            stream.use { input ->
                val head = ByteArray(128)
                val n = input.read(head)
                if (n < 32) return false
                val prefix = String(head, 0, n, Charsets.UTF_8).trimStart().lowercase()
                !prefix.startsWith("<!doctype") &&
                    !prefix.startsWith("<html") &&
                    !prefix.startsWith("{\"error")
            }
        }.getOrDefault(false)
    }

    fun resolveDirectPathForShell(uri: Uri): String? {
        if (uri.scheme == "file" && !uri.path.isNullOrBlank()) {
            val f = File(uri.path!!)
            if (f.exists() && f.length() > 64L) return f.absolutePath
        }
        if (uri.authority == "com.android.externalstorage.documents") {
            val docId = runCatching { DocumentsContract.getDocumentId(uri) }.getOrNull()
            if (docId != null && docId.startsWith("primary:")) {
                return "/storage/emulated/0/" + docId.removePrefix("primary:")
            }
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            runCatching {
                appContext.contentResolver.query(
                    uri,
                    arrayOf(MediaStore.MediaColumns.DATA, MediaStore.MediaColumns.DISPLAY_NAME),
                    null,
                    null,
                    null
                )?.use { cursor ->
                    if (cursor.moveToFirst()) {
                        val idx = cursor.getColumnIndex(MediaStore.MediaColumns.DATA)
                        if (idx >= 0) {
                            val p = cursor.getString(idx)
                            if (!p.isNullOrBlank()) return p
                        }
                        val nameIdx = cursor.getColumnIndex(MediaStore.MediaColumns.DISPLAY_NAME)
                        if (nameIdx >= 0) {
                            val displayName = cursor.getString(nameIdx)
                            if (!displayName.isNullOrBlank()) {
                                val expected = File(
                                    "/storage/emulated/0/${Environment.DIRECTORY_DOWNLOADS}/ProModSkin/$displayName"
                                )
                                if (expected.exists() && expected.length() > 64L) {
                                    return expected.absolutePath
                                }
                            }
                        }
                    }
                }
            }
        }
        val proModCopy = File("/storage/emulated/0/${Environment.DIRECTORY_DOWNLOADS}/ProModSkin/$MOD_TAR_FILENAME")
        if (proModCopy.exists() && proModCopy.length() > 64L) return proModCopy.absolutePath
        val downloadsCopy = File("/storage/emulated/0/${Environment.DIRECTORY_DOWNLOADS}/$MOD_TAR_FILENAME")
        if (downloadsCopy.exists() && downloadsCopy.length() > 64L) return downloadsCopy.absolutePath
        return null
    }

    suspend fun extractTarIntoSafTree(
        tarUri: Uri,
        treeUriString: String,
        targetDocUriString: String? = null
    ): BridgeActionResult = extractArchiveIntoSafTree(
        archiveUri = tarUri,
        treeUriString = treeUriString,
        targetDocUriString = targetDocUriString,
        cleanModDirsFirst = true,
        actionLabel = "FIX AUTO PRO (SAF)"
    )

    suspend fun injectZipIntoSafTree(
        zipUri: Uri,
        treeUriString: String,
        targetDocUriString: String? = null,
        cleanModDirsFirst: Boolean = false
    ): BridgeActionResult = extractArchiveIntoSafTree(
        archiveUri = zipUri,
        treeUriString = treeUriString,
        targetDocUriString = targetDocUriString,
        cleanModDirsFirst = cleanModDirsFirst,
        actionLabel = "SAF"
    )

    private suspend fun extractArchiveIntoSafTree(
        archiveUri: Uri,
        treeUriString: String,
        targetDocUriString: String?,
        cleanModDirsFirst: Boolean,
        actionLabel: String
    ): BridgeActionResult = withContext(Dispatchers.IO) {
        val logs = mutableListOf<String>()
        try {
            val treeUri = treeUriString.toUri()
            val baseDocUri = if (targetDocUriString.isNullOrBlank()) {
                val rootDocId = DocumentsContract.getTreeDocumentId(treeUri)
                DocumentsContract.buildDocumentUriUsingTree(treeUri, rootDocId)
            } else {
                targetDocUriString.toUri()
            }
            val baseDescPath = describeSafUri(baseDocUri.toString())

            if (cleanModDirsFirst) {
                val cleanRes = clearSafFolderCacheOrMods(
                    treeUriString = treeUriString,
                    targetFolderNames = setOf("Cache", "Temp", "ShaderCache", "CustomSkin", "Mod")
                )
                if (cleanRes.logs.isNotEmpty()) {
                    logs.addAll(cleanRes.logs.take(4))
                }
            }

            val inputStream: InputStream = when (archiveUri.scheme) {
                "file" -> FileInputStream(File(requireNotNull(archiveUri.path)))
                else -> appContext.contentResolver.openInputStream(archiveUri)
                    ?: throw IllegalStateException("Không thể mở tệp lưu trữ.")
            }

            var fileCount = 0
            val folderCache = mutableMapOf<String, Uri>("" to baseDocUri)
            val childrenCache = mutableMapOf<String, MutableMap<String, Uri>>()

            inputStream.use { rawIn ->
                TarStreamExtractor.iterateArchiveEntries(rawIn) { rawPath, isDir, _, entryStream ->
                    val normalized = TarStreamExtractor.normalizeTargetRelativePath(rawPath, baseDescPath)
                    if (normalized.isEmpty()) return@iterateArchiveEntries
                    if (isDir) {
                        ensureSafDirectoryCached(treeUri, normalized, folderCache, childrenCache)
                    } else if (entryStream != null) {
                        val lastSlash = normalized.lastIndexOf('/')
                        val parentRel = if (lastSlash >= 0) normalized.substring(0, lastSlash) else ""
                        val fileName = if (lastSlash >= 0) normalized.substring(lastSlash + 1) else normalized
                        val parentUri = ensureSafDirectoryCached(treeUri, parentRel, folderCache, childrenCache)

                        val targetFileUri = recreateSafFileForWrite(
                            treeUri = treeUri,
                            parentUri = parentUri,
                            fileName = fileName,
                            childrenCache = childrenCache
                        )

                        appContext.contentResolver.openOutputStream(targetFileUri, "w")?.use { out ->
                            entryStream.copyTo(out, bufferSize = 128 * 1024)
                            out.flush()
                        } ?: throw IllegalStateException("Không thể ghi dữ liệu tệp $fileName qua SAF.")

                        fileCount++
                        if (logs.size < 12) {
                            logs.add("Nạp: $normalized")
                        }
                    }
                }
            }

            BridgeActionResult(
                success = fileCount > 0,
                summary = if (fileCount > 0) {
                    "$actionLabel đã giải nén & nạp $fileCount tệp vào $baseDescPath."
                } else {
                    "Tệp nén không chứa dữ liệu hợp lệ để nạp."
                },
                logs = logs
            )
        } catch (e: Exception) {
            BridgeActionResult(
                success = false,
                summary = e.localizedMessage ?: "Giải nén qua SAF thất bại.",
                logs = logs + "Lỗi: ${e.message}"
            )
        }
    }

    private fun recreateSafFileForWrite(
        treeUri: Uri,
        parentUri: Uri,
        fileName: String,
        childrenCache: MutableMap<String, MutableMap<String, Uri>>
    ): Uri {
        val parentKey = parentUri.toString()
        val siblings = getOrLoadSafChildren(treeUri, parentUri, childrenCache)
        val existing = siblings[fileName]
        if (existing != null) {
            val deleted = runCatching {
                DocumentsContract.deleteDocument(appContext.contentResolver, existing)
            }.getOrDefault(false)
            if (!deleted) {
                // If delete unsupported, reuse existing document directly
                return existing
            }
            siblings.remove(fileName)
        }
        val created = DocumentsContract.createDocument(
            appContext.contentResolver,
            parentUri,
            "application/octet-stream",
            fileName
        ) ?: throw IllegalStateException("Không thể tạo tệp $fileName trong thư mục đích (SAF).")
        childrenCache.getOrPut(parentKey) { siblings }[fileName] = created
        return created
    }

    private fun ensureSafDirectoryCached(
        treeUri: Uri,
        relativePath: String,
        folderCache: MutableMap<String, Uri>,
        childrenCache: MutableMap<String, MutableMap<String, Uri>>
    ): Uri {
        folderCache[relativePath]?.let { return it }
        if (relativePath.isEmpty()) return folderCache.getValue("")
        val segments = relativePath.split('/').filter { it.isNotEmpty() }
        var currentPath = ""
        var currentUri = folderCache.getValue("")
        for (segment in segments) {
            currentPath = if (currentPath.isEmpty()) segment else "$currentPath/$segment"
            val cached = folderCache[currentPath]
            if (cached != null) {
                currentUri = cached
                continue
            }
            val siblings = getOrLoadSafChildren(treeUri, currentUri, childrenCache)
            val found = siblings[segment]
            val target = found ?: DocumentsContract.createDocument(
                appContext.contentResolver,
                currentUri,
                DocumentsContract.Document.MIME_TYPE_DIR,
                segment
            )?.also { created ->
                siblings[segment] = created
            } ?: throw IllegalStateException("Không thể tạo thư mục $segment qua SAF.")
            folderCache[currentPath] = target
            currentUri = target
        }
        return currentUri
    }

    private fun getOrLoadSafChildren(
        treeUri: Uri,
        parentDocUri: Uri,
        childrenCache: MutableMap<String, MutableMap<String, Uri>>
    ): MutableMap<String, Uri> {
        val key = parentDocUri.toString()
        childrenCache[key]?.let { return it }
        val map = mutableMapOf<String, Uri>()
        val parentId = DocumentsContract.getDocumentId(parentDocUri)
        val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, parentId)
        appContext.contentResolver.query(
            childrenUri,
            arrayOf(
                DocumentsContract.Document.COLUMN_DOCUMENT_ID,
                DocumentsContract.Document.COLUMN_DISPLAY_NAME
            ),
            null,
            null,
            null
        )?.use { cursor ->
            while (cursor.moveToNext()) {
                val docId = cursor.getString(0) ?: continue
                val name = cursor.getString(1) ?: continue
                map[name] = DocumentsContract.buildDocumentUriUsingTree(treeUri, docId)
            }
        }
        childrenCache[key] = map
        return map
    }

    /**
     * Stages an archive from MediaStore/SAF/file URI into app externalCacheDir so Shizuku / ADB shell
     * (UID 2000) can read the physical file path reliably regardless of Scoped Storage restrictions.
     */
    suspend fun stageZipForShellAccess(zipUri: Uri, fileName: String): String? =
        withContext(Dispatchers.IO) {
            resolveDirectPathForShell(zipUri)?.let { direct ->
                val f = File(direct)
                if (f.exists() && f.length() > 64L) return@withContext direct
            }
            val safeName = fileName.replace(Regex("[\\\\/:*?\"<>|]"), "_").ifBlank { "mod_pack.zip" }
            val stageDir = File(appContext.externalCacheDir ?: appContext.cacheDir, "staged_zips")
                .apply { mkdirs() }
            val outFile = File(stageDir, safeName)
            try {
                appContext.contentResolver.openInputStream(zipUri)?.use { input ->
                    FileOutputStream(outFile).use { output ->
                        input.copyTo(output, bufferSize = 128 * 1024)
                        output.flush()
                    }
                } ?: return@withContext null
                if (outFile.exists() && outFile.length() > 64L) outFile.absolutePath else null
            } catch (_: Throwable) {
                null
            }
        }

    fun getSafRootDocUriString(treeUriString: String): String {
        val treeUri = treeUriString.toUri()
        val rootDocId = DocumentsContract.getTreeDocumentId(treeUri)
        return DocumentsContract.buildDocumentUriUsingTree(treeUri, rootDocId).toString()
    }

    fun describeSafUri(docUriString: String): String {
        return runCatching {
            val docId = DocumentsContract.getDocumentId(docUriString.toUri())
            docId.substringAfter("primary:", docId)
        }.getOrDefault("Android/data")
    }

    suspend fun listSafDirectory(
        treeUriString: String,
        folderDocUriString: String?
    ): Result<Pair<String, List<RemoteDirEntry>>> = withContext(Dispatchers.IO) {
        try {
            val treeUri = treeUriString.toUri()
            val targetDocUri = if (folderDocUriString.isNullOrBlank()) {
                val rootId = DocumentsContract.getTreeDocumentId(treeUri)
                DocumentsContract.buildDocumentUriUsingTree(treeUri, rootId)
            } else {
                folderDocUriString.toUri()
            }
            val targetDocId = DocumentsContract.getDocumentId(targetDocUri)
            val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, targetDocId)

            val items = mutableListOf<RemoteDirEntry>()
            appContext.contentResolver.query(
                childrenUri,
                arrayOf(
                    DocumentsContract.Document.COLUMN_DOCUMENT_ID,
                    DocumentsContract.Document.COLUMN_DISPLAY_NAME,
                    DocumentsContract.Document.COLUMN_MIME_TYPE,
                    DocumentsContract.Document.COLUMN_SIZE
                ),
                null,
                null,
                null
            )?.use { cursor ->
                while (cursor.moveToNext()) {
                    val childId = cursor.getString(0) ?: continue
                    val name = cursor.getString(1) ?: childId
                    val mime = cursor.getString(2).orEmpty()
                    val size = if (!cursor.isNull(3)) cursor.getLong(3) else 0L
                    val childUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, childId)
                    items.add(
                        RemoteDirEntry(
                            name = name,
                            pathOrUri = childUri.toString(),
                            isDirectory = mime == DocumentsContract.Document.MIME_TYPE_DIR,
                            sizeBytes = size
                        )
                    )
                }
            }
            val sorted = items.sortedWith(
                compareBy<RemoteDirEntry>({ !it.isDirectory }, { it.name.lowercase() })
            )
            Result.success(targetDocUri.toString() to sorted)
        } catch (t: Throwable) {
            Result.failure(t)
        }
    }

    suspend fun deleteSafEntry(entryUriString: String): BridgeActionResult =
        withContext(Dispatchers.IO) {
            try {
                val uri = entryUriString.toUri()
                val ok = DocumentsContract.deleteDocument(appContext.contentResolver, uri)
                if (ok) {
                    BridgeActionResult(
                        success = true,
                        summary = "SAF đã xóa mục: ${describeSafUri(entryUriString)}",
                        logs = listOf("Đã xóa thành công qua SAF.")
                    )
                } else {
                    BridgeActionResult(
                        success = false,
                        summary = "Không thể xóa mục được chọn qua SAF.",
                        logs = emptyList()
                    )
                }
            } catch (t: Throwable) {
                BridgeActionResult(
                    success = false,
                    summary = t.localizedMessage ?: "Lỗi xóa mục qua SAF.",
                    logs = emptyList()
                )
            }
        }

    suspend fun clearSafFolderCacheOrMods(
        treeUriString: String,
        targetFolderNames: Set<String>
    ): BridgeActionResult = withContext(Dispatchers.IO) {
        val logs = mutableListOf<String>()
        try {
            val treeUri = treeUriString.toUri()
            val rootDocId = DocumentsContract.getTreeDocumentId(treeUri)
            val rootDocUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, rootDocId)
            val searchParents = mutableListOf(rootDocUri)
            findChildDocUri(treeUri, rootDocUri, "files")?.let { filesUri ->
                searchParents.add(filesUri)
                findChildDocUri(treeUri, filesUri, "Resources")?.let { resUri ->
                    searchParents.add(resUri)
                }
            }

            var deletedCount = 0
            for (parentUri in searchParents) {
                val parentId = DocumentsContract.getDocumentId(parentUri)
                val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, parentId)
                appContext.contentResolver.query(
                    childrenUri,
                    arrayOf(
                        DocumentsContract.Document.COLUMN_DOCUMENT_ID,
                        DocumentsContract.Document.COLUMN_DISPLAY_NAME
                    ),
                    null,
                    null,
                    null
                )?.use { cursor ->
                    while (cursor.moveToNext()) {
                        val docId = cursor.getString(0)
                        val name = cursor.getString(1) ?: ""
                        if (targetFolderNames.any { name.equals(it, ignoreCase = true) }) {
                            val targetUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, docId)
                            if (DocumentsContract.deleteDocument(appContext.contentResolver, targetUri)) {
                                deletedCount++
                                logs.add("Đã dọn mục: $name")
                            }
                        }
                    }
                }
            }

            BridgeActionResult(
                success = true,
                summary = if (deletedCount > 0) {
                    "SAF đã dọn sạch $deletedCount thư mục tạm/mod trong dữ liệu game."
                } else {
                    "Không tìm thấy thư mục mod dư thừa nào trong thư mục SAF đã chọn."
                },
                logs = logs
            )
        } catch (e: Exception) {
            BridgeActionResult(
                success = false,
                summary = e.localizedMessage ?: "Không thể dọn thư mục qua SAF.",
                logs = logs + "Lỗi: ${e.message}"
            )
        }
    }

    private fun findChildDocUri(treeUri: Uri, parentDocUri: Uri, displayName: String): Uri? {
        val parentId = DocumentsContract.getDocumentId(parentDocUri)
        val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, parentId)
        appContext.contentResolver.query(
            childrenUri,
            arrayOf(
                DocumentsContract.Document.COLUMN_DOCUMENT_ID,
                DocumentsContract.Document.COLUMN_DISPLAY_NAME
            ),
            null,
            null,
            null
        )?.use { cursor ->
            while (cursor.moveToNext()) {
                val docId = cursor.getString(0)
                val name = cursor.getString(1)
                if (name == displayName) {
                    return DocumentsContract.buildDocumentUriUsingTree(treeUri, docId)
                }
            }
        }
        return null
    }

    companion object {
        const val SHIZUKU_PACKAGE = "moe.shizuku.privileged.api"
        const val DEFAULT_LQ_PACKAGE = "com.garena.game.kgvn"
        const val MOD_TAR_FILENAME = "Resources.zip"
        const val MOD_TAR_MEDIAFIRE_URL = "https://www.mediafire.com/file/bcw946atlrabyhk/Resources.zip/file"
    }
}
