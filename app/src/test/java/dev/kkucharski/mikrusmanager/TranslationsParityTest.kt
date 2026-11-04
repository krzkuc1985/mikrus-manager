package dev.kkucharski.mikrusmanager

import java.io.File
import javax.xml.parsers.DocumentBuilderFactory
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.w3c.dom.Element

/**
 * Kontrakt tłumaczeń PL/EN.
 *
 * Pilnuje, żeby każdy tekst miał obie wersje i te same placeholdery (`%1$s`, `%2$d`).
 * Kolejność i typ placeholderów muszą się zgadzać — inaczej `String.format` może rzucić
 * wyjątkiem albo pokazać wartość w złym miejscu.
 */
class TranslationsParityTest {

    private val resourcesDir: File by lazy {
        listOf(
            File("src/main/res"),
            File("app/src/main/res"),
        ).firstOrNull { it.isDirectory }
            ?: error("Nie znaleziono katalogu res (uruchom test z katalogu modułu lub repo)")
    }

    private val pl: Element by lazy { parse(File(resourcesDir, "values/strings.xml")) }
    private val en: Element by lazy { parse(File(resourcesDir, "values-en/strings.xml")) }

    private val placeholder = Regex(
        "%(?:\\d+\\$)?[-#+ 0,(<]*\\d*(?:\\.\\d+)?[bBhHsScCdoxXeEfgGaAtT%n]",
    )

    @Test
    fun `kazdy tekst ma wersje polska i angielska`() {
        for (tag in listOf("string", "plurals", "string-array")) {
            assertEquals(
                "Zestaw zasobów <$tag> różni się między PL i EN",
                names(pl, tag),
                names(en, tag),
            )
        }
    }

    @Test
    fun `placeholdery w tekstach sa takie same`() {
        for (name in names(pl, "string").intersect(names(en, "string"))) {
            assertEquals(
                "Placeholdery w „$name” różnią się między PL i EN",
                placeholders(text(pl, "string", name)),
                placeholders(text(en, "string", name)),
            )
        }
    }

    @Test
    fun `placeholdery w pluralach sa takie same dla wspolnych form`() {
        for (name in names(pl, "plurals").intersect(names(en, "plurals"))) {
            val plForms = formTexts(pl, name)
            val enForms = formTexts(en, name)
            for (quantity in plForms.keys.intersect(enForms.keys)) {
                assertEquals(
                    "Placeholdery w „$name” [$quantity] różnią się między PL i EN",
                    placeholders(plForms.getValue(quantity)),
                    placeholders(enForms.getValue(quantity)),
                )
            }
        }
    }

    @Test
    fun `polskie plurale maja wszystkie wymagane formy`() {
        for (name in names(pl, "plurals")) {
            val quantities = formTexts(pl, name).keys
            for (required in listOf("one", "few", "many", "other")) {
                assertTrue(
                    "Polski plural „$name” nie ma formy $required: $quantities",
                    required in quantities,
                )
            }
        }
    }

    @Test
    fun `angielskie plurale maja forme one i other`() {
        for (name in names(en, "plurals")) {
            val quantities = formTexts(en, name).keys
            assertTrue("Angielski plural „$name” nie ma formy one", "one" in quantities)
            assertTrue("Angielski plural „$name” nie ma formy other", "other" in quantities)
        }
    }

    private fun parse(file: File): Element {
        require(file.isFile) { "Brak pliku ${file.absolutePath}" }
        return DocumentBuilderFactory.newInstance()
            .newDocumentBuilder()
            .parse(file)
            .documentElement
    }

    private fun names(root: Element, tag: String): Set<String> {
        val nodes = root.getElementsByTagName(tag)
        return buildSet {
            for (index in 0 until nodes.length) {
                val element = nodes.item(index) as? Element ?: continue
                val name = element.getAttribute("name")
                if (name.isNotBlank()) add(name)
            }
        }
    }

    private fun text(root: Element, tag: String, name: String): String {
        val nodes = root.getElementsByTagName(tag)
        for (index in 0 until nodes.length) {
            val element = nodes.item(index) as? Element ?: continue
            if (element.getAttribute("name") == name) return element.textContent.orEmpty()
        }
        return ""
    }

    private fun formTexts(root: Element, name: String): Map<String, String> {
        val nodes = root.getElementsByTagName("plurals")
        for (index in 0 until nodes.length) {
            val plural = nodes.item(index) as? Element ?: continue
            if (plural.getAttribute("name") != name) continue
            val items = plural.getElementsByTagName("item")
            return buildMap {
                for (itemIndex in 0 until items.length) {
                    val item = items.item(itemIndex) as? Element ?: continue
                    put(item.getAttribute("quantity"), item.textContent.orEmpty())
                }
            }
        }
        return emptyMap()
    }

    private fun placeholders(value: String): Set<String> =
        placeholder.findAll(value).map { it.value }.toSet()
}
