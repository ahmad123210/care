package com.example

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import javax.xml.parsers.DocumentBuilderFactory

/** Keeps the English and Arabic string files in step. */
class StringResourcesTest {

    private fun load(dir: String): Map<String, String> {
        val file = File("src/main/res/$dir/strings.xml")
        assertTrue("missing ${file.absolutePath}", file.exists())
        val doc = DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(file)
        val nodes = doc.getElementsByTagName("string")
        return (0 until nodes.length).associate { i ->
            val n = nodes.item(i)
            n.attributes.getNamedItem("name").nodeValue to n.textContent
        }
    }

    private val placeholder = Regex("""%(\d+\$)?[sdf]""")

    @Test
    fun `every string exists in both languages`() {
        val en = load("values")
        val ar = load("values-ar")
        assertEquals("only in English", emptySet<String>(), en.keys - ar.keys)
        assertEquals("only in Arabic", emptySet<String>(), ar.keys - en.keys)
    }

    @Test
    fun `placeholders match between languages`() {
        val en = load("values")
        val ar = load("values-ar")
        val wrong = en.keys.intersect(ar.keys).filter { key ->
            placeholder.findAll(en.getValue(key)).map { it.value }.sorted().toList() !=
                placeholder.findAll(ar.getValue(key)).map { it.value }.sorted().toList()
        }
        assertEquals("placeholders differ", emptyList<String>(), wrong)
    }
}
