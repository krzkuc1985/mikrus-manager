package dev.kkucharski.mikrusmanager.data.parser

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * `/cloud` nie ma potwierdzonego, sztywnego schematu — parser czyta luźno i nie może się wywrócić
 * na śmieciach. Puste konto zwraca `[]`, więc brak danych jest normalnym przypadkiem.
 */
class CloudParserTest {

    @Test
    fun `puste i niepoprawne odpowiedzi daja pusta liste`() {
        assertTrue(CloudParser.parse(null).isEmpty())
        assertTrue(CloudParser.parse("").isEmpty())
        assertTrue(CloudParser.parse("   ").isEmpty())
        assertTrue(CloudParser.parse("to nie jest json").isEmpty())
    }

    @Test
    fun `json inny niz tablica jest ignorowany`() {
        assertTrue(CloudParser.parse("{}").isEmpty())
        assertTrue(CloudParser.parse("\"tekst\"").isEmpty())
        assertTrue(CloudParser.parse("null").isEmpty())
    }

    @Test
    fun `elementy inne niz obiekty sa pomijane`() {
        val services = CloudParser.parse("""[1, "x", null, true]""")
        assertTrue(services.isEmpty())
    }

    @Test
    fun `nazwa jest brana z name przed id`() {
        val service = CloudParser.parse(
            """[{"name":"Baza produkcyjna","id":"db-1","ram":"2GB"}]""",
        ).single()

        assertEquals("Baza produkcyjna", service.name)
        assertEquals("ram: 2GB", service.summary)
    }

    @Test
    fun `brak name korzysta z id service albo type`() {
        assertEquals(
            "db-1",
            CloudParser.parse("""[{"id":"db-1","service":"mysql"}]""").single().name,
        )
        assertEquals(
            "mysql",
            CloudParser.parse("""[{"service":"mysql","type":"database"}]""").single().name,
        )
        assertEquals(
            "database",
            CloudParser.parse("""[{"type":"database"}]""").single().name,
        )
    }

    @Test
    fun `podsumowanie zawiera pozostale skalarne pola`() {
        val service = CloudParser.parse(
            """[{"name":"VPS","ram":"2GB","disk":"25GB","region":"PL"}]""",
        ).single()

        assertTrue(service.summary!!.contains("ram: 2GB"))
        assertTrue(service.summary!!.contains("disk: 25GB"))
        assertTrue(service.summary!!.contains("region: PL"))
    }

    @Test
    fun `pola uzyte jako nazwa nie trafiaja do podsumowania`() {
        val service = CloudParser.parse(
            """[{"name":"VPS","id":"x","service":"s","type":"t"}]""",
        ).single()

        assertNull(service.summary)
    }

    @Test
    fun `obiekt bez nazwy i bez opisu jest tolerowany`() {
        val service = CloudParser.parse("""[{"unknown":null}]""").single()
        assertEquals("", service.name)
        assertNull(service.summary)
    }

    @Test
    fun `zagniezdzone obiekty nie trafiaja do opisu`() {
        val service = CloudParser.parse(
            """[{"name":"VPS","meta":{"a":1},"ram":"1GB"}]""",
        ).single()

        assertEquals("ram: 1GB", service.summary)
    }
}
