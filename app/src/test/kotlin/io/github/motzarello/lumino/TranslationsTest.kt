package io.github.motzarello.lumino

import java.io.File
import javax.xml.parsers.DocumentBuilderFactory
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.w3c.dom.Element

/** English is in `values`, every other language in a `values-*` folder with the same texts. */
class TranslationsTest {
    private val resources = File("src/main/res")
    private val english = texts(File(resources, "values"))
    private val translations = resources.listFiles().orEmpty()
        .filter { it.name.startsWith("values-") && File(it, "strings.xml").exists() }

    private fun texts(folder: File): Map<String, String> = folder.listFiles().orEmpty()
        .filter { it.name.startsWith("strings") }
        .flatMap { file ->
            val nodes = DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(file).getElementsByTagName("string")
            (0 until nodes.length).map { nodes.item(it) as Element }
        }
        .filter { it.getAttribute("translatable") != "false" }
        .associate { it.getAttribute("name") to it.textContent }

    @Test
    fun `every language has every text`() {
        assertTrue(translations.isNotEmpty())
        for (folder in translations) assertEquals(folder.name, english.keys, texts(folder).keys)
    }

    @Test
    fun `translations keep the values inside the texts`() {
        val value = Regex("""%\d\$[a-z]""")
        for (folder in translations) {
            for ((name, text) in texts(folder)) {
                fun values(from: String) = value.findAll(from).map { it.value }.sorted().toList()
                assertEquals("${folder.name} $name", values(english.getValue(name)), values(text))
            }
        }
    }
}
