package com.dirtymangotini.babybook

import com.dirtymangotini.babybook.core.packs.PackCodec
import com.dirtymangotini.babybook.core.packs.PackValidator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class PackAssetsTest {
    private fun assetsDir(): File {
        val candidates = listOf(
            File("src/main/assets/packs"),
            File("app/src/main/assets/packs"),
        )
        return candidates.firstOrNull { it.isDirectory }
            ?: error("pack assets directory not found")
    }

    @Test
    fun bundledPacksValidate() {
        val dirs = assetsDir().listFiles { file -> file.isDirectory }?.sortedBy { it.name }.orEmpty()
        assertEquals(listOf("uk-eng", "usa"), dirs.map { it.name })
        dirs.forEach { dir ->
            val pack = PackCodec.decode(File(dir, "pack.json").readText(Charsets.UTF_8))
            PackValidator.validateOrThrow(pack)
            assertEquals(dir.name, pack.id)
        }
    }

    @Test
    fun packsKeepSafetyCopyAndSourceDatesInData() {
        val dirs = assetsDir().listFiles { file -> file.isDirectory }?.sortedBy { it.name }.orEmpty()
        assertTrue(dirs.isNotEmpty())
        dirs.forEach { dir ->
            val pack = PackCodec.decode(File(dir, "pack.json").readText(Charsets.UTF_8))
            assertTrue("${pack.id} needs sources", pack.sources.isNotEmpty())
            pack.sources.forEach { source ->
                assertTrue("${pack.id} source ${source.id} needs a source date", source.sourceDate.isNotBlank())
                assertTrue("${pack.id} source ${source.id} needs a review date", source.reviewDate.isNotBlank())
            }
            assertTrue("${pack.id} needs emergency copy", pack.emergency.wording.isNotEmpty())
            assertTrue("${pack.id} needs an export disclaimer", pack.export.disclaimer.isNotEmpty())
            (pack.reviews + pack.immunisations + pack.screening).forEach { item ->
                assertTrue("${pack.id} item ${item.id} needs a review date", item.reviewDate.isNotBlank())
            }
            pack.growth.charts.forEach { chart ->
                val id = chart.id.lowercase()
                assertFalse("${pack.id} chart id must not mention uk-who", id.contains("uk-who"))
                assertFalse("${pack.id} chart id must not mention uk1990", id.contains("uk1990"))
            }
        }
        val uk = PackCodec.decode(File(assetsDir(), "uk-eng/pack.json").readText(Charsets.UTF_8))
        assertTrue(
            "uk pack needs the who banner",
            uk.growth.banner.values.any { it.contains("who", ignoreCase = true) && it.contains("uk-who", ignoreCase = true) },
        )
    }
}
