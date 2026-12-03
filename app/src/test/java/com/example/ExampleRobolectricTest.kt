package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.data.BuiltInModCatalog
import com.example.data.ExecutionMethod
import com.example.data.ModCategoryKey
import com.example.data.TarStreamExtractor
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.nio.charset.StandardCharsets
import org.junit.Assert.assertEquals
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
        assertEquals(ModCategoryKey.SKIN_CO_BAN, ModCategoryKey.fromRaw("INVALID"))
        assertEquals(ModCategoryKey.TUY_BIEN_BAN_DO, ModCategoryKey.fromRaw("TUY_BIEN_BAN_DO"))
    }

    @Test
    fun `tar extractor strips nested package prefix and blocks traversal`() {
        assertEquals(
            "files/Resources/test.bin",
            TarStreamExtractor.normalizeTargetRelativePath(
                "./com.garena.game.kgvn/files/Resources/test.bin",
                "com.garena.game.kgvn"
            )
        )
        assertEquals(
            "",
            TarStreamExtractor.normalizeTargetRelativePath(
                "../../etc/passwd",
                "com.garena.game.kgvn"
            )
        )

        val tarBytes = buildMinimalTar("com.garena.game.kgvn/files/test.txt", "ok".toByteArray())
        val extracted = mutableListOf<String>()
        TarStreamExtractor.iterateTarEntries(ByteArrayInputStream(tarBytes)) { path, isDir, size, _ ->
            if (!isDir) extracted.add("$path:$size")
        }
        assertEquals(listOf("com.garena.game.kgvn/files/test.txt:2"), extracted)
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
