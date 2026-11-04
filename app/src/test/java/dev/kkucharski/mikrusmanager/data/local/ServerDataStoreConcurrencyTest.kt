package dev.kkucharski.mikrusmanager.data.local

import java.util.concurrent.ConcurrentLinkedQueue
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import dev.kkucharski.mikrusmanager.data.remote.dto.ServerInfoDto
import dev.kkucharski.mikrusmanager.data.remote.dto.ServerSummaryDto
import dev.kkucharski.mikrusmanager.data.remote.dto.StatsDto
import dev.kkucharski.mikrusmanager.testing.FakeSharedPreferences
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Testy współbieżności [ServerDataStore].
 *
 * `SharedPreferences` jest tu zastąpione wątkowo bezpiecznym fake'iem, więc testy działają
 * na JVM, bez Androida, bez API i bez nowych bibliotek.
 */
class ServerDataStoreConcurrencyTest {

    private val fp = "fp-A"

    @Test(timeout = 60_000)
    fun `100 rownoleglych putInfo i putStats nie gubi danych`() {
        val store = ServerDataStore(FakeSharedPreferences())
        val tasks = buildList {
            repeat(100) { i ->
                add { store.putInfo("srv1", info(i), fp) }
                add { store.putStats("srv1", stats(i), fp) }
            }
        }

        runConcurrently(tasks)

        val data = store.get("srv1")
        assertNotNull("Brak /info po równoległych zapisach", data?.infoFor(fp))
        assertNotNull("Brak /stats po równoległych zapisach", data?.statsFor(fp))
    }

    @Test(timeout = 60_000)
    fun `rownolegle putSummary putInfo i putStats zachowuje wszystkie sekcje`() {
        val store = ServerDataStore(FakeSharedPreferences())
        val tasks = buildList {
            repeat(60) { i ->
                add { store.putSummary("srv1", summary(i), fp) }
                add { store.putInfo("srv1", info(i), fp) }
                add { store.putStats("srv1", stats(i), fp) }
            }
        }

        runConcurrently(tasks)

        val data = store.get("srv1")
        assertNotNull("Brak summary", data?.summaryFor(fp))
        assertNotNull("Brak info", data?.infoFor(fp))
        assertNotNull("Brak stats", data?.statsFor(fp))
    }

    @Test(timeout = 60_000)
    fun `rownoczesne update invalidate i remove nie psuja cache ani prefs`() {
        val prefs = FakeSharedPreferences()
        val store = ServerDataStore(prefs)
        store.putInfo("srv1", info(0), fp)
        store.putStats("srv1", stats(0), fp)

        val tasks = buildList {
            repeat(40) { i ->
                add { store.putInfo("srv1", info(i), fp) }
                add { store.putStats("srv1", stats(i), fp) }
                add { store.invalidate("srv1") }
            }
            repeat(10) { add { store.remove("srv1") } }
        }

        runConcurrently(tasks)

        // Cache musi być identyczny z tym, co leży w SharedPreferences.
        val fromCache = store.get("srv1")
        val fromPrefs = ServerDataStore(prefs).get("srv1")
        assertEquals(fromCache, fromPrefs)
    }

    @Test(timeout = 60_000)
    fun `rownolegle zapisy roznych serwerow nie mieszaja danych`() {
        val store = ServerDataStore(FakeSharedPreferences())
        val servers = (1..20).map { "srv$it" }
        val tasks = buildList {
            servers.forEach { srv ->
                repeat(20) { i ->
                    add { store.putInfo(srv, info(i), fp) }
                    add { store.putStats(srv, stats(i), fp) }
                }
            }
        }

        runConcurrently(tasks)

        servers.forEach { srv ->
            val data = store.get(srv)
            assertNotNull("Brak info dla $srv", data?.infoFor(fp))
            assertNotNull("Brak stats dla $srv", data?.statsFor(fp))
            assertEquals(srv, data?.srv)
        }
    }

    @Test
    fun `odczyt bezposrednio po zapisie zwraca te sama wartosc`() {
        val store = ServerDataStore(FakeSharedPreferences())
        val info = info(7)
        val stats = stats(7)

        store.putInfo("srv1", info, fp)
        store.putStats("srv1", stats, fp)

        assertEquals(info, store.get("srv1")?.infoFor(fp))
        assertEquals(stats, store.get("srv1")?.statsFor(fp))
    }

    @Test
    fun `cache pamieciowy jest zgodny z SharedPreferences`() {
        val prefs = FakeSharedPreferences()
        val store = ServerDataStore(prefs)
        store.putInfo("srv1", info(1), fp)
        store.putStats("srv1", stats(1), fp)
        store.putSummary("srv1", summary(1), fp)

        val fresh = ServerDataStore(prefs).get("srv1")
        assertEquals(store.get("srv1"), fresh)
        assertEquals("srv1", fresh?.srv)
    }

    @Test
    fun `remove usuwa wpis z cache i prefs`() {
        val prefs = FakeSharedPreferences()
        val store = ServerDataStore(prefs)
        store.putInfo("srv1", info(1), fp)
        store.remove("srv1")

        assertNull(store.get("srv1"))
        assertNull(ServerDataStore(prefs).get("srv1"))
        assertTrue(store.all().isEmpty())
    }

    @Test
    fun `fingerprint kazdej sekcji jest niezalezny`() {
        val store = ServerDataStore(FakeSharedPreferences())
        store.putInfo("srv1", info(1), "FP-INFO")
        store.putStats("srv1", stats(1), "FP-STATS")
        store.putSummary("srv1", summary(1), "FP-SUMMARY")

        val data = store.get("srv1")!!
        assertEquals("FP-INFO", data.infoFingerprint)
        assertEquals("FP-STATS", data.statsFingerprint)
        assertEquals("FP-SUMMARY", data.summaryFingerprint)

        assertNotNull(data.infoFor("FP-INFO"))
        assertNull(data.infoFor("FP-STATS"))
        assertNotNull(data.statsFor("FP-STATS"))
        assertNull(data.statsFor("FP-INFO"))
        assertNotNull(data.summaryFor("FP-SUMMARY"))
        assertNull(data.summaryFor("FP-INFO"))

        // Aktualizacja /info nie może zmienić odcisku /stats ani /serwery.
        store.putInfo("srv1", info(2), "FP-INFO-2")
        val after = store.get("srv1")!!
        assertEquals("FP-INFO-2", after.infoFingerprint)
        assertEquals("FP-STATS", after.statsFingerprint)
        assertEquals("FP-SUMMARY", after.summaryFingerprint)
        assertNotNull(after.statsFor("FP-STATS"))
    }

    @Test
    fun `wpis bez fingerprintu nie jest zwracany dla zadnego klucza`() {
        val data = ServerData(
            srv = "srv1",
            info = info(1),
            stats = stats(1),
            summary = summary(1),
        )

        assertNull(data.infoFor("FP-A"))
        assertNull(data.statsFor("FP-A"))
        assertNull(data.summaryFor("FP-A"))
        assertNull(data.infoFor(null))
    }

    @Test
    fun `invalidate czyci fingerprinty info i stats ale zostawia summary`() {
        val store = ServerDataStore(FakeSharedPreferences())
        store.putInfo("srv1", info(1), "FP-A")
        store.putStats("srv1", stats(1), "FP-A")
        store.putSummary("srv1", summary(1), "FP-A")

        store.invalidate("srv1")

        val data = store.get("srv1")!!
        assertNull(data.infoFor("FP-A"))
        assertNull(data.statsFor("FP-A"))
        assertNull(data.infoFingerprint)
        assertNull(data.statsFingerprint)
        assertNotNull(data.summaryFor("FP-A"))
    }

    private fun runConcurrently(tasks: List<() -> Unit>) {
        val pool = Executors.newFixedThreadPool(8)
        val start = CountDownLatch(1)
        val done = CountDownLatch(tasks.size)
        val errors = ConcurrentLinkedQueue<Throwable>()

        tasks.forEach { task ->
            pool.execute {
                try {
                    start.await()
                    task()
                } catch (t: Throwable) {
                    errors += t
                } finally {
                    done.countDown()
                }
            }
        }

        start.countDown()
        val finished = done.await(30, TimeUnit.SECONDS)
        pool.shutdownNow()
        assertTrue("Test nie zakończył się w czasie — możliwy deadlock", finished)
        if (errors.isNotEmpty()) {
            throw AssertionError("Wyjątek w wątku testowym", errors.first())
        }
    }

    private fun info(i: Int) = ServerInfoDto(
        serverId = "srv1",
        serverName = "srv-$i",
        paramRam = "1280",
        paramDisk = "15",
    )

    private fun stats(i: Int) = StatsDto(
        free = "Mem: 1792 29 1723 0 38 1762",
        df = "Filesystem Size Used Avail Use% Mounted on\n/dev/vda 15G 1G 14G 1% /",
        uptime = " 10:00:00 up $i min, 1 user, load average: 0.1, 0.2, 0.3",
        ps = "USER PID %CPU %MEM VSZ RSS TTY STAT START TIME COMMAND\nroot 1 0.0 0.1 1000 100 ? S 10:00 0:00 init",
    )

    private fun summary(i: Int) = ServerSummaryDto(
        serverId = "srv1",
        serverName = "summary-$i",
        paramRam = "1280",
        paramDisk = "15",
    )
}
