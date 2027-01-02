package com.dirtymangotini.babybook

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.w3c.dom.Element
import java.io.File
import javax.xml.parsers.DocumentBuilderFactory

class StringsParityTest {
    private fun resDir(): File {
        val candidates = listOf(
            File("src/main/res"),
            File("app/src/main/res"),
        )
        return candidates.firstOrNull { it.isDirectory } ?: error("res directory not found")
    }

    private fun readStrings(file: File): Map<String, String> {
        val doc = DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(file)
        val nodes = doc.getElementsByTagName("string")
        val result = LinkedHashMap<String, String>()
        for (i in 0 until nodes.length) {
            val element = nodes.item(i) as Element
            val name = element.getAttribute("name")
            assertTrue("duplicate string $name in ${file.path}", result.put(name, element.textContent) == null)
        }
        return result
    }

    private fun readLocale(dirName: String): Map<String, String> {
        val result = LinkedHashMap<String, String>()
        val main = File(resDir(), "$dirName/strings.xml")
        result.putAll(readStrings(main))
        val extra = File(resDir(), "$dirName/strings_sync.xml")
        if (extra.isFile) {
            readStrings(extra).forEach { (name, value) ->
                assertTrue("duplicate string $name across $dirName files", result.put(name, value) == null)
            }
        }
        return result
    }

    private fun placeholders(value: String): List<String> =
        Regex("%(\\d+)\\$[sd]").findAll(value).map { it.value }.toList()

    @Test
    fun everyLanguageHasEveryStringWithMatchingPlaceholders() {
        val base = readLocale("values")
        val sync = File(resDir(), "values/strings_sync.xml")
        assertTrue("missing carer sharing strings", sync.isFile)
        assertTrue(readStrings(sync).keys.any { it == "sync_merge_rule" })
        assertTrue(base.size > 400)
        val localeDirs = listOf("values-en-rUS", "values-es", "values-fr", "values-de", "values-pl", "values-ur", "values-ar")
        localeDirs.forEach { dirName ->
            val file = File(resDir(), "$dirName/strings.xml")
            assertTrue("missing locale file $dirName", file.isFile)
            val syncFile = File(resDir(), "$dirName/strings_sync.xml")
            assertTrue("missing carer sharing strings in $dirName", syncFile.isFile)
            val strings = readLocale(dirName)
            assertEquals("$dirName key set differs", base.keys, strings.keys)
            strings.forEach { (key, value) ->
                assertTrue("$dirName $key is blank", value.isNotBlank())
                assertEquals("$dirName $key placeholder mismatch", placeholders(base.getValue(key)), placeholders(value))
                assertTrue("$dirName $key contains an unescaped ascii apostrophe", !value.contains("'"))
            }
        }
        base.forEach { (key, value) ->
            assertTrue("$key is blank", value.isNotBlank())
            assertTrue("$key contains an unescaped ascii apostrophe", !value.contains("'"))
        }
    }
}
