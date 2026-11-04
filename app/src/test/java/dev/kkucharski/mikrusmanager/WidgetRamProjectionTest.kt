package dev.kkucharski.mikrusmanager

import dev.kkucharski.mikrusmanager.domain.model.AmfetaminaStatus
import dev.kkucharski.mikrusmanager.domain.model.WidgetAmfetaminaState
import dev.kkucharski.mikrusmanager.domain.model.WidgetSnapshot
import dev.kkucharski.mikrusmanager.domain.model.withOptimisticAmfetamina
import dev.kkucharski.mikrusmanager.domain.model.withProjectedRam
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * Widget ma pokazać +512 MB **od razu** po udanej aktywacji, zanim `/stats` zdąży oddać nowy total.
 * Projekcja nie może dublować bonusu, gdy API już go wliczyło.
 */
class WidgetRamProjectionTest {

    private val start = 1_700_000_000_000L

    private fun snapshot(
        totalMb: Long,
        usedMb: Long = 742L,
        state: WidgetAmfetaminaState = WidgetAmfetaminaState.ACTIVE,
    ) = WidgetSnapshot(
        name = "xavier657",
        ramUsedMb = usedMb,
        ramTotalMb = totalMb,
        ramPercent = 10,
        amfetaminaState = state,
    )

    @Test
    fun `projection adds 512 MB until stats catches up`() {
        val projected = snapshot(1280L).withProjectedRam(1280)
        assertEquals(1792L, projected.ramTotalMb!!)
        assertEquals(742 * 100 / 1792, projected.ramPercent!!)
    }

    @Test
    fun `projection does not double the bonus`() {
        val projected = snapshot(1792L).withProjectedRam(1280)
        assertEquals(1792L, projected.ramTotalMb!!)
        assertEquals(10, projected.ramPercent!!)
    }

    @Test
    fun `projection does nothing when inactive or base unknown`() {
        assertEquals(
            1280L,
            snapshot(1280L, state = WidgetAmfetaminaState.READY).withProjectedRam(1280).ramTotalMb!!,
        )
        assertEquals(1280L, snapshot(1280L).withProjectedRam(null).ramTotalMb!!)
    }

    @Test
    fun `optimistic activation sets active and projected ram`() {
        val activated = snapshot(1280L, state = WidgetAmfetaminaState.READY).withOptimisticAmfetamina(
            baseRamMb = 1280,
            startMs = start,
            cooldownMs = AmfetaminaStatus.COOLDOWN_MS,
            now = start + 60_000L,
        )
        assertEquals(WidgetAmfetaminaState.ACTIVE, activated.amfetaminaState)
        assertEquals(1792L, activated.ramTotalMb!!)
        assertEquals(30 * 60 - 60, activated.amfetaminaRemainingSec)
        assertEquals((AmfetaminaStatus.ACTIVE_DURATION_MS / 1000L).toInt(), activated.amfetaminaTotalSec)
    }
}
