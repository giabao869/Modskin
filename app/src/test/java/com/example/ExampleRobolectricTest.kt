package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.data.BuiltInModCatalog
import com.example.data.ExecutionMethod
import com.example.data.MediaFireDownloader
import com.example.data.ModCategoryKey
import com.example.data.TarStreamExtractor
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.nio.charset.StandardCharsets
import java.util.Base64
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import kotlin.io.path.createTempDirectory
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

    @Test
    fun `read string from context`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val appName = context.getString(R.string.app_name)
        assertEquals("Pro Mod Skin", appName)
    }

    @Test
    fun `built in catalog exposes required packs and changelogs`() {
        assertTrue(BuiltInModCatalog.defaultPacks.isNotEmpty())
        assertEquals("0.zip", BuiltInModCatalog.fixUpdate0ZipPack.fileName)
        assertEquals("Resources.zip", BuiltInModCatalog.fixSkinResourcesPack.fileName)
        assertTrue(BuiltInModCatalog.changelogEntries.isNotEmpty())
    }

    @Test
    fun `execution method and category parsing fallback safely`() {
        assertEquals(ExecutionMethod.STANDARD_SAF, ExecutionMethod.fromRaw("UNKNOWN"))
        assertEquals(ExecutionMethod.SHIZUKU, ExecutionMethod.fromRaw("SHIZUKU"))
        assertEquals(ExecutionMethod.ADB_WIFI, ExecutionMethod.fromRaw("ADB_WIFI"))
        assertEquals(ModCategoryKey.SKIN_LQ, ModCategoryKey.fromRaw("INVALID"))
        assertEquals(ModCategoryKey.SKIN_CHE, ModCategoryKey.fromRaw("SKIN_CHE"))
    }

    @Test
    fun `mediafire extractor decodes data-scrambled-url and ignores dummy href`() {
        val directCdn = "https://download1592.mediafire.com/abc123token/pmf7krtx24d5kay/mod.tar"
        val encoded = Base64.getEncoder().encodeToString(directCdn.toByteArray(StandardCharsets.UTF_8))
        val scrambledHtml = """
            <html><body>
            <a id="downloadButton" href="#" data-scrambled-url="$encoded">Download</a>
            </body></html>
        """.trimIndent()
        assertEquals(directCdn, MediaFireDownloader.extractMediaFireDirectLinkFromHtml(scrambledHtml))

        val escapedHtml = """
            <script>var dl = "https:\/\/download2301.mediafire.com\/xyz\/0.zip";</script>
        """.trimIndent()
        assertEquals(
            "https://download2301.mediafire.com/xyz/0.zip",
            MediaFireDownloader.extractMediaFireDirectLinkFromHtml(escapedHtml)
        )

        val dummyHtml = """<a id="downloadButton" href="javascript:void(0)">Download</a>"""
        assertNull(MediaFireDownloader.extractMediaFireDirectLinkFromHtml(dummyHtml))
    }

    @Test
    fun `tar extractor strips nested prefixes maps bare Resources and blocks traversal`() {
        assertEquals(
            "files/Resources/test.bin",
            TarStreamExtractor.normalizeTargetRelativePath(
                "Android/data/com.garena.game.kgvn/files/Resources/test.bin",
                "/storage/emulated/0/Android/data/com.garena.game.kgvn"
            )
        )
        assertEquals(
            "Resources/test.bin",
            TarStreamExtractor.normalizeTargetRelativePath(
                "com.garena.game.kgvn/files/Resources/test.bin",
                "/storage/emulated/0/Android/data/com.garena.game.kgvn/files"
            )
        )
        assertEquals(
            "test.bin",
            TarStreamExtractor.normalizeTargetRelativePath(
                "files/Resources/test.bin",
                "/storage/emulated/0/Android/data/com.garena.game.kgvn/files/Resources"
            )
        )
        assertEquals(
            "files/Resources/AssetBundle/hero.bytes",
            TarStreamExtractor.normalizeTargetRelativePath(
                "Resources/AssetBundle/hero.bytes",
                "/storage/emulated/0/Android/data/com.garena.game.kgvn"
            )
        )
        assertEquals(
            "",
            TarStreamExtractor.normalizeTargetRelativePath(
                "../../etc/passwd",
                "com.garena.game.kgvn"
            )
        )
    }

    @Test
    fun `extractor handles tar file-dir conflicts and auto-detects zip format`() {
        val tempRoot = createTempDirectory("extractor_test").toFile()
        try {
            // 1. Conflicting directory where a file will be written in TAR extraction
            val conflictDir = File(tempRoot, "files/test.txt").apply { mkdirs() }
            assertTrue(conflictDir.isDirectory)

            val tarBytes = buildMinimalTar("com.garena.game.kgvn/files/test.txt", "hello-lq".toByteArray())
            val tarResult = TarStreamExtractor.extractArchiveStreamDetailed(
                rawStream = ByteArrayInputStream(tarBytes),
                destDir = tempRoot,
                destContextPath = "/storage/emulated/0/Android/data/com.garena.game.kgvn"
            )
            assertTrue(tarResult.success)
            assertEquals("TAR", tarResult.format)
            assertEquals(1, tarResult.extractedFiles)
            assertEquals("hello-lq", File(tempRoot, "files/test.txt").readText())

            // 2. ZIP stream auto-detected even through extractArchiveStreamDetailed
            val zipBytes = ByteArrayOutputStream().use { baos ->
                ZipOutputStream(baos).use { zos ->
                    zos.putNextEntry(ZipEntry("Resources/hero.txt"))
                    zos.write("allain".toByteArray())
                    zos.closeEntry()
                }
                baos.toByteArray()
            }
            val zipResult = TarStreamExtractor.extractArchiveStreamDetailed(
                rawStream = ByteArrayInputStream(zipBytes),
                destDir = tempRoot,
                destContextPath = "/storage/emulated/0/Android/data/com.garena.game.kgvn"
            )
            assertTrue(zipResult.success)
            assertEquals("ZIP", zipResult.format)
            assertEquals("allain", File(tempRoot, "files/Resources/hero.txt").readText())
        } finally {
            tempRoot.deleteRecursively()
        }
    }

    private fun buildMinimalTar(entryName: String, content: ByteArray): ByteArray {
        val out = ByteArrayOutputStream()
        val header = ByteArray(512)
        val nameBytes = entryName.toByteArray(StandardCharsets.UTF_8)
        System.arraycopy(nameBytes, 0, header, 0, nameBytes.size)
        val sizeOctal = content.size.toString(8).padStart(11, '0').toByteArray(StandardCharsets.US_ASCII)
        System.arraycopy(sizeOctal, 0, header, 124, 11)
        header[156] = '0'.code.toByte()
        out.write(header)
        out.write(content)
        val rem = (512 - (content.size % 512)) % 512
        if (rem > 0) out.write(ByteArray(rem))
        out.write(ByteArray(1024))
        return out.toByteArray()
    }
}
