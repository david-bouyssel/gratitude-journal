package io.github.davidbouyssel.gratitude

import androidx.core.os.LocaleListCompat
import io.github.davidbouyssel.gratitude.settings.AppLanguage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.w3c.dom.Element
import java.io.File
import javax.xml.parsers.DocumentBuilderFactory

/** Every text must exist in every language, with the same variable parts. */
@RunWith(RobolectricTestRunner::class)
class TranslationsTest {
    private val resources = File("src/main/res")
    private val placeholder = Regex("%(\\d+\\$)?[ds]")

    private fun elements(path: String, tag: String): List<Element> {
        val nodes = DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(File(resources, path)).getElementsByTagName(tag)
        return List(nodes.length) { nodes.item(it) as Element }
    }

    /** Texts by name; the forms of a plural are named "name/quantity". */
    private fun texts(folder: String): Map<String, String> {
        val file = "$folder/strings.xml"
        val strings = elements(file, "string")
            .filter { it.getAttribute("translatable") != "false" }
            .associate { it.getAttribute("name") to it.textContent }
        val plurals = elements(file, "item").associate {
            "${(it.parentNode as Element).getAttribute("name")}/${it.getAttribute("quantity")}" to it.textContent
        }
        return strings + plurals
    }

    private val english = texts("values")
    private val folders = AppLanguage.entries.drop(1).associateWith { "values-${it.tag.substringBefore('-')}" }

    @Test
    fun `every text is translated in every language`() {
        for ((language, folder) in folders) {
            val names = texts(folder).keys.map { it.substringBefore('/') }.toSet()
            assertEquals("$language", english.keys.map { it.substringBefore('/') }.toSet(), names)
            val other = english.keys.filter { it.endsWith("/other") }
            assertTrue("$language", texts(folder).keys.containsAll(other))
            assertEquals("$language", emptyList<String>(), texts(folder).filterValues { it.isBlank() }.keys.toList())
        }
    }

    @Test
    fun `variable parts are the same in every language`() {
        for ((language, folder) in folders) {
            for ((name, text) in texts(folder)) {
                val reference = english[name] ?: english.getValue(name.substringBefore('/') + "/other")
                assertEquals("$language $name", parts(reference), parts(text))
                // A stray percent sign would crash the screen that shows it.
                assertEquals("$language $name", placeholder.findAll(text).count(), text.count { it == '%' })
            }
        }
    }

    private fun parts(text: String) = placeholder.findAll(text).map { it.value }.sorted().toList()

    @Test
    fun `the app, the phone settings and the translation files offer the same languages`() {
        val offered = AppLanguage.entries.map { it.tag }
        assertEquals(offered, elements("xml/locales_config.xml", "locale").map { it.getAttribute("android:name") })
        val translated = resources.listFiles { file -> File(file, "strings.xml").exists() }!!.map { it.name }
        assertEquals((folders.values + "values").toSet(), translated.toSet())
    }

    @Test
    fun `the chosen language is recognized whatever its variant`() {
        for (language in AppLanguage.entries) {
            assertEquals(language, AppLanguage.of(LocaleListCompat.forLanguageTags(language.tag)))
        }
        assertEquals(AppLanguage.CHINESE, AppLanguage.of(LocaleListCompat.forLanguageTags("zh-Hans-CN")))
        assertNull(AppLanguage.of(LocaleListCompat.getEmptyLocaleList()))
    }
}
