package dev.kkucharski.mikrusmanager

import java.io.File
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Kontrakt formatu zasobu `recycling_days`.
 *
 * `RecyclingServer.daysLeft` jest **Stringiem** (tak przychodzi ze źródła `recykling.txt`),
 * więc zasób musi używać `%s`. Wcześniej miał `%1$d` i przy niepustej liście ekran
 * Recyklingu wywalał się wyjątkiem `IllegalFormatConversionException: d != java.lang.String`
 * (crash 2026-10-21, `StartScreen.kt` → `stringResource(R.string.recycling_days, it)`).
 */
class RecyclingStringsTest {

    @Test
    fun `recycling_days accepts text, not only numbers`() {
        val file = listOf(
            File("src/main/res/values/strings.xml"),
            File("app/src/main/res/values/strings.xml"),
        ).firstOrNull { it.exists() }
            ?: error("Nie znaleziono strings.xml (uruchom test z katalogu modułu lub repo)")

        val line = file.readLines().firstOrNull { it.contains("name=\"recycling_days\"") }
            ?: error("Brak zasobu recycling_days w ${file.absolutePath}")

        assertFalse("recycling_days nie może używać %d — daysLeft jest Stringiem: $line", line.contains("%1\$d"))
        assertTrue("recycling_days powinno używać %1\$s: $line", line.contains("%1\$s"))
    }
}
