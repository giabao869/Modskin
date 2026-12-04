package com.example.data

import java.io.BufferedInputStream
import java.io.ByteArrayOutputStream
import java.io.EOFException
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.InputStream
import java.util.zip.GZIPInputStream
import java.util.zip.ZipInputStream

data class ArchiveExtractionResult(
    val success: Boolean,
    val extractedFiles: Int,
    val skippedEntries: Int,
    val bytesWritten: Long,
    val format: String,
    val errorMessage: String? = null,
    val sampleLogs: List<String> = emptyList()
)

object TarStreamExtractor {

    private const val BLOCK_SIZE = 512
    private const val IO_BUFFER_SIZE = 256 * 1024

    private val KNOWN_LQ_PACKAGES = listOf(
        "com.garena.game.kgvn",
        "com.garena.game.kgtw",
        "com.ngame.allstar.eu"
    )

    private val FILES_SUBDIR_PREFIXES = listOf(
        "resources/",
        "extra/",
        "cdn/",
        "ages/",
        "sound/",
        "prefab_characters/",
        "assetbundle/",
        "languages/"
    )

    enum class ArchiveFormat {
        ZIP,
        TAR_GZ,
        TAR
    }

    fun detectFormat(buffered: BufferedInputStream): ArchiveFormat {
        buffered.mark(8)
        val header = ByteArray(4)
        var n = 0
        while (n < 4) {
            val read = buffered.read(header, n, 4 - n)
            if (read <= 0) break
            n += read
        }
        buffered.reset()
        if (n >= 2) {
            val b0 = header[0].toInt() and 0xFF
            val b1 = header[1].toInt() and 0xFF
            if (b0 == 0x50 && b1 == 0x4B) return ArchiveFormat.ZIP
            if (b0 == 0x1F && b1 == 0x8B) return ArchiveFormat.TAR_GZ
        }
        return ArchiveFormat.TAR
    }

    fun extractStreamToDirectory(
        rawStream: InputStream,
        destDir: File,
        onProgress: ((extractedFiles: Int, bytesWritten: Long) -> Unit)? = null
    ): Int {
        val res = extractArchiveStreamDetailed(rawStream, destDir, onProgress = onProgress)
        return if (res.success) res.extractedFiles else -2
    }

    fun extractArchiveFileDetailed(
        archiveFile: File,
        destDir: File,
        destContextPath: String = destDir.absolutePath,
        onProgress: ((extractedFiles: Int, bytesWritten: Long) -> Unit)? = null
    ): ArchiveExtractionResult {
        if (!archiveFile.exists() || !archiveFile.isFile || archiveFile.length() <= 0L) {
            return ArchiveExtractionResult(
                success = false,
                extractedFiles = 0,
                skippedEntries = 0,
                bytesWritten = 0L,
                format = "UNKNOWN",
                errorMessage = "Tệp không tồn tại hoặc rỗng: ${archiveFile.name}"
            )
        }
        return FileInputStream(archiveFile).use { fis ->
            extractArchiveStreamDetailed(
                rawStream = fis,
                destDir = destDir,
                destContextPath = destContextPath,
                onProgress = onProgress
            )
        }
    }

    fun extractArchiveStreamDetailed(
        rawStream: InputStream,
        destDir: File,
        destContextPath: String = destDir.absolutePath,
        onProgress: ((extractedFiles: Int, bytesWritten: Long) -> Unit)? = null
    ): ArchiveExtractionResult {
        if (!destDir.exists() && !destDir.mkdirs()) {
            return ArchiveExtractionResult(
                success = false,
                extractedFiles = 0,
                skippedEntries = 0,
                bytesWritten = 0L,
                format = "UNKNOWN",
                errorMessage = "Không thể tạo thư mục đích: ${destDir.absolutePath}"
            )
        }

        val buffered = BufferedInputStream(rawStream, IO_BUFFER_SIZE)
        val format = detectFormat(buffered)
        return try {
            when (format) {
                ArchiveFormat.ZIP -> extractZipStreamInternal(buffered, destDir, destContextPath, onProgress)
                ArchiveFormat.TAR_GZ -> GZIPInputStream(buffered, IO_BUFFER_SIZE).use { gz ->
                    extractTarStreamInternal(gz, destDir, destContextPath, "TAR.GZ", onProgress)
                }
                ArchiveFormat.TAR -> extractTarStreamInternal(buffered, destDir, destContextPath, "TAR", onProgress)
            }
        } catch (t: Throwable) {
            val friendly = when {
                t.message?.contains("ENOSPC", ignoreCase = true) == true ||
                    t.message?.contains("No space left", ignoreCase = true) == true ->
                    "Bộ nhớ máy đã đầy (hết dung lượng trống). Hãy giải phóng thêm bộ nhớ rồi thử lại."
                t.message?.contains("EACCES", ignoreCase = true) == true ||
                    t.message?.contains("Permission denied", ignoreCase = true) == true ->
                    "Không có quyền ghi vào ${destDir.absolutePath}. Hãy kiểm tra Shizuku / ADB WiFi / SAF."
                else -> t.localizedMessage ?: "Lỗi giải nén tệp lưu trữ (${format.name})."
            }
            ArchiveExtractionResult(
                success = false,
                extractedFiles = 0,
                skippedEntries = 0,
                bytesWritten = 0L,
                format = format.name,
                errorMessage = friendly
            )
        }
    }

    private fun extractZipStreamInternal(
        buffered: BufferedInputStream,
        destDir: File,
        destContextPath: String,
        onProgress: ((extractedFiles: Int, bytesWritten: Long) -> Unit)?
    ): ArchiveExtractionResult {
        val canonicalDest = destDir.canonicalPath
        val copyBuffer = ByteArray(IO_BUFFER_SIZE)
        var extractedFiles = 0
        var skippedEntries = 0
        var totalWritten = 0L
        val logs = mutableListOf<String>()

        ZipInputStream(buffered).use { zis ->
            var entry = zis.nextEntry
            while (entry != null) {
                val normalized = normalizeTargetRelativePath(entry.name, destContextPath)
                if (normalized.isEmpty()) {
                    skippedEntries++
                    zis.closeEntry()
                    entry = zis.nextEntry
                    continue
                }
                val outFile = File(destDir, normalized)
                val canonicalOut = outFile.canonicalPath
                if (!canonicalOut.startsWith(canonicalDest + File.separator) && canonicalOut != canonicalDest) {
                    skippedEntries++
                    zis.closeEntry()
                    entry = zis.nextEntry
                    continue
                }

                if (entry.isDirectory) {
                    ensureDirectorySafe(outFile)
                } else {
                    prepareOutputFile(outFile)
                    FileOutputStream(outFile).use { fos ->
                        var read = zis.read(copyBuffer)
                        while (read >= 0) {
                            if (read > 0) {
                                fos.write(copyBuffer, 0, read)
                                totalWritten += read
                            }
                            read = zis.read(copyBuffer)
                        }
                        fos.flush()
                    }
                    extractedFiles++
                    if (logs.size < 12) logs.add("Nạp: $normalized")
                    onProgress?.invoke(extractedFiles, totalWritten)
                }
                zis.closeEntry()
                entry = zis.nextEntry
            }
        }

        return ArchiveExtractionResult(
            success = extractedFiles > 0,
            extractedFiles = extractedFiles,
            skippedEntries = skippedEntries,
            bytesWritten = totalWritten,
            format = "ZIP",
            errorMessage = if (extractedFiles == 0) "Tệp ZIP không chứa tệp dữ liệu hợp lệ." else null,
            sampleLogs = logs
        )
    }

    private fun extractTarStreamInternal(
        tarInput: InputStream,
        destDir: File,
        destContextPath: String,
        formatLabel: String,
        onProgress: ((extractedFiles: Int, bytesWritten: Long) -> Unit)?
    ): ArchiveExtractionResult {
        val canonicalDest = destDir.canonicalPath
        val header = ByteArray(BLOCK_SIZE)
        val copyBuffer = ByteArray(IO_BUFFER_SIZE)

        var pendingLongName: String? = null
        var pendingPaxPath: String? = null
        var pendingPaxSize: Long? = null
        var extractedFiles = 0
        var skippedEntries = 0
        var totalWritten = 0L
        val logs = mutableListOf<String>()

        while (true) {
            val readHeader = readFullyOrEof(tarInput, header)
            if (readHeader == 0) break
            if (readHeader < BLOCK_SIZE) {
                if (extractedFiles > 0) break
                return ArchiveExtractionResult(
                    success = false,
                    extractedFiles = 0,
                    skippedEntries = skippedEntries,
                    bytesWritten = totalWritten,
                    format = formatLabel,
                    errorMessage = "Tệp mod.tar chưa tải hoàn chỉnh hoặc bị hỏng phần đầu ($readHeader bytes)."
                )
            }

            if (isAllZero(header)) {
                break
            }

            val typeFlag = header[156].toInt().toChar()
            val headerSize = parseTarSize(header)
            val entrySize = pendingPaxSize ?: headerSize
            val rawName = parseUstarName(header)

            when (typeFlag) {
                'L' -> {
                    val data = readExactBytes(tarInput, headerSize.toInt().coerceAtLeast(0))
                    skipPadding(tarInput, headerSize)
                    pendingLongName = data.toString(Charsets.UTF_8).trimEnd('\u0000', '\n', '\r')
                    continue
                }
                'x' -> {
                    val data = readExactBytes(tarInput, headerSize.toInt().coerceAtLeast(0))
                    skipPadding(tarInput, headerSize)
                    val pax = parsePaxAttributes(data.toString(Charsets.UTF_8))
                    if (pax.path != null) pendingPaxPath = pax.path
                    if (pax.size != null) pendingPaxSize = pax.size
                    continue
                }
                'g', 'K', 'M', 'V' -> {
                    skipFully(tarInput, headerSize)
                    skipPadding(tarInput, headerSize)
                    continue
                }
            }

            val resolvedName = pendingPaxPath ?: pendingLongName ?: rawName
            pendingLongName = null
            pendingPaxPath = null
            pendingPaxSize = null

            val normalized = normalizeTargetRelativePath(resolvedName, destContextPath)
            if (normalized.isEmpty()) {
                skippedEntries++
                skipFully(tarInput, entrySize)
                skipPadding(tarInput, entrySize)
                continue
            }

            val outFile = File(destDir, normalized)
            val canonicalOut = outFile.canonicalPath
            if (!canonicalOut.startsWith(canonicalDest + File.separator) && canonicalOut != canonicalDest) {
                skippedEntries++
                skipFully(tarInput, entrySize)
                skipPadding(tarInput, entrySize)
                continue
            }

            if (typeFlag == '5' || resolvedName.endsWith('/')) {
                ensureDirectorySafe(outFile)
                skipFully(tarInput, entrySize)
                skipPadding(tarInput, entrySize)
            } else if (typeFlag == '0' || typeFlag == '\u0000' || typeFlag == '7') {
                prepareOutputFile(outFile)
                FileOutputStream(outFile).use { fos ->
                    var remaining = entrySize
                    while (remaining > 0L) {
                        val toRead = minOf(remaining, copyBuffer.size.toLong()).toInt()
                        val n = tarInput.read(copyBuffer, 0, toRead)
                        if (n < 0) {
                            throw EOFException("Tệp mod.tar bị cắt ngang tại $normalized (thiếu $remaining bytes). Hãy tải lại mod.tar.")
                        }
                        fos.write(copyBuffer, 0, n)
                        remaining -= n
                        totalWritten += n
                    }
                    fos.flush()
                }
                skipPadding(tarInput, entrySize)
                extractedFiles++
                if (logs.size < 12) logs.add("Nạp: $normalized")
                onProgress?.invoke(extractedFiles, totalWritten)
            } else {
                // Symlink ('2'), hardlink ('1'), FIFO, etc. safely skipped on /storage/emulated/0 FAT/FUSE
                skippedEntries++
                skipFully(tarInput, entrySize)
                skipPadding(tarInput, entrySize)
            }
        }

        return ArchiveExtractionResult(
            success = extractedFiles > 0,
            extractedFiles = extractedFiles,
            skippedEntries = skippedEntries,
            bytesWritten = totalWritten,
            format = formatLabel,
            errorMessage = if (extractedFiles == 0) "Không tìm thấy tệp dữ liệu hợp lệ bên trong $formatLabel." else null,
            sampleLogs = logs
        )
    }

    fun iterateArchiveEntries(
        rawStream: InputStream,
        onEntry: (relativePath: String, isDirectory: Boolean, size: Long, entryStream: InputStream?) -> Unit
    ) {
        val buffered = BufferedInputStream(rawStream, IO_BUFFER_SIZE)
        when (detectFormat(buffered)) {
            ArchiveFormat.ZIP -> {
                ZipInputStream(buffered).use { zis ->
                    var entry = zis.nextEntry
                    while (entry != null) {
                        val clean = cleanArchiveEntryPath(entry.name)
                        if (clean.isNotEmpty()) {
                            if (entry.isDirectory) {
                                onEntry(clean, true, 0L, null)
                            } else {
                                onEntry(clean, false, entry.size.coerceAtLeast(0L), zis)
                            }
                        }
                        zis.closeEntry()
                        entry = zis.nextEntry
                    }
                }
            }
            ArchiveFormat.TAR_GZ -> {
                GZIPInputStream(buffered, IO_BUFFER_SIZE).use { gz ->
                    iterateTarInput(gz, onEntry)
                }
            }
            ArchiveFormat.TAR -> {
                iterateTarInput(buffered, onEntry)
            }
        }
    }

    fun iterateTarEntries(
        rawStream: InputStream,
        onEntry: (relativePath: String, isDirectory: Boolean, size: Long, entryStream: InputStream?) -> Unit
    ) = iterateArchiveEntries(rawStream, onEntry)

    private fun iterateTarInput(
        tarInput: InputStream,
        onEntry: (relativePath: String, isDirectory: Boolean, size: Long, entryStream: InputStream?) -> Unit
    ) {
        val header = ByteArray(BLOCK_SIZE)
        var pendingLongName: String? = null
        var pendingPaxPath: String? = null
        var pendingPaxSize: Long? = null
        var parsedEntries = 0

        while (true) {
            val readHeader = readFullyOrEof(tarInput, header)
            if (readHeader == 0 || isAllZero(header)) break
            if (readHeader < BLOCK_SIZE) {
                if (parsedEntries > 0) break
                throw EOFException("Tiêu đề TAR bị cắt ngang.")
            }

            val typeFlag = header[156].toInt().toChar()
            val headerSize = parseTarSize(header)
            val entrySize = pendingPaxSize ?: headerSize
            val rawName = parseUstarName(header)

            when (typeFlag) {
                'L' -> {
                    val data = readExactBytes(tarInput, headerSize.toInt().coerceAtLeast(0))
                    skipPadding(tarInput, headerSize)
                    pendingLongName = data.toString(Charsets.UTF_8).trimEnd('\u0000', '\n', '\r')
                    continue
                }
                'x' -> {
                    val data = readExactBytes(tarInput, headerSize.toInt().coerceAtLeast(0))
                    skipPadding(tarInput, headerSize)
                    val pax = parsePaxAttributes(data.toString(Charsets.UTF_8))
                    if (pax.path != null) pendingPaxPath = pax.path
                    if (pax.size != null) pendingPaxSize = pax.size
                    continue
                }
                'g', 'K', 'M', 'V' -> {
                    skipFully(tarInput, headerSize)
                    skipPadding(tarInput, headerSize)
                    continue
                }
            }

            val resolvedName = pendingPaxPath ?: pendingLongName ?: rawName
            pendingLongName = null
            pendingPaxPath = null
            pendingPaxSize = null

            val clean = cleanArchiveEntryPath(resolvedName)
            if (clean.isEmpty()) {
                skipFully(tarInput, entrySize)
                skipPadding(tarInput, entrySize)
                continue
            }

            parsedEntries++
            if (typeFlag == '5' || resolvedName.endsWith('/')) {
                skipFully(tarInput, entrySize)
                skipPadding(tarInput, entrySize)
                onEntry(clean, true, 0L, null)
            } else if (typeFlag == '0' || typeFlag == '\u0000' || typeFlag == '7') {
                val bounded = BoundedInputStream(tarInput, entrySize)
                onEntry(clean, false, entrySize, bounded)
                val remaining = bounded.remainingBytes()
                if (remaining > 0L) {
                    skipFully(tarInput, remaining)
                }
                skipPadding(tarInput, entrySize)
            } else {
                skipFully(tarInput, entrySize)
                skipPadding(tarInput, entrySize)
            }
        }
    }

    private fun cleanArchiveEntryPath(rawName: String): String {
        var clean = rawName.trim().replace('\\', '/')
        while (clean.startsWith("./") || clean.startsWith("/")) {
            clean = clean.removePrefix("./").removePrefix("/")
        }
        clean = clean.trimEnd('/')
        if (clean.isEmpty()) return ""
        val parts = clean.split('/').filter { it.isNotEmpty() && it != "." }
        if (parts.isEmpty() || parts.any { it == ".." }) return ""
        return parts.joinToString("/")
    }

    fun normalizeTargetRelativePath(rawName: String, destPathOrFolderName: String): String {
        var clean = cleanArchiveEntryPath(rawName)
        if (clean.isEmpty()) return ""

        // Always strip redundant absolute storage roots embedded inside archives
        val lowerStoragePrefixes = listOf(
            "storage/emulated/0/",
            "sdcard/"
        )
        for (prefix in lowerStoragePrefixes) {
            if (clean.startsWith(prefix, ignoreCase = true)) {
                clean = clean.substring(prefix.length)
            }
        }

        val normalizedDest = destPathOrFolderName.replace('\\', '/').trimEnd('/')
        val destFolderName = normalizedDest.substringAfterLast('/').lowercase()
        val destLower = normalizedDest.lowercase()

        // Strip "Android/data/" when destination is Android/data or deeper inside a game package
        val isDestInsideAndroidData = destLower.contains("/android/data") ||
            destLower.startsWith("android/data") ||
            KNOWN_LQ_PACKAGES.any { destLower.contains(it) } ||
            destFolderName in setOf("files", "resources", "extra", "data")

        if (isDestInsideAndroidData && clean.startsWith("android/data/", ignoreCase = true)) {
            clean = clean.substring("android/data/".length)
        }

        // Determine target depth
        when {
            destLower.endsWith("/files/resources") || destFolderName == "resources" -> {
                clean = stripPackagePrefixIfAny(clean, destFolderName)
                if (clean.startsWith("files/resources/", ignoreCase = true)) {
                    clean = clean.substring("files/resources/".length)
                } else if (clean.equals("files/resources", ignoreCase = true) ||
                    clean.equals("resources", ignoreCase = true) ||
                    clean.equals("files", ignoreCase = true)
                ) {
                    return ""
                } else if (clean.startsWith("files/", ignoreCase = true)) {
                    clean = clean.substring("files/".length)
                }
                if (clean.startsWith("resources/", ignoreCase = true)) {
                    clean = clean.substring("resources/".length)
                }
            }

            destLower.endsWith("/files/extra") || destFolderName == "extra" -> {
                clean = stripPackagePrefixIfAny(clean, destFolderName)
                if (clean.startsWith("files/extra/", ignoreCase = true)) {
                    clean = clean.substring("files/extra/".length)
                } else if (clean.equals("files/extra", ignoreCase = true) ||
                    clean.equals("extra", ignoreCase = true) ||
                    clean.equals("files", ignoreCase = true)
                ) {
                    return ""
                } else if (clean.startsWith("files/", ignoreCase = true)) {
                    clean = clean.substring("files/".length)
                }
                if (clean.startsWith("extra/", ignoreCase = true)) {
                    clean = clean.substring("extra/".length)
                }
            }

            destFolderName == "files" -> {
                clean = stripPackagePrefixIfAny(clean, destFolderName)
                if (clean.equals("files", ignoreCase = true)) return ""
                if (clean.startsWith("files/", ignoreCase = true)) {
                    clean = clean.substring("files/".length)
                }
            }

            destFolderName == "data" && (destLower.endsWith("android/data") || destLower == "data") -> {
                // Destination is .../Android/data
                val hasPkg = KNOWN_LQ_PACKAGES.any {
                    clean.equals(it, ignoreCase = true) || clean.startsWith("$it/", ignoreCase = true)
                }
                if (!hasPkg) {
                    if (FILES_SUBDIR_PREFIXES.any { clean.startsWith(it, ignoreCase = true) }) {
                        clean = "com.garena.game.kgvn/files/$clean"
                    } else if (clean.startsWith("files/", ignoreCase = true)) {
                        clean = "com.garena.game.kgvn/$clean"
                    }
                }
            }

            KNOWN_LQ_PACKAGES.any { destFolderName == it } || destFolderName.contains(".") -> {
                clean = stripPackagePrefixIfAny(clean, destFolderName)
                if (clean.isEmpty()) return ""
                // If an archive starts directly with Resources/... or Extra/... without "files/", place it under files/
                if (!clean.startsWith("files/", ignoreCase = true) && !clean.equals("files", ignoreCase = true)) {
                    if (FILES_SUBDIR_PREFIXES.any {
                            clean.startsWith(it, ignoreCase = true) ||
                                clean.equals(it.trimEnd('/'), ignoreCase = true)
                        }
                    ) {
                        clean = "files/$clean"
                    }
                }
            }

            else -> {
                clean = stripPackagePrefixIfAny(clean, destFolderName)
            }
        }

        return clean.trim('/')
    }

    private fun stripPackagePrefixIfAny(path: String, destFolderName: String): String {
        val candidates = (KNOWN_LQ_PACKAGES + destFolderName).distinct()
        for (pkg in candidates) {
            if (pkg.isBlank()) continue
            if (path.equals(pkg, ignoreCase = true)) return ""
            if (path.startsWith("$pkg/", ignoreCase = true)) {
                return path.substring(pkg.length + 1)
            }
        }
        return path
    }

    private fun ensureDirectorySafe(dir: File) {
        if (dir.exists()) {
            if (dir.isDirectory) return
            dir.delete()
        }
        var curr = dir.parentFile
        while (curr != null && !curr.exists()) {
            curr = curr.parentFile
        }
        if (curr != null && curr.isFile) {
            curr.delete()
        }
        dir.mkdirs()
    }

    private fun prepareOutputFile(outFile: File) {
        val parent = outFile.parentFile
        if (parent != null) {
            ensureDirectorySafe(parent)
        }
        if (outFile.exists()) {
            if (outFile.isDirectory) {
                outFile.deleteRecursively()
            } else if (!outFile.canWrite()) {
                outFile.setWritable(true)
                outFile.delete()
            } else {
                // Deleting ensures clean length truncation & avoids stale permissions
                outFile.delete()
            }
        }
    }

    @PublishedApi
    internal fun isAllZero(buf: ByteArray): Boolean {
        for (b in buf) {
            if (b.toInt() != 0) return false
        }
        return true
    }

    @PublishedApi
    internal fun readFullyOrEof(input: InputStream, target: ByteArray): Int {
        var offset = 0
        while (offset < target.size) {
            val n = input.read(target, offset, target.size - offset)
            if (n < 0) return offset
            offset += n
        }
        return offset
    }

    @PublishedApi
    internal fun readExactBytes(input: InputStream, count: Int): ByteArray {
        val out = ByteArrayOutputStream(count)
        val buf = ByteArray(minOf(count, 8192).coerceAtLeast(1))
        var rem = count
        while (rem > 0) {
            val n = input.read(buf, 0, minOf(buf.size, rem))
            if (n < 0) break
            out.write(buf, 0, n)
            rem -= n
        }
        return out.toByteArray()
    }

    @PublishedApi
    internal fun skipPadding(input: InputStream, size: Long) {
        val mod = (size % BLOCK_SIZE).toInt()
        if (mod != 0) {
            skipFully(input, (BLOCK_SIZE - mod).toLong())
        }
    }

    @PublishedApi
    internal fun skipFully(input: InputStream, bytesToSkip: Long) {
        var rem = bytesToSkip
        val discard = ByteArray(8192)
        while (rem > 0L) {
            val skipped = input.skip(rem)
            if (skipped > 0L) {
                rem -= skipped
            } else {
                val n = input.read(discard, 0, minOf(discard.size.toLong(), rem).toInt())
                if (n < 0) break
                rem -= n
            }
        }
    }

    @PublishedApi
    internal fun parseTarSize(header: ByteArray): Long {
        val first = header[124].toInt() and 0xFF
        if ((first and 0x80) != 0) {
            var value = (first and 0x7F).toLong()
            for (i in 125 until 136) {
                value = (value shl 8) or (header[i].toInt() and 0xFF).toLong()
            }
            return value.coerceAtLeast(0L)
        }
        val sb = StringBuilder()
        for (i in 124 until 136) {
            val ch = header[i].toInt() and 0xFF
            if (ch == 0 || ch == ' '.code) {
                if (sb.isNotEmpty()) break
                continue
            }
            if (ch in '0'.code..'7'.code) {
                sb.append(ch.toChar())
            }
        }
        return if (sb.isEmpty()) 0L else sb.toString().toLongOrNull(8) ?: 0L
    }

    @PublishedApi
    internal fun parseUstarName(header: ByteArray): String {
        val name = extractNullTerminatedString(header, 0, 100)
        val prefix = extractNullTerminatedString(header, 345, 155)
        return if (prefix.isNotEmpty()) "$prefix/$name" else name
    }

    private fun extractNullTerminatedString(buf: ByteArray, offset: Int, length: Int): String {
        var end = offset
        val max = (offset + length).coerceAtMost(buf.size)
        while (end < max && buf[end].toInt() != 0) {
            end++
        }
        return String(buf, offset, end - offset, Charsets.UTF_8)
    }

    private data class PaxAttributes(
        val path: String? = null,
        val size: Long? = null
    )

    private fun parsePaxAttributes(paxText: String): PaxAttributes {
        var path: String? = null
        var size: Long? = null
        for (line in paxText.lineSequence()) {
            val pathIdx = line.indexOf(" path=")
            if (pathIdx >= 0) {
                path = line.substring(pathIdx + " path=".length).trimEnd('\n', '\r')
                continue
            }
            val sizeIdx = line.indexOf(" size=")
            if (sizeIdx >= 0) {
                val raw = line.substring(sizeIdx + " size=".length).trim()
                size = raw.toLongOrNull()
            }
        }
        return PaxAttributes(path = path, size = size)
    }

    @PublishedApi
    internal fun parsePaxPath(paxText: String): String? = parsePaxAttributes(paxText).path

    @PublishedApi
    internal class BoundedInputStream(
        private val delegate: InputStream,
        private var remaining: Long
    ) : InputStream() {
        fun remainingBytes(): Long = remaining

        override fun read(): Int {
            if (remaining <= 0L) return -1
            val b = delegate.read()
            if (b >= 0) remaining--
            return b
        }

        override fun read(b: ByteArray, off: Int, len: Int): Int {
            if (remaining <= 0L) return -1
            val toRead = minOf(len.toLong(), remaining).toInt()
            val n = delegate.read(b, off, toRead)
            if (n > 0) remaining -= n
            return n
        }
    }
}
