package dev.kkucharski.mikrusmanager.widget

import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * Trzy ligi widgetu zależą tylko od wysokości komórki: jedna komórka, typowa karta telefonu
 * i karta rozciągnięta w pionie. Szerokość nie może zmieniać ligi.
 */
class WidgetStyleTest {

    private fun styleFor(widthDp: Int, heightDp: Int): WidgetStyle =
        WidgetStyle.forSize(DpSize(widthDp.dp, heightDp.dp))

    @Test
    fun `niska karta dostaje najmniejsza lige`() {
        val style = styleFor(widthDp = 300, heightDp = 60)
        assertEquals(12.dp, style.horizontalPadding)
        assertEquals(24.dp, style.refreshSize)
        assertEquals(20.dp, style.minRing)
    }

    @Test
    fun `granica 90 dp przelacza na ciasna lige`() {
        assertEquals(12.dp, styleFor(widthDp = 300, heightDp = 89).horizontalPadding)
        assertEquals(14.dp, styleFor(widthDp = 300, heightDp = 90).horizontalPadding)
    }

    @Test
    fun `granica 130 dp przelacza na przestronna lige`() {
        assertEquals(28.dp, styleFor(widthDp = 300, heightDp = 129).refreshSize)
        assertEquals(32.dp, styleFor(widthDp = 300, heightDp = 130).refreshSize)
    }

    @Test
    fun `szerokosc nie zmienia ligi`() {
        assertEquals(styleFor(widthDp = 180, heightDp = 104), styleFor(widthDp = 520, heightDp = 104))
    }
}
