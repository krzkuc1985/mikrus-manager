package dev.kkucharski.mikrusmanager.ui.settings

import org.junit.Assert.assertEquals
import org.junit.Test
import dev.kkucharski.mikrusmanager.domain.model.AppSettings

/**
 * Wyprzedzenia przypomnień o recyklingu: maksymalnie [AppSettings.MAX_REMINDERS] wartości,
 * bez duplikatów i w kolejności od największego wyprzedzenia.
 */
class ReminderLeadsTest {

    @Test
    fun `dodaje wyprzedzenie i sortuje malejaco`() {
        assertEquals(listOf(30, 5), nextReminderLeads(listOf(5), 30))
    }

    @Test
    fun `duplikat nie tworzy drugiego wpisu`() {
        assertEquals(listOf(5), nextReminderLeads(listOf(5), 5))
    }

    @Test
    fun `ujemne wyprzedzenie staje sie polnoca`() {
        assertEquals(listOf(0), nextReminderLeads(emptyList(), -5))
    }

    @Test
    fun `wyprzedzenie powyzej 12 godzin jest przycinane`() {
        assertEquals(listOf(12 * 60), nextReminderLeads(emptyList(), 10_000))
    }

    @Test
    fun `limit dwoch przypomnien jest pilnowany`() {
        val full = listOf(30, 5)
        assertEquals(full, nextReminderLeads(full, 60))
        assertEquals(2, nextReminderLeads(listOf(30), 60).size)
    }

    @Test
    fun `pusta lista przyjmuje pierwsze wyprzedzenie`() {
        assertEquals(listOf(15), nextReminderLeads(emptyList(), 15))
    }
}
