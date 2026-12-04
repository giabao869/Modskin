package com.example.data

import android.content.Context
import android.util.Base64
import java.io.ByteArrayOutputStream
import java.io.EOFException
import java.io.File
import java.io.InputStream
import java.io.OutputStream
import java.math.BigInteger
import java.net.InetSocketAddress
import java.net.Socket
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.security.KeyFactory
import java.security.KeyPair
import java.security.KeyPairGenerator
import java.security.PrivateKey
import java.security.Signature
import java.security.interfaces.RSAPublicKey
import java.security.spec.PKCS8EncodedKeySpec
import java.security.spec.X509EncodedKeySpec
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

data class AdbConnectionResult(
    val connected: Boolean,
    val message: String,
    val shellIdentity: String? = null
)

class AdbWifiClient(private val appContext: Context) {

    suspend fun connectAndVerify(host: String, port: Int): AdbConnectionResult =
        withContext(Dispatchers.IO) {
            val cleanHost = host.trim().ifEmpty { "127.0.0.1" }
            if (port !in 1..65535) {
                return@withContext AdbConnectionResult(
                    connected = false,
                    message = "Cổng ADB không hợp lệ ($port). Hãy nhập số từ 1 đến 65535."
                )
            }
            try {
                openSession(cleanHost, port).use { session ->
                    val idOut = session.runShell("id").trim()
                    AdbConnectionResult(
                        connected = true,
                        message = "Đã kết nối & xác thực ADB WiFi ($cleanHost:$port).",
                        shellIdentity = idOut.ifBlank { "shell" }
                    )
                }
            } catch (e: Exception) {
                AdbConnectionResult(
                    connected = false,
                    message = e.localizedMessage
                        ?: "Không kết nối được ADB WiFi tại $cleanHost:$port."
                )
            }
        }

    suspend fun resolveAutoTargetDirectory(
        host: String,
        port: Int,
        packageName: String
    ): Result<String> = withContext(Dispatchers.IO) {
        try {
            openSession(host, port).use { session ->
                val target = "/storage/emulated/0/Android/data/$packageName"
                val androidData = "/storage/emulated/0/Android/data"
                val cmd =
                    "if [ -d ${shQuote(target)} ]; then echo ${shQuote(target)}; " +
                        "elif [ -d ${shQuote(androidData)} ]; then echo ${shQuote(androidData)}; " +
                        "else echo '/storage/emulated/0'; fi"
                val resolved = session.runShell(cmd).trim().lineSequence().lastOrNull().orEmpty()
                Result.success(resolved.ifBlank { target })
            }
        } catch (t: Throwable) {
            Result.failure(t)
        }
    }

    suspend fun listDirectory(
        host: String,
        port: Int,
        path: String
    ): Result<Pair<String, List<RemoteDirEntry>>> = withContext(Dispatchers.IO) {
        try {
            openSession(host, port).use { session ->
                val cleanPath = path.trim().ifEmpty { "/storage/emulated/0/Android/data" }
                val cmd =
                    "P=${shQuote(cleanPath)}; " +
                        "if [ ! -d \"\$P\" ]; then echo 'ERR|NOT_DIR'; exit 0; fi; " +
                        "for f in \"\$P\"/* \"\$P\"/.*; do " +
                        "b=\"\${f##*/}\"; " +
                        "[ \"\$b\" = '.' ] || [ \"\$b\" = '..' ] || [ ! -e \"\$f\" ] && continue; " +
                        "if [ -d \"\$f\" ]; then echo \"D|0|\$b\"; " +
                        "else sz=\$(stat -c %s \"\$f\" 2>/dev/null || echo 0); echo \"F|\$sz|\$b\"; fi; " +
                        "done"
                val output = session.runShell(cmd)
                if (output.lines().any { it.trim() == "ERR|NOT_DIR" }) {
                    return@withContext Result.failure(
                        IllegalStateException("Thư mục không tồn tại hoặc chưa được tạo: $cleanPath")
                    )
                }
                val base = cleanPath.trimEnd('/').ifEmpty { "/" }
                val entries = output.lineSequence()
                    .mapNotNull { line ->
                        val parts = line.split('|', limit = 3)
                        if (parts.size < 3) return@mapNotNull null
                        val isDir = parts[0] == "D"
                        val size = parts[1].toLongOrNull() ?: 0L
                        val name = parts[2].trimEnd('\r')
                        if (name.isEmpty()) return@mapNotNull null
                        val full = if (base == "/") "/$name" else "$base/$name"
                        RemoteDirEntry(
                            name = name,
                            pathOrUri = full,
                            isDirectory = isDir,
                            sizeBytes = size
                        )
                    }
                    .sortedWith(compareBy<RemoteDirEntry>({ !it.isDirectory }, { it.name.lowercase() }))
                    .toList()
                Result.success(cleanPath to entries)
            }
        } catch (t: Throwable) {
            Result.failure(t)
        }
    }

    suspend fun extractZip(
        host: String,
        port: Int,
        zipFilePath: String,
        destDirPath: String,
        cleanModDirsFirst: Boolean = false
    ): BridgeActionResult = extractArchiveSmart(
        host = host,
        port = port,
        archivePath = zipFilePath,
        destDirPath = destDirPath,
        cleanModDirsFirst = cleanModDirsFirst,
        title = "ADB WiFi"
    )

    suspend fun extractTar(
        host: String,
        port: Int,
        tarFilePath: String,
        destDirPath: String,
        cleanModDirsFirst: Boolean = true
    ): BridgeActionResult = extractArchiveSmart(
        host = host,
        port = port,
        archivePath = tarFilePath,
        destDirPath = destDirPath,
        cleanModDirsFirst = cleanModDirsFirst,
        title = "FIX AUTO PRO (ADB WiFi)"
    )

    private suspend fun extractArchiveSmart(
        host: String,
        port: Int,
        archivePath: String,
        destDirPath: String,
        cleanModDirsFirst: Boolean,
        title: String
    ): BridgeActionResult = withContext(Dispatchers.IO) {
        try {
            openSession(host, port, commandTimeoutMs = LONG_COMMAND_TIMEOUT_MS).use { session ->
                val cleanCmd = if (cleanModDirsFirst) {
                    "for R in ${shQuote(destDirPath)} ${shQuote("$destDirPath/files")}; do " +
                        "[ -d \"\$R\" ] || continue; " +
                        "for T in Cache Temp ShaderCache CustomSkin Mod; do " +
                        "[ -e \"\$R/\$T\" ] && rm -rf \"\$R/\$T\"; " +
                        "done; " +
                        "done; "
                } else {
                    ""
                }

                // Auto-detect PK (ZIP) vs TAR, align target root so Android/data/com.garena.game.kgvn never nests
                val cmd =
                    "A=${shQuote(archivePath)}; D=${shQuote(destDirPath)}; " +
                        "if [ ! -f \"\$A\" ] || [ ! -s \"\$A\" ]; then echo 'ERR_NO_FILE'; exit 1; fi; " +
                        "mkdir -p \"\$D\" || { echo 'ERR_MKDIR'; exit 2; }; " +
                        cleanCmd +
                        "HDR=\$(head -c 2 \"\$A\" 2>/dev/null); " +
                        "if [ \"\$HDR\" = 'PK' ]; then " +
                        "SAMPLE=\$(unzip -l \"\$A\" 2>/dev/null | head -n 20); " +
                        "TARGET=\"\$D\"; " +
                        "case \"\$D\" in " +
                        "  */com.garena.game.kgvn|*/com.garena.game.kgtw|*/com.ngame.allstar.eu) " +
                        "    if echo \"\$SAMPLE\" | grep -qiE '(Android/data/com\\.garena|Android/data/com\\.ngame)'; then TARGET='/storage/emulated/0'; " +
                        "    elif echo \"\$SAMPLE\" | grep -qiE '(^|[[:space:]])(\\./)?(com\\.garena\\.game\\.kgvn|com\\.garena\\.game\\.kgtw|com\\.ngame\\.allstar\\.eu)/'; then TARGET='/storage/emulated/0/Android/data'; " +
                        "    elif ! echo \"\$SAMPLE\" | grep -qiE '(^|[[:space:]])(\\./)?files/' && echo \"\$SAMPLE\" | grep -qiE '(^|[[:space:]])(\\./)?(Resources|Extra)/'; then TARGET=\"\$D/files\"; mkdir -p \"\$TARGET\"; " +
                        "    fi ;; " +
                        "esac; " +
                        "echo \"INFO_TARGET:\$TARGET\"; " +
                        "if command -v unzip >/dev/null 2>&1; then unzip -o \"\$A\" -d \"\$TARGET\" 2>&1 | tail -n 8 && echo 'OK_ARCHIVE'; " +
                        "else toybox unzip -o \"\$A\" -d \"\$TARGET\" 2>&1 | tail -n 8 && echo 'OK_ARCHIVE'; fi; " +
                        "else " +
                        "SAMPLE=\$(tar -tf \"\$A\" 2>/dev/null | head -n 15); " +
                        "TARGET=\"\$D\"; " +
                        "case \"\$D\" in " +
                        "  */com.garena.game.kgvn|*/com.garena.game.kgtw|*/com.ngame.allstar.eu) " +
                        "    if echo \"\$SAMPLE\" | grep -qiE 'Android/data/(com\\.garena|com\\.ngame)'; then TARGET='/storage/emulated/0'; " +
                        "    elif echo \"\$SAMPLE\" | grep -qiE '^(\\./)?(com\\.garena\\.game\\.kgvn|com\\.garena\\.game\\.kgtw|com\\.ngame\\.allstar\\.eu)/'; then TARGET='/storage/emulated/0/Android/data'; " +
                        "    elif ! echo \"\$SAMPLE\" | grep -qiE '^(\\./)?files/' && echo \"\$SAMPLE\" | grep -qiE '^(\\./)?(Resources|Extra)/'; then TARGET=\"\$D/files\"; mkdir -p \"\$TARGET\"; " +
                        "    fi ;; " +
                        "esac; " +
                        "echo \"INFO_TARGET:\$TARGET\"; " +
                        "if command -v tar >/dev/null 2>&1; then tar -xf \"\$A\" -C \"\$TARGET\" 2>&1 | tail -n 8 && echo 'OK_ARCHIVE'; " +
                        "else toybox tar -xf \"\$A\" -C \"\$TARGET\" 2>&1 | tail -n 8 && echo 'OK_ARCHIVE'; fi; " +
                        "fi"

                val output = session.runShell(cmd)
                val ok = output.contains("OK_ARCHIVE")
                val targetLine = output.lines().firstOrNull { it.startsWith("INFO_TARGET:") }
                    ?.removePrefix("INFO_TARGET:")
                    ?.trim()
                    ?: destDirPath
                val lines = output.lines().filter { it.isNotBlank() && !it.startsWith("INFO_TARGET:") }.takeLast(8)
                if (ok) {
                    BridgeActionResult(
                        success = true,
                        summary = "$title đã giải nén & nạp gói tệp trực tiếp vào $targetLine.",
                        logs = listOf("Nguồn: $archivePath", "Đích thực tế: $targetLine") + lines
                    )
                } else {
                    val reason = when {
                        output.contains("ERR_NO_FILE") -> "Không tìm thấy tệp hoặc tệp bị rỗng tại $archivePath."
                        output.contains("ERR_MKDIR") -> "Không thể tạo thư mục đích $destDirPath."
                        output.contains("No space", ignoreCase = true) -> "Bộ nhớ máy đã đầy."
                        else -> "$title chưa giải nén được tệp vào $destDirPath."
                    }
                    BridgeActionResult(
                        success = false,
                        summary = reason,
                        logs = lines.ifEmpty { listOf("Kiểm tra kết nối ADB hoặc đường dẫn tệp.") }
                    )
                }
            }
        } catch (t: Throwable) {
            BridgeActionResult(
                success = false,
                summary = t.localizedMessage ?: "Lỗi thực thi ADB WiFi.",
                logs = emptyList()
            )
        }
    }

    suspend fun deletePath(host: String, port: Int, targetPath: String): BridgeActionResult =
        withContext(Dispatchers.IO) {
            val normalized = targetPath.trimEnd('/')
            if (normalized in PROTECTED_PATHS) {
                return@withContext BridgeActionResult(
                    success = false,
                    summary = "Từ chối xóa thư mục hệ thống được bảo vệ.",
                    logs = emptyList()
                )
            }
            try {
                openSession(host, port).use { session ->
                    val out = session.runShell("rm -rf ${shQuote(normalized)} && echo 'DELETED_OK'")
                    val ok = out.contains("DELETED_OK")
                    BridgeActionResult(
                        success = ok,
                        summary = if (ok) "ADB WiFi đã xóa: $normalized" else "Không xóa được $normalized",
                        logs = out.lines().filter { it.isNotBlank() }.take(6)
                    )
                }
            } catch (t: Throwable) {
                BridgeActionResult(
                    success = false,
                    summary = t.localizedMessage ?: "Lỗi xóa qua ADB WiFi.",
                    logs = emptyList()
                )
            }
        }

    suspend fun deleteMatchingSubdirs(
        host: String,
        port: Int,
        baseDirPath: String,
        targetFolderNames: Set<String>,
        actionLabel: String
    ): BridgeActionResult = withContext(Dispatchers.IO) {
        try {
            openSession(host, port).use { session ->
                val loweredTargets = targetFolderNames.joinToString(" ") { shQuote(it.lowercase()) }
                val cmd =
                    "COUNT=0; " +
                        "for R in ${shQuote(baseDirPath)} ${shQuote("$baseDirPath/files")} ${shQuote("$baseDirPath/files/Resources")}; do " +
                        "[ -d \"\$R\" ] || continue; " +
                        "for C in \"\$R\"/*; do " +
                        "[ -e \"\$C\" ] || continue; " +
                        "N=\$(echo \"\${C##*/}\" | tr 'A-Z' 'a-z'); " +
                        "for T in $loweredTargets; do " +
                        "if [ \"\$N\" = \"\$T\" ]; then rm -rf \"\$C\" && COUNT=\$((COUNT+1)) && echo \"DEL:\$C\"; fi; " +
                        "done; " +
                        "done; " +
                        "done; " +
                        "echo \"TOTAL:\$COUNT\""
                val out = session.runShell(cmd)
                val deletedLine = out.lines().firstOrNull { it.startsWith("TOTAL:") }
                val count = deletedLine?.removePrefix("TOTAL:")?.trim()?.toIntOrNull() ?: 0
                val deletedPaths = out.lines().filter { it.startsWith("DEL:") }.map { it.removePrefix("DEL:") }
                BridgeActionResult(
                    success = true,
                    summary = if (count > 0) {
                        "ADB WiFi đã dọn $count thư mục để $actionLabel."
                    } else {
                        "Không tìm thấy thư mục cần $actionLabel trong $baseDirPath."
                    },
                    logs = deletedPaths.ifEmpty { listOf("Đã kiểm tra $baseDirPath") }
                )
            }
        } catch (t: Throwable) {
            BridgeActionResult(
                success = false,
                summary = t.localizedMessage ?: "Lỗi ADB WiFi khi $actionLabel.",
                logs = emptyList()
            )
        }
    }

    private fun openSession(
        host: String,
        port: Int,
        commandTimeoutMs: Int = COMMAND_TIMEOUT_MS
    ): AdbTcpSession {
        val cleanHost = host.trim().ifEmpty { "127.0.0.1" }
        val socket = Socket()
        try {
            socket.connect(InetSocketAddress(cleanHost, port), CONNECT_TIMEOUT_MS)
            socket.soTimeout = AUTH_TIMEOUT_MS
            val session = AdbTcpSession(socket, loadOrCreateKeyPair())
            session.handshake()
            socket.soTimeout = commandTimeoutMs
            return session
        } catch (t: Throwable) {
            runCatching { socket.close() }
            throw IllegalStateException(mapSocketError(cleanHost, port, t), t)
        }
    }

    private fun mapSocketError(host: String, port: Int, t: Throwable): String {
        val raw = t.message.orEmpty()
        return when {
            raw.contains("ECONNREFUSED", ignoreCase = true) ->
                "Cổng $host:$port từ chối kết nối. Hãy bật Gỡ lỗi không dây (Wireless Debugging) và nhập đúng cổng đang mở."
            raw.contains("timeout", ignoreCase = true) || raw.contains("Timed out", ignoreCase = true) ->
                "Hết thời gian chờ ADB tại $host:$port. Nếu hộp thoại \"Cho phép gỡ lỗi\" hiện ra, hãy bấm Cho phép rồi thử lại."
            else -> t.localizedMessage ?: "Không thể kết nối ADB WiFi tới $host:$port."
        }
    }

    private fun loadOrCreateKeyPair(): KeyPair {
        val dir = File(appContext.filesDir, "adb_keys").apply { mkdirs() }
        val privFile = File(dir, "adbkey.pk8")
        val pubFile = File(dir, "adbkey.x509")
        if (privFile.exists() && pubFile.exists()) {
            try {
                val kf = KeyFactory.getInstance("RSA")
                val priv = kf.generatePrivate(PKCS8EncodedKeySpec(privFile.readBytes()))
                val pub = kf.generatePublic(X509EncodedKeySpec(pubFile.readBytes()))
                return KeyPair(pub, priv)
            } catch (_: Throwable) {
                // Regenerate if corrupt
            }
        }
        val kpg = KeyPairGenerator.getInstance("RSA")
        kpg.initialize(2048)
        val kp = kpg.generateKeyPair()
        privFile.writeBytes(kp.private.encoded)
        pubFile.writeBytes(kp.public.encoded)
        return kp
    }

    private fun shQuote(value: String): String {
        return "'" + value.replace("'", "'\\''") + "'"
    }

    private class AdbTcpSession(
        private val socket: Socket,
        private val keyPair: KeyPair
    ) : AutoCloseable {

        private val input: InputStream = socket.getInputStream()
        private val output: OutputStream = socket.getOutputStream()
        private var maxPayload = 4096
        private var nextLocalId = 1

        fun handshake() {
            val banner = "host::features=shell_v2,cmd\u0000".toByteArray(Charsets.UTF_8)
            writePacket(CMD_CNXN, ADB_VERSION, MAX_DATA, banner)

            var sentSignature = false
            while (true) {
                val pkt = readPacket()
                when (pkt.command) {
                    CMD_AUTH -> {
                        if (pkt.arg0 == AUTH_TOKEN) {
                            if (!sentSignature) {
                                sentSignature = true
                                val sig = signAdbToken(keyPair.private, pkt.payload)
                                writePacket(CMD_AUTH, AUTH_SIGNATURE, 0, sig)
                            } else {
                                val pubPayload = encodeAndroidRsaPublicKey(keyPair.public as RSAPublicKey)
                                writePacket(CMD_AUTH, AUTH_RSAPUBLICKEY, 0, pubPayload)
                            }
                        }
                    }
                    CMD_CNXN -> {
                        maxPayload = pkt.arg1.coerceAtLeast(4096)
                        return
                    }
                    else -> throw IllegalStateException("Phản hồi ADB không mong đợi: 0x${pkt.command.toString(16)}")
                }
            }
        }

        fun runShell(command: String): String {
            val localId = nextLocalId++
            val dest = "shell:$command\u0000".toByteArray(Charsets.UTF_8)
            writePacket(CMD_OPEN, localId, 0, dest)

            var remoteId = 0
            val outBuffer = ByteArrayOutputStream()
            while (true) {
                val pkt = readPacket()
                when (pkt.command) {
                    CMD_OKAY -> {
                        if (pkt.arg1 == localId) {
                            remoteId = pkt.arg0
                        }
                    }
                    CMD_WRTE -> {
                        if (pkt.arg1 == localId) {
                            if (pkt.payload.isNotEmpty()) {
                                outBuffer.write(pkt.payload)
                            }
                            if (remoteId != 0) {
                                writePacket(CMD_OKAY, localId, remoteId, ByteArray(0))
                            }
                        }
                    }
                    CMD_CLSE -> {
                        if (pkt.arg1 == localId) {
                            if (remoteId != 0) {
                                writePacket(CMD_CLSE, localId, remoteId, ByteArray(0))
                            }
                            return outBuffer.toString(Charsets.UTF_8.name())
                        }
                    }
                }
            }
        }

        private fun writePacket(command: Int, arg0: Int, arg1: Int, payload: ByteArray) {
            val header = ByteBuffer.allocate(24).order(ByteOrder.LITTLE_ENDIAN)
            header.putInt(command)
            header.putInt(arg0)
            header.putInt(arg1)
            header.putInt(payload.size)
            header.putInt(checksum(payload))
            header.putInt(command xor -1)
            output.write(header.array())
            if (payload.isNotEmpty()) {
                output.write(payload)
            }
            output.flush()
        }

        private fun readPacket(): AdbPacket {
            val headerBytes = readExact(24)
            val buf = ByteBuffer.wrap(headerBytes).order(ByteOrder.LITTLE_ENDIAN)
            val command = buf.int
            val arg0 = buf.int
            val arg1 = buf.int
            val dataLen = buf.int
            buf.int // checksum
            buf.int // magic
            val payload = if (dataLen > 0) readExact(dataLen) else ByteArray(0)
            return AdbPacket(command, arg0, arg1, payload)
        }

        private fun readExact(length: Int): ByteArray {
            val data = ByteArray(length)
            var offset = 0
            while (offset < length) {
                val read = input.read(data, offset, length - offset)
                if (read < 0) throw EOFException("Kết nối ADB đã đóng.")
                offset += read
            }
            return data
        }

        private fun checksum(data: ByteArray): Int {
            var sum = 0
            for (b in data) {
                sum += (b.toInt() and 0xFF)
            }
            return sum
        }

        private fun signAdbToken(privateKey: PrivateKey, token: ByteArray): ByteArray {
            val digestInfo = ByteArray(SHA1_DIGEST_INFO_PREFIX.size + token.size)
            System.arraycopy(SHA1_DIGEST_INFO_PREFIX, 0, digestInfo, 0, SHA1_DIGEST_INFO_PREFIX.size)
            System.arraycopy(token, 0, digestInfo, SHA1_DIGEST_INFO_PREFIX.size, token.size)
            val sig = Signature.getInstance("NONEwithRSA")
            sig.initSign(privateKey)
            sig.update(digestInfo)
            return sig.sign()
        }

        private fun encodeAndroidRsaPublicKey(publicKey: RSAPublicKey): ByteArray {
            val modulus = publicKey.modulus
            val numWords = 64 // 2048 bits / 32 bits
            val r = BigInteger.valueOf(2).pow(32)
            val n0inv = r.subtract(modulus.modInverse(r)).toInt()
            val rr = BigInteger.valueOf(2).pow(numWords * 32 * 2).mod(modulus)

            val buf = ByteBuffer.allocate(524).order(ByteOrder.LITTLE_ENDIAN)
            buf.putInt(numWords)
            buf.putInt(n0inv)
            putLittleEndianWords(buf, modulus, numWords)
            putLittleEndianWords(buf, rr, numWords)
            buf.putInt(publicKey.publicExponent.toInt())

            val b64 = Base64.encodeToString(buf.array(), Base64.NO_WRAP)
            return "$b64 ProModSkin\u0000".toByteArray(Charsets.UTF_8)
        }

        private fun putLittleEndianWords(buf: ByteBuffer, value: BigInteger, words: Int) {
            var rem = value
            val mask = BigInteger.valueOf(0xFFFFFFFFL)
            for (i in 0 until words) {
                buf.putInt(rem.and(mask).toInt())
                rem = rem.shiftRight(32)
            }
        }

        override fun close() {
            runCatching { socket.close() }
        }
    }

    private data class AdbPacket(
        val command: Int,
        val arg0: Int,
        val arg1: Int,
        val payload: ByteArray
    )

    companion object {
        private const val CONNECT_TIMEOUT_MS = 3000
        private const val AUTH_TIMEOUT_MS = 20000
        private const val COMMAND_TIMEOUT_MS = 30000
        private const val LONG_COMMAND_TIMEOUT_MS = 300000

        private const val ADB_VERSION = 0x01000000
        private const val MAX_DATA = 256 * 1024

        private const val CMD_CNXN = 0x4e584e43
        private const val CMD_AUTH = 0x48545541
        private const val CMD_OPEN = 0x4e45504f
        private const val CMD_OKAY = 0x59414b4f
        private const val CMD_CLSE = 0x45534c43
        private const val CMD_WRTE = 0x45545257

        private const val AUTH_TOKEN = 1
        private const val AUTH_SIGNATURE = 2
        private const val AUTH_RSAPUBLICKEY = 3

        private val SHA1_DIGEST_INFO_PREFIX = byteArrayOf(
            0x30, 0x21, 0x30, 0x09, 0x06, 0x05, 0x2b, 0x0e,
            0x03, 0x02, 0x1a, 0x05, 0x00, 0x04, 0x14
        )

        private val PROTECTED_PATHS = setOf(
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
