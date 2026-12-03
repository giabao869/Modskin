package com.example.shizuku

import android.os.ParcelFileDescriptor
import androidx.annotation.Keep
import com.example.data.TarStreamExtractor
import java.io.BufferedInputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.util.zip.ZipInputStream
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
        if (!destDir.exists() && !destDir.mkdirs()) return -2

        return try {
            val canonicalDest = destDir.canonicalPath
            var extractedCount = 0
            val buffer = ByteArray(16384)
            ZipInputStream(BufferedInputStream(FileInputStream(zipFile))).use { zis ->
                var entry = zis.nextEntry
                while (entry != null) {
                    val cleanName = entry.name.trim('/').replace('\\', '/')
                    if (cleanName.isNotEmpty() && !cleanName.contains("..")) {
                        val outFile = File(destDir, cleanName)
                        val canonicalOut = outFile.canonicalPath
                        if (canonicalOut.startsWith(canonicalDest + File.separator) || canonicalOut == canonicalDest) {
                            if (entry.isDirectory) {
                                outFile.mkdirs()
                            } else {
                                outFile.parentFile?.mkdirs()
                                FileOutputStream(outFile).use { fos ->
                                    var read = zis.read(buffer)
                                    while (read >= 0) {
                                        fos.write(buffer, 0, read)
                                        read = zis.read(buffer)
                                    }
                                }
                                extractedCount++
                            }
                        }
                    }
                    zis.closeEntry()
                    entry = zis.nextEntry
                }
            }
            extractedCount
        } catch (_: Throwable) {
            -2
        }
    }

    override fun extractTarFromPath(tarFilePath: String?, destDirPath: String?): Int {
        if (tarFilePath.isNullOrBlank() || destDirPath.isNullOrBlank()) return -1
        val tarFile = File(tarFilePath)
        if (!tarFile.exists() || !tarFile.isFile) return -1
        val destDir = File(destDirPath)
        return try {
            FileInputStream(tarFile).use { fis ->
                TarStreamExtractor.extractStreamToDirectory(fis, destDir)
            }
        } catch (_: Throwable) {
            -2
        }
    }

    override fun extractTarFromFd(pfd: ParcelFileDescriptor?, destDirPath: String?): Int {
        if (pfd == null || destDirPath.isNullOrBlank()) return -1
        val destDir = File(destDirPath)
        return try {
            pfd.use { descriptor ->
                FileInputStream(descriptor.fileDescriptor).use { fis ->
                    TarStreamExtractor.extractStreamToDirectory(fis, destDir)
                }
            }
        } catch (_: Throwable) {
            -2
        }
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
