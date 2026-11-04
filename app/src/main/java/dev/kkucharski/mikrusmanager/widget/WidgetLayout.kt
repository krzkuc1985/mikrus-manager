package dev.kkucharski.mikrusmanager.widget

/**
 * Ile pierścieni w rzędzie i jak duże — liczone z miejsca, które widget **faktycznie** ma
 * (`LocalSize` przy `SizeMode.Exact`).
 *
 * Glance nie ma `FlowRow`, więc sami dzielimy pierścienie na rzędy. Wybieramy układ, w którym
 * pierścień wypada największy: szeroki widget trzyma wszystko w jednej linii (5 pierścieni),
 * a wąski lub wysoki przechodzi na dwie (np. 3 + 2), bo wtedy każde koło jest większe i czytelniejsze.
 * Przejście na kolejny rząd musi dać **wyraźny** zysk (8%), żeby układ nie „migotał” przy zmianie
 * rozmiaru o kilka dp.
 */
object WidgetLayout {

    /** Ile dp szerokości zajmuje jeden znak podpisu na 1 sp czcionki (Roboto: cyfry + spacje + „/”). */
    private const val CHAR_WIDTH_PER_SP = 0.58f
    const val MIN_LABEL_SP = 7f
    const val MAX_LABEL_SP = 11f

    /** Wzrost o tyle (8%) musi dać kolejny rząd, żeby się opłacał. */
    private const val ROWS_GAIN = 1.08f

    data class Plan(
        /** Liczba pierścieni w kolejnych rzędach, np. `[3, 2]`. */
        val rows: List<Int>,
        val ringDp: Float,
        val columnDp: Float,
        val labelSp: Float,
        /** `false`, gdy karta jest tak niska, że podpisy tylko by się obcięły. */
        val showLabels: Boolean,
    ) {
        val count: Int get() = rows.sum()
    }

    fun plan(
        /** Szerokość na pierścienie (już po odjęciu paddingów karty). */
        widthDp: Float,
        /** Wysokość na pierścienie (już po odjęciu nagłówka i paddingów). */
        heightDp: Float,
        count: Int,
        columnGapDp: Float,
        rowGapDp: Float,
        /** Ile miejsca pod pierścieniem zajmie podpis (0 = nie pokazujemy podpisów). */
        labelDp: Float,
        /** Długość najdłuższego podpisu — od niej zależy, jak dużą czcionkę zmieści kolumna. */
        longestLabelChars: Int,
        minRingDp: Float,
        maxRingDp: Float,
        /** Górna granica czcionki podpisu dla tej ligi widgetu. */
        maxLabelSp: Float = MAX_LABEL_SP,
    ): Plan {
        if (count <= 0) {
            return Plan(emptyList(), 0f, 0f, MAX_LABEL_SP, showLabels = false)
        }
        // Gdy nawet najmniejsze kółko nie mieści się z podpisem, pokazujemy same pierścienie.
        val showLabels = heightDp >= minRingDp + labelDp
        val labelSpace = if (showLabels) labelDp else 0f
        val chars = longestLabelChars.coerceAtLeast(1)

        var best: Plan? = null
        for (rows in 1..count) {
            val columns = (count + rows - 1) / rows
            val columnDp = (widthDp - columnGapDp * (columns - 1)) / columns
            val ringByHeight = (heightDp - labelSpace * rows - rowGapDp * (rows - 1)) / rows
            val ringDp = minOf(columnDp, ringByHeight).coerceAtMost(maxRingDp)
            val labelSp = (columnDp / (chars * CHAR_WIDTH_PER_SP))
                .coerceIn(MIN_LABEL_SP, maxLabelSp)
            val candidate = Plan(
                rows = chunked(count, columns),
                ringDp = ringDp,
                columnDp = columnDp,
                labelSp = labelSp,
                showLabels = showLabels,
            )
            if (best == null || ringDp > best.ringDp * ROWS_GAIN) best = candidate
        }
        return best!!  // pętla wykonuje się co najmniej raz (count >= 1)
    }

    /** Dzieli [count] pierścieni na rzędy po [columns], ostatni rząd może być krótszy. */
    internal fun chunked(count: Int, columns: Int): List<Int> {
        val rows = mutableListOf<Int>()
        var left = count
        while (left > 0) {
            val take = minOf(columns, left)
            rows += take
            left -= take
        }
        return rows
    }
}
