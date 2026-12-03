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
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.InputStream
import java.util.zip.ZipInputStream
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
            Uri.parse("https://shizuku.rikka.app/")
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
        val target = Uri.parse(treeUriString)
        return appContext.contentResolver.persistedUriPermissions.any { perm ->
            perm.uri == target && perm.isReadPermission && perm.isWritePermission
        }
    }

    fun findDownloadedZipForPack(pack: SkinPackItem): Uri? =
        findDownloadedZipForFileName(pack.fileName)

    fun findDownloadedZipForFileName(fileName: String): Uri? {
        val candidates = listOf(
            File("/storage/emulated/0/${Environment.DIRECTORY_DOWNLOADS}/ProModSkin/$fileName"),
            File("/storage/emulated/0/${Environment.DIRECTORY_DOWNLOADS}/$fileName"),
            File(appContext.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS), "ProModSkin/$fileName")
        )
        for (file in candidates) {
            if (file.exists() && file.length() > 0L) {
                return Uri.fromFile(file)
            }
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val projection = arrayOf(MediaStore.Downloads._ID, MediaStore.Downloads.DISPLAY_NAME)
            val selection = "${MediaStore.Downloads.DISPLAY_NAME} = ?"
            val args = arrayOf(fileName)
            appContext.contentResolver.query(
                MediaStore.Downloads.EXTERNAL_CONTENT_URI,
                projection,
                selection,
                args,
                "${MediaStore.Downloads.DATE_MODIFIED} DESC"
            )?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val id = cursor.getLong(0)
                    return Uri.withAppendedPath(MediaStore.Downloads.EXTERNAL_CONTENT_URI, id.toString())
                }
            }
        }
        return null
    }

    fun findLocalModTar(savedModTarUri: String?): Uri? {
        if (!savedModTarUri.isNullOrBlank()) {
            val parsed = Uri.parse(savedModTarUri)
            val readable = runCatching {
                if (parsed.scheme == "file") {
                    File(requireNotNull(parsed.path)).exists()
                } else {
                    appContext.contentResolver.openAssetFileDescriptor(parsed, "r")?.use { true } ?: false
                }
            }.getOrDefault(false)
            if (readable) return parsed
        }

        val candidates = listOf(
            File("/storage/emulated/0/${Environment.DIRECTORY_DOWNLOADS}/ProModSkin/$MOD_TAR_FILENAME"),
            File("/storage/emulated/0/${Environment.DIRECTORY_DOWNLOADS}/$MOD_TAR_FILENAME"),
            File(appContext.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS), "ProModSkin/$MOD_TAR_FILENAME")
        )
        for (file in candidates) {
            if (file.exists() && file.length() > 0L) {
                return Uri.fromFile(file)
            }
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val projection = arrayOf(MediaStore.Downloads._ID, MediaStore.Downloads.DISPLAY_NAME)
            val selection = "${MediaStore.Downloads.DISPLAY_NAME} = ?"
            val args = arrayOf(MOD_TAR_FILENAME)
            appContext.contentResolver.query(
                MediaStore.Downloads.EXTERNAL_CONTENT_URI,
                projection,
                selection,
                args,
                "${MediaStore.Downloads.DATE_MODIFIED} DESC"
            )?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val id = cursor.getLong(0)
                    return Uri.withAppendedPath(MediaStore.Downloads.EXTERNAL_CONTENT_URI, id.toString())
                }
            }
        }
        return null
    }

    fun resolveDirectPathForShell(uri: Uri): String? {
        if (uri.scheme == "file" && !uri.path.isNullOrBlank()) {
            val f = File(uri.path!!)
            if (f.exists()) return f.absolutePath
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
                    arrayOf(MediaStore.MediaColumns.DATA),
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
                    }
                }
            }
        }
        val proModCopy = File("/storage/emulated/0/${Environment.DIRECTORY_DOWNLOADS}/ProModSkin/$MOD_TAR_FILENAME")
        if (proModCopy.exists()) return proModCopy.absolutePath
        val downloadsCopy = File("/storage/emulated/0/${Environment.DIRECTORY_DOWNLOADS}/$MOD_TAR_FILENAME")
        if (downloadsCopy.exists()) return downloadsCopy.absolutePath
        return null
    }

    suspend fun extractTarIntoSafTree(
        tarUri: Uri,
        treeUriString: String,
        targetDocUriString: String? = null
    ): BridgeActionResult = withContext(Dispatchers.IO) {
        val logs = mutableListOf<String>()
        try {
            val treeUri = Uri.parse(treeUriString)
            val baseDocUri = if (targetDocUriString.isNullOrBlank()) {
                val rootDocId = DocumentsContract.getTreeDocumentId(treeUri)
                DocumentsContract.buildDocumentUriUsingTree(treeUri, rootDocId)
            } else {
                Uri.parse(targetDocUriString)
            }
            val baseFolderName = describeSafUri(baseDocUri.toString()).substringAfterLast('/')

            val inputStream: InputStream = when (tarUri.scheme) {
                "file" -> FileInputStream(File(requireNotNull(tarUri.path)))
                else -> appContext.contentResolver.openInputStream(tarUri)
                    ?: throw IllegalStateException("Không thể mở tệp mod.tar.")
            }

            var fileCount = 0
            val folderCache = mutableMapOf<String, Uri>("" to baseDocUri)

            inputStream.use { rawIn ->
                TarStreamExtractor.iterateTarEntries(rawIn) { rawPath, isDir, _, entryStream ->
                    val normalized = TarStreamExtractor.normalizeTargetRelativePath(rawPath, baseFolderName)
                    if (normalized.isEmpty()) return@iterateTarEntries
                    if (isDir) {
                        ensureSafDirectory(treeUri, normalized, folderCache)
                    } else if (entryStream != null) {
                        val lastSlash = normalized.lastIndexOf('/')
                        val parentRel = if (lastSlash >= 0) normalized.substring(0, lastSlash) else ""
                        val fileName = if (lastSlash >= 0) normalized.substring(lastSlash + 1) else normalized
                        val parentUri = ensureSafDirectory(treeUri, parentRel, folderCache)
                        val existingChild = findChildDocUri(treeUri, parentUri, fileName)
                        val targetFileUri = existingChild ?: DocumentsContract.createDocument(
                            appContext.contentResolver,
                            parentUri,
                            "application/octet-stream",
                            fileName
                        ) ?: throw IllegalStateException("Không thể tạo tệp $fileName qua SAF.")

                        appContext.contentResolver.openOutputStream(targetFileUri, "wt")?.use { out ->
                            entryStream.copyTo(out)
                        }
                        fileCount++
                        if (logs.size < 10) {
                            logs.add("Nạp: $normalized")
                        }
                    }
                }
            }

            BridgeActionResult(
                success = fileCount > 0,
                summary = if (fileCount > 0) {
                    "FIX AUTO PRO (SAF) đã giải nén & nạp $fileCount tệp từ mod.tar vào ${describeSafUri(baseDocUri.toString())}."
                } else {
                    "Tệp mod.tar không chứa dữ liệu hợp lệ."
                },
                logs = logs
            )
        } catch (e: Exception) {
            BridgeActionResult(
                success = false,
                summary = e.localizedMessage ?: "Giải nén mod.tar qua SAF thất bại.",
                logs = logs + "Lỗi: ${e.message}"
            )
        }
    }

    /**
     * Stages a ZIP from MediaStore/SAF/file URI into app externalCacheDir so Shizuku / ADB shell
     * (UID 2000) can read the physical file path reliably regardless of Scoped Storage restrictions.
     */
    suspend fun stageZipForShellAccess(zipUri: Uri, fileName: String): String? =
        withContext(Dispatchers.IO) {
            if (zipUri.scheme == "file") {
                val rawPath = zipUri.path
                if (!rawPath.isNullOrBlank() && File(rawPath).exists()) {
                    return@withContext rawPath
                }
            }
            val safeName = fileName.replace(Regex("[\\\\/:*?\"<>|]"), "_").ifBlank { "mod_pack.zip" }
            val stageDir = File(appContext.externalCacheDir ?: appContext.cacheDir, "staged_zips")
                .apply { mkdirs() }
            val outFile = File(stageDir, safeName)
            try {
                appContext.contentResolver.openInputStream(zipUri)?.use { input ->
                    FileOutputStream(outFile).use { output ->
                        input.copyTo(output)
                    }
                } ?: return@withContext null
                if (outFile.exists() && outFile.length() > 0L) outFile.absolutePath else null
            } catch (_: Throwable) {
                null
            }
        }

    fun getSafRootDocUriString(treeUriString: String): String {
        val treeUri = Uri.parse(treeUriString)
        val rootDocId = DocumentsContract.getTreeDocumentId(treeUri)
        return DocumentsContract.buildDocumentUriUsingTree(treeUri, rootDocId).toString()
    }

    fun describeSafUri(docUriString: String): String {
        return runCatching {
            val docId = DocumentsContract.getDocumentId(Uri.parse(docUriString))
            docId.substringAfter("primary:", docId)
        }.getOrDefault("Android/data")
    }

    suspend fun listSafDirectory(
        treeUriString: String,
        folderDocUriString: String?
    ): Result<Pair<String, List<RemoteDirEntry>>> = withContext(Dispatchers.IO) {
        try {
            val treeUri = Uri.parse(treeUriString)
            val targetDocUri = if (folderDocUriString.isNullOrBlank()) {
                val rootId = DocumentsContract.getTreeDocumentId(treeUri)
                DocumentsContract.buildDocumentUriUsingTree(treeUri, rootId)
            } else {
                Uri.parse(folderDocUriString)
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
                val uri = Uri.parse(entryUriString)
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

    suspend fun injectZipIntoSafTree(
        zipUri: Uri,
        treeUriString: String,
        targetDocUriString: String? = null
    ): BridgeActionResult = withContext(Dispatchers.IO) {
        val logs = mutableListOf<String>()
        try {
            val treeUri = Uri.parse(treeUriString)
            val baseDocUri = if (targetDocUriString.isNullOrBlank()) {
                val rootDocId = DocumentsContract.getTreeDocumentId(treeUri)
                DocumentsContract.buildDocumentUriUsingTree(treeUri, rootDocId)
            } else {
                Uri.parse(targetDocUriString)
            }

            val inputStream: InputStream = when (zipUri.scheme) {
                "file" -> FileInputStream(File(requireNotNull(zipUri.path)))
                else -> appContext.contentResolver.openInputStream(zipUri)
                    ?: throw IllegalStateException("Không thể mở tệp ZIP đã tải.")
            }

            var fileCount = 0
            val folderCache = mutableMapOf<String, Uri>("" to baseDocUri)

            inputStream.use { rawIn ->
                ZipInputStream(rawIn).use { zis ->
                    var entry = zis.nextEntry
                    while (entry != null) {
                        val normalized = entry.name.trim('/').replace('\\', '/')
                        if (normalized.isNotEmpty() && !normalized.contains("..")) {
                            if (entry.isDirectory) {
                                ensureSafDirectory(treeUri, normalized, folderCache)
                            } else {
                                val lastSlash = normalized.lastIndexOf('/')
                                val parentRel = if (lastSlash >= 0) normalized.substring(0, lastSlash) else ""
                                val fileName = if (lastSlash >= 0) normalized.substring(lastSlash + 1) else normalized
                                val parentUri = ensureSafDirectory(treeUri, parentRel, folderCache)
                                val existingChild = findChildDocUri(treeUri, parentUri, fileName)
                                val targetFileUri = existingChild ?: DocumentsContract.createDocument(
                                    appContext.contentResolver,
                                    parentUri,
                                    "application/octet-stream",
                                    fileName
                                ) ?: throw IllegalStateException("Không thể tạo tệp $fileName trong thư mục đích.")

                                appContext.contentResolver.openOutputStream(targetFileUri, "wt")?.use { out ->
                                    zis.copyTo(out)
                                }
                                fileCount++
                                if (logs.size < 12) {
                                    logs.add("Nạp: $normalized")
                                }
                            }
                        }
                        zis.closeEntry()
                        entry = zis.nextEntry
                    }
                }
            }

            BridgeActionResult(
                success = fileCount > 0,
                summary = if (fileCount > 0) {
                    "SAF đã giải nén và nạp $fileCount tệp vào ${describeSafUri(baseDocUri.toString())}."
                } else {
                    "Tệp ZIP không có dữ liệu hợp lệ để nạp."
                },
                logs = logs
            )
        } catch (e: Exception) {
            BridgeActionResult(
                success = false,
                summary = e.localizedMessage ?: "Nạp tệp qua SAF thất bại.",
                logs = logs + "Lỗi: ${e.message}"
            )
        }
    }

    suspend fun clearSafFolderCacheOrMods(
        treeUriString: String,
        targetFolderNames: Set<String>
    ): BridgeActionResult = withContext(Dispatchers.IO) {
        val logs = mutableListOf<String>()
        try {
            val treeUri = Uri.parse(treeUriString)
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

    private fun ensureSafDirectory(
        treeUri: Uri,
        relativePath: String,
        cache: MutableMap<String, Uri>
    ): Uri {
        cache[relativePath]?.let { return it }
        if (relativePath.isEmpty()) return cache.getValue("")
        val segments = relativePath.split('/').filter { it.isNotEmpty() }
        var currentPath = ""
        var currentUri = cache.getValue("")
        for (segment in segments) {
            currentPath = if (currentPath.isEmpty()) segment else "$currentPath/$segment"
            val cached = cache[currentPath]
            if (cached != null) {
                currentUri = cached
                continue
            }
            val found = findChildDocUri(treeUri, currentUri, segment)
            val created = found ?: DocumentsContract.createDocument(
                appContext.contentResolver,
                currentUri,
                DocumentsContract.Document.MIME_TYPE_DIR,
                segment
            ) ?: throw IllegalStateException("Không thể tạo thư mục $segment")
            cache[currentPath] = created
            currentUri = created
        }
        return currentUri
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
        const val MOD_TAR_FILENAME = "mod.tar"
        const val MOD_TAR_MEDIAFIRE_URL = "https://www.mediafire.com/file/pmf7krtx24d5kay/mod.tar/file"
    }
}
