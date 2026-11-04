package dev.kkucharski.mikrusmanager.widget

import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * Rozmiary elementów widgetu — trzy ligi, w zależności od tego, jaką komórkę dał launcher
 * (`LocalSize.current` przy `SizeMode.Exact`):
 *
 * - [oneCell] — bardzo niska karta (1 rząd siatki, ~60–90 dp): wszystko mniejsze, podpisy mogą
 *   zostać ukryte (decyduje [WidgetLayout]),
 * - [tight] — typowa karta telefonu (~104 dp),
 * - [roomy] — widget rozciągnięty w pionie.
 *
 * Przycisk ↻ jest **średni**: duży kafel dominował nad pierścieniami, a sam glif był za mały,
 * żeby trafić palcem. Zaoszczędzone dp idą na pierścienie — to one mają być czytelne.
 */
internal data class WidgetStyle(
    val horizontalPadding: Dp,
    val paddingTop: Dp,
    val paddingBottom: Dp,
    /** Odstęp nagłówek → pierścienie. */
    val headerGap: Dp,
    /** Odstęp między rzędami pierścieni. */
    val rowGap: Dp,
    /** Odstęp między pierścieniami w rzędzie. */
    val columnGap: Dp,
    val refreshSize: Dp,
    val refreshIconSize: Dp,
    val nameSize: TextUnit,
    val timeSize: TextUnit,
    /** Ile dp wysokości zajmuje podpis pod pierścieniem (razem z odstępem). */
    val labelReserve: Dp,
    val minRing: Dp,
    val maxRing: Dp,
    val maxLabelSp: Float,
) {
    companion object {

        /** Poniżej tylu dp karty (wysokość) wchodzimy w najmniejszą ligę. */
        private const val ONE_CELL_MAX_HEIGHT = 90

        /** Do tylu dp karty obowiązuje liga „ciasna” — komórka telefonu to zwykle ~104 dp. */
        private const val TIGHT_MAX_HEIGHT = 130

        fun forSize(size: DpSize): WidgetStyle = when {
            size.height < ONE_CELL_MAX_HEIGHT.dp -> oneCell
            size.height < TIGHT_MAX_HEIGHT.dp -> tight
            else -> roomy
        }

        private val oneCell = WidgetStyle(
            horizontalPadding = 12.dp,
            paddingTop = 5.dp,
            paddingBottom = 4.dp,
            headerGap = 4.dp,
            rowGap = 4.dp,
            columnGap = 4.dp,
            refreshSize = 24.dp,
            refreshIconSize = 15.dp,
            nameSize = 12.sp,
            timeSize = 9.sp,
            labelReserve = 11.dp,
            minRing = 20.dp,
            maxRing = 34.dp,
            maxLabelSp = 8f,
        )

        // Uwaga na `paddingTop`: nazwa jest wyśrodkowana względem kółka ↻, a jej liter nie wypełniają
        // całej linii pisma — dlatego odstęp „od góry” wychodzi o `(refreshSize - linia)/2 + (ascent - cap)`
        // większy niż `paddingTop`. Dla 28 dp kółka i 14 sp nazwy to ~8,8 dp. Żeby nazwa stała w tej samej
        // odległości od lewej i od góry (`horizontalPadding`), `paddingTop` musi być od niej mniejszy
        // o właśnie tyle. Pomiar na emulatorze pilnuje, żeby to się nie rozjechało.
        private val tight = WidgetStyle(
            horizontalPadding = 14.dp,
            paddingTop = 5.dp,
            paddingBottom = 6.dp,
            headerGap = 5.dp,
            rowGap = 6.dp,
            columnGap = 4.dp,
            refreshSize = 28.dp,
            refreshIconSize = 18.dp,
            nameSize = 14.sp,
            timeSize = 11.sp,
            labelReserve = 14.dp,
            minRing = 26.dp,
            maxRing = 50.dp,
            maxLabelSp = WidgetLayout.MAX_LABEL_SP,
        )

        private val roomy = WidgetStyle(
            horizontalPadding = 14.dp,
            paddingTop = 4.dp,
            paddingBottom = 8.dp,
            headerGap = 7.dp,
            rowGap = 8.dp,
            columnGap = 6.dp,
            refreshSize = 32.dp,
            refreshIconSize = 21.dp,
            nameSize = 15.sp,
            timeSize = 12.sp,
            labelReserve = 15.dp,
            minRing = 30.dp,
            maxRing = 58.dp,
            maxLabelSp = WidgetLayout.MAX_LABEL_SP,
        )
    }
}
