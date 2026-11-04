package dev.kkucharski.mikrusmanager.widget

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test
import dev.kkucharski.mikrusmanager.domain.model.WidgetAmfetaminaState

/**
 * Cache pierścieni trzyma bitmapy pod kluczami tekstowymi. Testujemy same klucze, bo **pomyłka klucza
 * jest tu realnym błędem widocznym dla użytkownika** (np. procent RAM narysowany na pierścieniu dysku
 * albo piorun amfetaminy ze starego stanu), a bitmapy w testach JVM i tak nie powstaną (wymagają Androida).
 */
class WidgetGaugeRendererTest {

    @Test
    fun `ten sam pierscien daje ten sam klucz`() {
        assertEquals(
            "bez tego cache nigdy nie trafi",
            WidgetGaugeRenderer.keyDisk(37),
            WidgetGaugeRenderer.keyDisk(37),
        )
    }

    @Test
    fun `klucz RAM rozroznia stan amfetaminy`() {
        assertFalse(
            "ten sam procent z innym stanem amfetaminy musi mieć inny klucz — inaczej pierścień pokaże stary piorun",
            WidgetGaugeRenderer.keyRam(42, WidgetAmfetaminaState.ACTIVE) ==
                WidgetGaugeRenderer.keyRam(42, WidgetAmfetaminaState.READY),
        )
    }

    @Test
    fun `klucze roznych pierscieni sie nie mieszaja`() {
        val keys = setOf(
            WidgetGaugeRenderer.keyRam(50, WidgetAmfetaminaState.READY),
            WidgetGaugeRenderer.keyDisk(50),
            WidgetGaugeRenderer.keyStorage(50),
        )

        assertEquals("ten sam procent w różnych pierścieniach nie może dać tego samego klucza", 3, keys.size)
    }

    @Test
    fun `brak danych nie myli sie z zerem procent`() {
        assertFalse(WidgetGaugeRenderer.keyDisk(null) == WidgetGaugeRenderer.keyDisk(0))
        assertFalse(
            WidgetGaugeRenderer.keyRam(null, WidgetAmfetaminaState.READY) ==
                WidgetGaugeRenderer.keyRam(0, WidgetAmfetaminaState.READY),
        )
        assertFalse(WidgetGaugeRenderer.keyStorage(null) == WidgetGaugeRenderer.keyStorage(0))
    }

    @Test
    fun `klucz amfetaminy zaokragla ulamek do procenta`() {
        assertEquals(
            "różnica mniejsza niż 1% (3,6°) to dla oka ten sam obrazek",
            WidgetGaugeRenderer.keyAmfetamina(WidgetAmfetaminaState.COOLDOWN, 0.734f),
            WidgetGaugeRenderer.keyAmfetamina(WidgetAmfetaminaState.COOLDOWN, 0.7341f),
        )
        assertFalse(
            "pełny pierścień (brak ułamka) to inny obrazek niż 99%",
            WidgetGaugeRenderer.keyAmfetamina(WidgetAmfetaminaState.ACTIVE, null) ==
                WidgetGaugeRenderer.keyAmfetamina(WidgetAmfetaminaState.ACTIVE, 0.99f),
        )
    }
}
