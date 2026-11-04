package dev.kkucharski.mikrusmanager

import java.time.Instant
import java.time.ZoneOffset
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import dev.kkucharski.mikrusmanager.data.parser.AmfetaminaCalculator

/**
 * Stan amfetaminy z API (`/info`): `amfetamina_active`, `amfetamina_until`, `amfetamina_available_at`.
 * Wartości w teście pochodzą z realnej odpowiedzi API (2026-10-16, serwer xavier657).
 */
class AmfetaminaApiTest {

    private val activeUntil = "2026-10-16 11:25"
    private val availableAt = "2026-10-16 16:54"

    @Test
    fun `aktywna - stan i znaczniki wprost z API`() {
        val now = AmfetaminaCalculator.parsePanelEpochMs("2026-10-16 11:00")!!
        val status = AmfetaminaCalculator.fromApi("TAK", activeUntil, availableAt, now = now)!!

        assertTrue(status.isActive)
        assertFalse(status.canActivate)
        assertTrue(status.fromApi)
        assertEquals(
            AmfetaminaCalculator.parsePanelEpochMs(activeUntil),
            status.activeUntilEpochMs,
        )
        assertEquals(
            AmfetaminaCalculator.parsePanelEpochMs(availableAt),
            status.nextAvailableEpochMs,
        )
    }

    @Test
    fun `cooldown wyliczony z dwoch znacznikow to 6 godzin`() {
        val now = AmfetaminaCalculator.parsePanelEpochMs("2026-10-16 11:00")!!
        val status = AmfetaminaCalculator.fromApi("TAK", activeUntil, availableAt, now = now)!!

        // 16:54 - 11:25 + 30 min = 5 h 59 min → zaokrąglone do 6 h (bez oglądania się na Mikrus PRO).
        assertEquals(6, status.cooldownHours)
    }

    @Test
    fun `nieaktywna bez cooldownu - mozna uruchomic od razu`() {
        val now = AmfetaminaCalculator.parsePanelEpochMs("2026-10-16 20:00")!!
        val status = AmfetaminaCalculator.fromApi("NIE", "", "", now = now)!!

        assertFalse(status.isActive)
        assertTrue(status.canActivate)
        assertNull(status.activeUntilEpochMs)
        assertNull(status.nextAvailableEpochMs)
    }

    @Test
    fun `nieaktywna w cooldownie - znacznik available_at z przyszlosci`() {
        val now = AmfetaminaCalculator.parsePanelEpochMs("2026-10-16 12:00")!!
        val status = AmfetaminaCalculator.fromApi("NIE", "", availableAt, now = now)!!

        assertFalse(status.isActive)
        assertFalse(status.canActivate)
        assertEquals(
            AmfetaminaCalculator.parsePanelEpochMs(availableAt),
            status.nextAvailableEpochMs,
        )
    }

    @Test
    fun `po uplywie cooldownu mozna uruchomic ponownie`() {
        val now = AmfetaminaCalculator.parsePanelEpochMs("2026-10-16 17:00")!!
        val status = AmfetaminaCalculator.fromApi("NIE", "", availableAt, now = now)!!

        assertFalse(status.isActive)
        assertTrue(status.canActivate)
    }

    @Test
    fun `brak pola w odpowiedzi - null, zeby uzyc sciezki awaryjnej z logow`() {
        assertNull(AmfetaminaCalculator.fromApi(active = null, until = "", availableAt = ""))
    }

    @Test
    fun `daty API bez sekund sa parsowane jako UTC`() {
        val ms = AmfetaminaCalculator.parsePanelEpochMs(availableAt)
        assertNotNull(ms)
        val utc = Instant.ofEpochMilli(ms!!).atZone(ZoneOffset.UTC)
        assertEquals(16, utc.hour)
        assertEquals(54, utc.minute)
    }

    @Test
    fun `parser przyjmuje tez format z sekundami`() {
        assertEquals(
            AmfetaminaCalculator.parsePanelEpochMs("2026-10-16 16:54:00"),
            AmfetaminaCalculator.parsePanelEpochMs("2026-10-16 16:54"),
        )
    }

    @Test
    fun `logi sa w UTC a daty API tez w UTC (2026-10-22)`() {
        // Realne dane 2026-10-22: aktywacja 07:46 UTC → `amfetamina_until` 08:17 UTC.
        val logMs = AmfetaminaCalculator.parseEpochMs("2026-10-22 07:46:30")!!
        val untilMs = AmfetaminaCalculator.parsePanelEpochMs("2026-10-22 08:17")!!

        val minutes = (untilMs - logMs) / 60_000L
        assertTrue("oczekiwano ~30 min, jest $minutes", minutes in 30..31)
    }

    @Test
    fun `biezace API podaje amfetamine w UTC`() {
        val now = AmfetaminaCalculator.parseEpochMs("2026-10-22 07:50:00")!!
        val status = AmfetaminaCalculator.fromApi(
            "TAK",
            "2026-10-22 08:17",
            "2026-10-22 13:46",
            now = now,
        )!!

        assertTrue(status.isActive)
        assertEquals(
            AmfetaminaCalculator.parseEpochMs("2026-10-22 08:17:00"),
            status.activeUntilEpochMs,
        )
        assertEquals(
            AmfetaminaCalculator.parseEpochMs("2026-10-22 13:46:00"),
            status.nextAvailableEpochMs,
        )
        assertEquals(6, status.cooldownHours)
    }

    @Test
    fun `starsze API z czasem lokalnym nadal jest rozpoznawane`() {
        // 2026-10-16 API podawało czas Warszawy: log 08:54:48 UTC → until 11:25 lokalnie (09:25 UTC).
        val now = AmfetaminaCalculator.parseEpochMs("2026-10-16 08:54:48")!!
        val status = AmfetaminaCalculator.fromApi(
            "TAK",
            "2026-10-16 11:25",
            "2026-10-16 16:54",
            now = now,
        )!!

        assertEquals(
            AmfetaminaCalculator.parseEpochMs("2026-10-16 09:25:00"),
            status.activeUntilEpochMs,
        )
        assertEquals(
            AmfetaminaCalculator.parseEpochMs("2026-10-16 14:54:00"),
            status.nextAvailableEpochMs,
        )
    }

    @Test
    fun `at przelicza liczniki bez sieci`() {
        val start = AmfetaminaCalculator.parsePanelEpochMs("2026-10-16 11:00")!!
        val status = AmfetaminaCalculator.fromApi("TAK", activeUntil, availableAt, now = start)!!

        // 10 min później: nadal aktywna.
        val later = status.at(AmfetaminaCalculator.parsePanelEpochMs("2026-10-16 11:10")!!)
        assertTrue(later.isActive)
        assertFalse(later.canActivate)

        // Po zakończeniu działania: nieaktywna, ale jeszcze cooldown.
        val after = status.at(AmfetaminaCalculator.parsePanelEpochMs("2026-10-16 11:40")!!)
        assertFalse(after.isActive)
        assertFalse(after.canActivate)

        // Po cooldownie: można uruchomić.
        val ready = status.at(AmfetaminaCalculator.parsePanelEpochMs("2026-10-16 17:10")!!)
        assertFalse(ready.isActive)
        assertTrue(ready.canActivate)
    }
}
