package dev.kkucharski.mikrusmanager

import dev.kkucharski.mikrusmanager.domain.model.ServerProfile
import dev.kkucharski.mikrusmanager.ui.servers.shouldClearServerData
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ProfileDataPolicyTest {

    @Test
    fun `dane serwera zostaja gdy inny profil uzywa tego samego srv`() {
        val remaining = listOf(ServerProfile(id = 2, srv = "same-srv"))
        assertFalse(shouldClearServerData(remaining, "same-srv"))
    }

    @Test
    fun `dane serwera sa usuwane gdy nie ma innego profilu z tym srv`() {
        val remaining = listOf(ServerProfile(id = 2, srv = "other-srv"))
        assertTrue(shouldClearServerData(remaining, "same-srv"))
    }

    @Test
    fun `brak profili oznacza usuniecie danych serwera`() {
        assertTrue(shouldClearServerData(emptyList(), "same-srv"))
    }
}
