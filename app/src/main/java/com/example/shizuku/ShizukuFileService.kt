package com.example.shizuku

import android.os.ParcelFileDescriptor
import androidx.annotation.Keep
import com.example.data.ArchiveExtractionResult
import com.example.data.TarStreamExtractor
import java.io.File
import java.io.FileInputStream
import kotlin.system.exitProcess
import org.json.JSONArray
import org.json.JSONObject

@Keep
class ShizukuFileService : IShizukuFileService.Stub() {

    override fun destroy() {
        exitProcess(0)
    }

    override fun listDirectory(path: String?): String {
        val targetPath = path?.trim().orEmpty()
        val result = JSONObject()
        if (targetPath.isEmpty()) {
            result.put("ok", false)
            result.put("error", "Đường dẫn trống")
            result.put("entries", JSONArray())
            return result.toString()
        }

        return try {
            val dir = File(targetPath)
            if (!dir.exists()) {
                result.put("ok", false)
                result.put("path", targetPath)
                result.put("error", "Thư mục không tồn tại: $targetPath")
                result.put("entries", JSONArray())
                return result.toString()
            }
            if (!dir.isDirectory) {
                result.put("ok", false)
                result.put("path", targetPath)
                result.put("error", "Đường dẫn không phải thư mục: $targetPath")
                result.put("entries", JSONArray())
                return result.toString()
            }

            val children = dir.listFiles()?.sortedWith(
                compareBy<File>({ !it.isDirectory }, { it.name.lowercase() })
            ).orEmpty()

            val array = JSONArray()
            for (child in children) {
                val obj = JSONObject()
                obj.put("name", child.name)
                obj.put("path", child.absolutePath)
                obj.put("isDir", child.isDirectory)
                obj.put("size", if (child.isFile) child.length() else 0L)
                array.put(obj)
            }

            result.put("ok", true)
            result.put("path", dir.absolutePath)
            result.put("entries", array)
            result.toString()
        } catch (t: Throwable) {
            result.put("ok", false)
            result.put("path", targetPath)
            result.put("error", t.localizedMessage ?: "Không thể đọc thư mục")
            result.put("entries", JSONArray())
            result.toString()
        }
    }

    override fun exists(path: String?): Boolean {
        if (path.isNullOrBlank()) return false
        return try {
            File(path).exists()
        } catch (_: Throwable) {
            false
        }
    }

    override fun mkdirs(path: String?): Boolean {
        if (path.isNullOrBlank()) return false
        return try {
            val dir = File(path)
            dir.exists() || dir.mkdirs()
        } catch (_: Throwable) {
            false
        }
    }

    override fun extractZipToDir(zipFilePath: String?, destDirPath: String?): Int {
        if (zipFilePath.isNullOrBlank() || destDirPath.isNullOrBlank()) return -1
        val zipFile = File(zipFilePath)
        if (!zipFile.exists() || !zipFile.isFile) return -1
        val destDir = File(destDirPath)
        val res = TarStreamExtractor.extractArchiveFileDetailed(zipFile, destDir, destDirPath)
        return when {
            res.success -> res.extractedFiles
            res.errorMessage != null -> -2
            else -> 0
        }
    }

    override fun extractTarFromPath(tarFilePath: String?, destDirPath: String?): Int {
        if (tarFilePath.isNullOrBlank() || destDirPath.isNullOrBlank()) return -1
        val tarFile = File(tarFilePath)
        if (!tarFile.exists() || !tarFile.isFile) return -1
        val destDir = File(destDirPath)
        val res = TarStreamExtractor.extractArchiveFileDetailed(tarFile, destDir, destDirPath)
        return when {
            res.success -> res.extractedFiles
            res.errorMessage != null -> -2
            else -> 0
        }
    }

    override fun extractTarFromFd(pfd: ParcelFileDescriptor?, destDirPath: String?): Int {
        if (pfd == null || destDirPath.isNullOrBlank()) return -1
        val destDir = File(destDirPath)
        return try {
            pfd.use { descriptor ->
                FileInputStream(descriptor.fileDescriptor).use { fis ->
                    val res = TarStreamExtractor.extractArchiveStreamDetailed(fis, destDir, destDirPath)
                    if (res.success) res.extractedFiles else -2
                }
            }
        } catch (_: Throwable) {
            -2
        }
    }

    override fun extractArchiveFromPathDetailed(
        archivePath: String?,
        destDirPath: String?,
        cleanModDirsFirst: Boolean
    ): String {
        if (archivePath.isNullOrBlank() || destDirPath.isNullOrBlank()) {
            return formatExtractionJson(
                ArchiveExtractionResult(
                    success = false,
                    extractedFiles = 0,
                    skippedEntries = 0,
                    bytesWritten = 0L,
                    format = "UNKNOWN",
                    errorMessage = "Đường dẫn tệp hoặc thư mục đích trống."
                )
            )
        }
        val archiveFile = File(archivePath)
        if (!archiveFile.exists() || !archiveFile.isFile || archiveFile.length() <= 0L) {
            return formatExtractionJson(
                ArchiveExtractionResult(
                    success = false,
                    extractedFiles = 0,
                    skippedEntries = 0,
                    bytesWritten = 0L,
                    format = "UNKNOWN",
                    errorMessage = "Không tìm thấy tệp hoặc tệp bị rỗng tại: $archivePath"
                )
            )
        }
        val destDir = File(destDirPath)
        if (!destDir.exists() && !destDir.mkdirs()) {
            return formatExtractionJson(
                ArchiveExtractionResult(
                    success = false,
                    extractedFiles = 0,
                    skippedEntries = 0,
                    bytesWritten = 0L,
                    format = "UNKNOWN",
                    errorMessage = "Không thể tạo thư mục đích: $destDirPath"
                )
            )
        }

        val usable = destDir.usableSpace
        if (usable in 1L until (archiveFile.length() / 2L)) {
            val needMb = (archiveFile.length() / (1024L * 1024L))
            val freeMb = usable / (1024L * 1024L)
            return formatExtractionJson(
                ArchiveExtractionResult(
                    success = false,
                    extractedFiles = 0,
                    skippedEntries = 0,
                    bytesWritten = 0L,
                    format = "UNKNOWN",
                    errorMessage = "Bộ nhớ máy không đủ để giải nén (cần tối thiểu ~${needMb} MB, hiện còn ${freeMb} MB trống)."
                )
            )
        }

        var cleanedCount = 0
        if (cleanModDirsFirst) {
            cleanedCount = deleteMatchingSubdirs(
                destDirPath,
                arrayOf("Cache", "Temp", "ShaderCache", "CustomSkin", "Mod")
            )
        }

        val res = TarStreamExtractor.extractArchiveFileDetailed(archiveFile, destDir, destDirPath)
        val extraLogs = if (cleanedCount > 0) {
            listOf("Đã dọn $cleanedCount thư mục mod/cache cũ trước khi giải nén.") + res.sampleLogs
        } else {
            res.sampleLogs
        }
        return formatExtractionJson(res.copy(sampleLogs = extraLogs))
    }

    override fun extractArchiveFromFdDetailed(
        pfd: ParcelFileDescriptor?,
        destDirPath: String?,
        cleanModDirsFirst: Boolean
    ): String {
        if (pfd == null || destDirPath.isNullOrBlank()) {
            return formatExtractionJson(
                ArchiveExtractionResult(
                    success = false,
                    extractedFiles = 0,
                    skippedEntries = 0,
                    bytesWritten = 0L,
                    format = "UNKNOWN",
                    errorMessage = "Không nhận được FileDescriptor hoặc thư mục đích."
                )
            )
        }
        val destDir = File(destDirPath)
        if (!destDir.exists() && !destDir.mkdirs()) {
            return formatExtractionJson(
                ArchiveExtractionResult(
                    success = false,
                    extractedFiles = 0,
                    skippedEntries = 0,
                    bytesWritten = 0L,
                    format = "UNKNOWN",
                    errorMessage = "Không thể tạo thư mục đích: $destDirPath"
                )
            )
        }

        var cleanedCount = 0
        if (cleanModDirsFirst) {
            cleanedCount = deleteMatchingSubdirs(
                destDirPath,
                arrayOf("Cache", "Temp", "ShaderCache", "CustomSkin", "Mod")
            )
        }

        return try {
            pfd.use { descriptor ->
                FileInputStream(descriptor.fileDescriptor).use { fis ->
                    val res = TarStreamExtractor.extractArchiveStreamDetailed(fis, destDir, destDirPath)
                    val extraLogs = if (cleanedCount > 0) {
                        listOf("Đã dọn $cleanedCount thư mục mod/cache cũ trước khi giải nén.") + res.sampleLogs
                    } else {
                        res.sampleLogs
                    }
                    formatExtractionJson(res.copy(sampleLogs = extraLogs))
                }
            }
        } catch (t: Throwable) {
            formatExtractionJson(
                ArchiveExtractionResult(
                    success = false,
                    extractedFiles = 0,
                    skippedEntries = 0,
                    bytesWritten = 0L,
                    format = "UNKNOWN",
                    errorMessage = t.localizedMessage ?: "Lỗi Shizuku đọc dữ liệu luồng tệp."
                )
            )
        }
    }

    private fun formatExtractionJson(res: ArchiveExtractionResult): String {
        val obj = JSONObject()
        obj.put("ok", res.success)
        obj.put("count", res.extractedFiles)
        obj.put("skipped", res.skippedEntries)
        obj.put("bytesWritten", res.bytesWritten)
        obj.put("format", res.format)
        obj.put("error", res.errorMessage ?: "")
        val logsArr = JSONArray()
        for (line in res.sampleLogs) {
            logsArr.put(line)
        }
        obj.put("logs", logsArr)
        return obj.toString()
    }

    override fun deleteMatchingSubdirs(baseDirPath: String?, names: Array<out String>?): Int {
        if (baseDirPath.isNullOrBlank() || names == null || names.isEmpty()) return 0
        val targetSet = names.map { it.lowercase() }.toSet()
        val searchRoots = buildList {
            val base = File(baseDirPath)
            add(base)
            val filesChild = File(base, "files")
            if (filesChild.exists() && filesChild.isDirectory) {
                add(filesChild)
            }
            val resourcesChild = File(filesChild, "Resources")
            if (resourcesChild.exists() && resourcesChild.isDirectory) {
                add(resourcesChild)
            }
        }

        var deleted = 0
        for (root in searchRoots) {
            val children = root.listFiles() ?: continue
            for (child in children) {
                if (child.name.lowercase() in targetSet) {
                    if (child.deleteRecursively()) {
                        deleted++
                    }
                }
            }
        }
        return deleted
    }

    override fun deletePath(targetPath: String?): Boolean {
        if (targetPath.isNullOrBlank()) return false
        val normalized = File(targetPath).absolutePath.trimEnd('/')
        if (normalized in PROTECTED_PATHS) return false
        return try {
            val file = File(normalized)
            if (!file.exists()) false else file.deleteRecursively()
        } catch (_: Throwable) {
            false
        }
    }

    private companion object {
        val PROTECTED_PATHS = setOf(
            "",
            "/",
            "/storage",
            "/storage/emulated",
            "/storage/emulated/0",
            "/storage/emulated/0/Android",
            "/storage/emulated/0/Android/data",
            "/storage/emulated/0/Android/obb"
        )
    }
}
