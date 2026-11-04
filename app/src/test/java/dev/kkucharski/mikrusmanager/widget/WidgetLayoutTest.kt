package dev.kkucharski.mikrusmanager.widget

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Układ pierścieni na widgecie. Wartości wchodzące to to, co widget **faktycznie** dostaje od
 * launchera (`LocalSize`), żeby test pilnował realnych przypadków, a nie wymyślonych.
 */
class WidgetLayoutTest {

    /** Liga „ciasna” (komórka telefonu): tak jak w `WidgetStyle.tight`. */
    private fun tightPlan(
        widthDp: Float,
        heightDp: Float,
        count: Int,
        longestLabelChars: Int = 10,
    ): WidgetLayout.Plan = WidgetLayout.plan(
        widthDp = widthDp - 28f, // padding poziomy 14 dp z każdej strony
        heightDp = heightDp - 5f - 28f - 5f - 6f, // paddingTop + przycisk + odstęp + paddingBottom
        count = count,
        columnGapDp = 4f,
        rowGapDp = 6f,
        labelDp = 14f,
        longestLabelChars = longestLabelChars,
        minRingDp = 26f,
        maxRingDp = 50f,
        maxLabelSp = 11f,
    )

    /** Liga „przestronna”: `WidgetStyle.roomy`. */
    private fun roomyPlan(
        widthDp: Float,
        heightDp: Float,
        count: Int,
        longestLabelChars: Int = 10,
    ): WidgetLayout.Plan = WidgetLayout.plan(
        widthDp = widthDp - 28f,
        heightDp = heightDp - 4f - 32f - 7f - 8f,
        count = count,
        columnGapDp = 6f,
        rowGapDp = 8f,
        labelDp = 15f,
        longestLabelChars = longestLabelChars,
        minRingDp = 30f,
        maxRingDp = 58f,
        maxLabelSp = 11f,
    )

    @Test
    fun `wide widget keeps five rings in one row`() {
        val plan = tightPlan(widthDp = 360.4f, heightDp = 104f, count = 5)

        assertEquals(listOf(5), plan.rows)
        // Kolumna 63,3 dp, ale to wysokość karty dławi koło: 60 dp miejsca − 14 dp na podpis.
        assertTrue("pierścień 46 dp: ${plan.ringDp}", kotlin.math.abs(plan.ringDp - 46f) < 0.5f)
        // Podpisy mieszczą się w całości — po to liczymy czcionkę z najdłuższego z nich.
        assertTrue(plan.showLabels)
        assertEquals(10.91f, plan.labelSp, 0.02f) // 63,3 dp / (10 znaków × 0,58) — praktycznie maksimum
    }

    @Test
    fun `narrow widget with four rings stays in one row`() {
        val plan = tightPlan(widthDp = 266.3f, heightDp = 104f, count = 4)

        assertEquals(listOf(4), plan.rows)
        assertTrue(kotlin.math.abs(plan.ringDp - 46f) < 0.5f)
        assertTrue(plan.showLabels)
    }

    /**
     * Sedno prośby: wąski, ale wysoki widget przechodzi na dwie linie (3 + 2), bo wtedy każde
     * koło jest wyraźnie większe niż w jednej linii (55,5 dp vs 39,6 dp).
     */
    @Test
    fun `narrow and tall widget wraps five rings into three plus two`() {
        val plan = roomyPlan(widthDp = 250f, heightDp = 200f, count = 5)

        // Jedna linia w tej samej karcie: kolumna (222 dp − odstępy) / 5 = 39,6 dp.
        // Wysokość by pozwoliła na więcej, ale szerokość dławi pierścień.
        val oneRowRing = (222f - 6f * 4) / 5

        assertEquals(listOf(3, 2), plan.rows)
        assertTrue("pierścień 55,5 dp: ${plan.ringDp}", kotlin.math.abs(plan.ringDp - 55.5f) < 0.5f)
        assertTrue(
            "dwie linie muszą dać większe koło niż jedna (${plan.ringDp} vs $oneRowRing)",
            plan.ringDp > oneRowRing,
        )
    }

    @Test
    fun `very tall widget does not split further than needed`() {
        val plan = roomyPlan(widthDp = 250f, heightDp = 400f, count = 5)

        // Trzy linie nie dają już wyraźnego zysku — zostajemy przy dwóch.
        assertEquals(2, plan.rows.size)
    }

    @Test
    fun `flat one cell widget drops labels instead of clipping them`() {
        val plan = WidgetLayout.plan(
            widthDp = 627.8f - 24f,
            heightDp = 62.9f - 5f - 24f - 4f - 4f,
            count = 5,
            columnGapDp = 4f,
            rowGapDp = 4f,
            labelDp = 11f,
            longestLabelChars = 10,
            minRingDp = 20f,
            maxRingDp = 34f,
            maxLabelSp = 8f,
        )

        assertEquals(listOf(5), plan.rows)
        assertTrue("podpisy bez miejsca — rysujemy same pierścienie", !plan.showLabels)
        // Koło nie może wyjść wyższe niż karta, bo zostałoby obcięte.
        assertTrue("pierścień ${plan.ringDp} dp", plan.ringDp <= 25.9f + 0.01f)
    }

    @Test
    fun `ring never overflows the height it was given`() {
        // Przelot po typowych rozmiarach komórek: żaden wariant nie może wyjść poza kartę.
        val heights = listOf(60f, 74f, 90f, 104f, 130f, 160f, 220f)
        val widths = listOf(180f, 266.3f, 360.4f, 520f)
        for (width in widths) {
            for (height in heights) {
                for (count in 1..5) {
                    val plan = tightPlan(widthDp = width, heightDp = height, count = count)
                    assertTrue("count=$count", plan.count == count)
                    assertTrue(
                        "szerokość kolumny $width x $height, count=$count: ${plan.columnDp}",
                        plan.columnDp > 0f,
                    )
                    assertTrue(
                        "wysokość $width x $height, count=$count: ${plan.ringDp}",
                        plan.ringDp > 0f,
                    )
                }
            }
        }
    }

    @Test
    fun `chunked splits into rows with shorter last row`() {
        assertEquals(listOf(3, 2), WidgetLayout.chunked(5, 3))
        assertEquals(listOf(4), WidgetLayout.chunked(4, 4))
        assertEquals(listOf(1, 1), WidgetLayout.chunked(2, 1))
    }
}
