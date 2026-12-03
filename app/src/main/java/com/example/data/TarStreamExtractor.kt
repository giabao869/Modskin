package com.example.data

import java.io.BufferedInputStream
import java.io.ByteArrayOutputStream
import java.io.EOFException
import java.io.File
import java.io.FileOutputStream
import java.io.InputStream
import java.util.zip.GZIPInputStream

object TarStreamExtractor {

    private const val BLOCK_SIZE = 512

    fun extractStreamToDirectory(
        rawStream: InputStream,
        destDir: File,
        onProgress: ((extractedFiles: Int, bytesWritten: Long) -> Unit)? = null
    ): Int {
        if (!destDir.exists() && !destDir.mkdirs()) {
            return -2
        }
        val buffered = BufferedInputStream(rawStream, 64 * 1024)
        buffered.mark(2)
        val b0 = buffered.read()
        val b1 = buffered.read()
        buffered.reset()

        val tarInput: InputStream = if (b0 == 0x1f && b1 == 0x8b) {
            GZIPInputStream(buffered, 64 * 1024)
        } else {
            buffered
        }

        val canonicalDest = destDir.canonicalPath
        val destFolderName = destDir.name
        val header = ByteArray(BLOCK_SIZE)
        val copyBuffer = ByteArray(64 * 1024)

        var pendingLongName: String? = null
        var pendingPaxPath: String? = null
        var extractedFiles = 0
        var totalWritten = 0L

        while (true) {
            val readHeader = readFullyOrEof(tarInput, header)
            if (readHeader == 0) break
            if (readHeader < BLOCK_SIZE) throw EOFException("Tiêu đề TAR bị cắt ngang.")

            if (isAllZero(header)) {
                break
            }

            val typeFlag = header[156].toInt().toChar()
            val entrySize = parseTarSize(header)
            val rawName = parseUstarName(header)

            when (typeFlag) {
                'L' -> {
                    val data = readExactBytes(tarInput, entrySize.toInt().coerceAtLeast(0))
                    skipPadding(tarInput, entrySize)
                    pendingLongName = data.toString(Charsets.UTF_8).trimEnd('\u0000', '\n', '\r')
                    continue
                }
                'x' -> {
                    val data = readExactBytes(tarInput, entrySize.toInt().coerceAtLeast(0))
                    skipPadding(tarInput, entrySize)
                    pendingPaxPath = parsePaxPath(data.toString(Charsets.UTF_8)) ?: pendingPaxPath
                    continue
                }
                'g', 'K', 'M', 'V' -> {
                    skipFully(tarInput, entrySize)
                    skipPadding(tarInput, entrySize)
                    continue
                }
            }

            val resolvedName = (pendingPaxPath ?: pendingLongName ?: rawName)
            pendingLongName = null
            pendingPaxPath = null

            val normalized = normalizeTargetRelativePath(resolvedName, destFolderName)
            if (normalized.isEmpty()) {
                skipFully(tarInput, entrySize)
                skipPadding(tarInput, entrySize)
                continue
            }

            val outFile = File(destDir, normalized)
            val canonicalOut = outFile.canonicalPath
            if (!canonicalOut.startsWith(canonicalDest + File.separator) && canonicalOut != canonicalDest) {
                skipFully(tarInput, entrySize)
                skipPadding(tarInput, entrySize)
                continue
            }

            if (typeFlag == '5' || resolvedName.endsWith('/')) {
                outFile.mkdirs()
                skipFully(tarInput, entrySize)
                skipPadding(tarInput, entrySize)
            } else if (typeFlag == '0' || typeFlag == '\u0000' || typeFlag == '7') {
                outFile.parentFile?.mkdirs()
                FileOutputStream(outFile).use { fos ->
                    var remaining = entrySize
                    while (remaining > 0L) {
                        val toRead = minOf(remaining, copyBuffer.size.toLong()).toInt()
                        val n = tarInput.read(copyBuffer, 0, toRead)
                        if (n < 0) throw EOFException("Dữ liệu tệp trong TAR bị thiếu.")
                        fos.write(copyBuffer, 0, n)
                        remaining -= n
                        totalWritten += n
                    }
                }
                skipPadding(tarInput, entrySize)
                extractedFiles++
                onProgress?.invoke(extractedFiles, totalWritten)
            } else {
                skipFully(tarInput, entrySize)
                skipPadding(tarInput, entrySize)
            }
        }
        return extractedFiles
    }

    fun iterateTarEntries(
        rawStream: InputStream,
        onEntry: (relativePath: String, isDirectory: Boolean, size: Long, entryStream: InputStream?) -> Unit
    ) {
        val buffered = BufferedInputStream(rawStream, 64 * 1024)
        buffered.mark(2)
        val b0 = buffered.read()
        val b1 = buffered.read()
        buffered.reset()

        val tarInput: InputStream = if (b0 == 0x1f && b1 == 0x8b) {
            GZIPInputStream(buffered, 64 * 1024)
        } else {
            buffered
        }

        val header = ByteArray(BLOCK_SIZE)
        var pendingLongName: String? = null
        var pendingPaxPath: String? = null

        while (true) {
            val readHeader = readFullyOrEof(tarInput, header)
            if (readHeader == 0 || isAllZero(header)) break
            if (readHeader < BLOCK_SIZE) throw EOFException("Tiêu đề TAR bị cắt ngang.")

            val typeFlag = header[156].toInt().toChar()
            val entrySize = parseTarSize(header)
            val rawName = parseUstarName(header)

            when (typeFlag) {
                'L' -> {
                    val data = readExactBytes(tarInput, entrySize.toInt().coerceAtLeast(0))
                    skipPadding(tarInput, entrySize)
                    pendingLongName = data.toString(Charsets.UTF_8).trimEnd('\u0000', '\n', '\r')
                    continue
                }
                'x' -> {
                    val data = readExactBytes(tarInput, entrySize.toInt().coerceAtLeast(0))
                    skipPadding(tarInput, entrySize)
                    pendingPaxPath = parsePaxPath(data.toString(Charsets.UTF_8)) ?: pendingPaxPath
                    continue
                }
                'g', 'K', 'M', 'V' -> {
                    skipFully(tarInput, entrySize)
                    skipPadding(tarInput, entrySize)
                    continue
                }
            }

            val resolvedName = pendingPaxPath ?: pendingLongName ?: rawName
            pendingLongName = null
            pendingPaxPath = null

            val clean = resolvedName.trim('/').replace('\\', '/')
                .removePrefix("./")
            if (clean.isEmpty() || clean.contains("..")) {
                skipFully(tarInput, entrySize)
                skipPadding(tarInput, entrySize)
                continue
            }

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

    fun normalizeTargetRelativePath(rawName: String, destFolderName: String): String {
        var clean = rawName.trim().replace('\\', '/').trimStart('/')
        while (clean.startsWith("./")) {
            clean = clean.removePrefix("./")
        }
        clean = clean.trimEnd('/')
        if (clean.isEmpty() || clean.contains("..")) return ""
        if (destFolderName.equals("com.garena.game.kgvn", ignoreCase = true) &&
            clean.startsWith("com.garena.game.kgvn/", ignoreCase = true)
        ) {
            clean = clean.substringAfter('/')
        }
        if (destFolderName.equals("files", ignoreCase = true) &&
            clean.startsWith("files/", ignoreCase = true)
        ) {
            clean = clean.substringAfter('/')
        }
        return clean.trim('/')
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

    @PublishedApi
    internal fun parsePaxPath(paxText: String): String? {
        for (line in paxText.lineSequence()) {
            val idx = line.indexOf(" path=")
            if (idx >= 0) {
                return line.substring(idx + " path=".length).trimEnd('\n', '\r')
            }
        }
        return null
    }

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
