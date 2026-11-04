package dev.kkucharski.mikrusmanager

import java.util.Calendar
import org.junit.Assert.assertEquals
import org.junit.Test
import dev.kkucharski.mikrusmanager.worker.RecyclingWork

class RecyclingReminderTest {

    private fun at(hour: Int, minute: Int): Long = Calendar.getInstance().apply {
        set(2026, Calendar.OCTOBER, 6, hour, minute, 0)
        set(Calendar.MILLISECOND, 0)
    }.timeInMillis

    @Test
    fun `lead 5 minutes from 22_00 is 1h55m`() {
        val delay = RecyclingWork.millisUntilNextReminder(5, at(22, 0))
        assertEquals(115L * 60_000L, delay)
    }

    @Test
    fun `lead 5 minutes just after target goes to next day`() {
        val delay = RecyclingWork.millisUntilNextReminder(5, at(23, 59))
        assertEquals(1436L * 60_000L, delay)
    }

    @Test
    fun `lead 0 at 23_30 is 30 minutes`() {
        val delay = RecyclingWork.millisUntilNextReminder(0, at(23, 30))
        assertEquals(30L * 60_000L, delay)
    }

    @Test
    fun `lead 5 exactly at 23_55 fires immediately`() {
        assertEquals(0L, RecyclingWork.millisUntilNextReminder(5, at(23, 55)))
    }

    @Test
    fun `lead 0 at 23_59 is one minute to midnight`() {
        assertEquals(60_000L, RecyclingWork.millisUntilNextReminder(0, at(23, 59)))
    }
}
