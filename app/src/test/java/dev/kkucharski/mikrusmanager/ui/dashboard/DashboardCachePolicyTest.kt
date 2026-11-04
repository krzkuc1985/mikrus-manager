package dev.kkucharski.mikrusmanager.ui.dashboard

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DashboardCachePolicyTest {

    private val now = 1_800_000_000_000L
    private val hour = 60L * 60L * 1000L

    @Test
    fun `cache jest uzywalny do 24 godzin`() {
        assertTrue(DashboardCachePolicy.isUsable(now - hour, now))
        assertTrue(DashboardCachePolicy.isUsable(now - 23 * hour, now))
        assertTrue(DashboardCachePolicy.isUsable(now, now))
    }

    @Test
    fun `starszy niz 24 godziny jest traktowany jak brak cache`() {
        assertFalse(DashboardCachePolicy.isUsable(now - 24 * hour - 1, now))
        assertFalse(DashboardCachePolicy.isUsable(now - 48 * hour, now))
    }

    @Test
    fun `brak znacznika czasu oznacza brak cache`() {
        assertFalse(DashboardCachePolicy.isUsable(null, now))
        assertFalse(DashboardCachePolicy.isUsable(0L, now))
    }

    @Test
    fun `etykiete cache pokazujemy po 60 sekundach`() {
        assertFalse(DashboardCachePolicy.showsCacheLabel(true, now - 59_000L, now))
        assertTrue(DashboardCachePolicy.showsCacheLabel(true, now - 61_000L, now))
    }

    @Test
    fun `etykieta cache wymaga flagi i znacznika czasu`() {
        assertFalse(DashboardCachePolicy.showsCacheLabel(false, now - hour, now))
        assertFalse(DashboardCachePolicy.showsCacheLabel(true, null, now))
    }
}
