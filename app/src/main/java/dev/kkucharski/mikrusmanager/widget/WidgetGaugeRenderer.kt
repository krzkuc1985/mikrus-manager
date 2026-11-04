package dev.kkucharski.mikrusmanager.widget

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Typeface
import java.util.Locale
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin
import androidx.compose.ui.graphics.toArgb
import dev.kkucharski.mikrusmanager.domain.model.WidgetAmfetaminaState
import dev.kkucharski.mikrusmanager.ui.theme.MikrusBorder
import dev.kkucharski.mikrusmanager.ui.theme.MikrusDanger
import dev.kkucharski.mikrusmanager.ui.theme.MikrusGold
import dev.kkucharski.mikrusmanager.ui.theme.MikrusGreen
import dev.kkucharski.mikrusmanager.ui.theme.MikrusInfo
import dev.kkucharski.mikrusmanager.ui.theme.MikrusMuted
import dev.kkucharski.mikrusmanager.ui.theme.MikrusOrangeBright
import dev.kkucharski.mikrusmanager.ui.theme.MikrusSurface
import dev.kkucharski.mikrusmanager.ui.theme.MikrusText
import dev.kkucharski.mikrusmanager.ui.theme.MikrusWarning

/**
 * Rysuje wskaźniki („zegary”) widgetu jako bitmapy. Używane zarówno przez widget (Glance),
 * jak i przez podgląd w Ustawieniach aplikacji. W środku pierścienia jest ikonka (RAM/dysk/CPU),
 * a realne wartości pokazywane są pod pierścieniem (patrz funkcje `*Info`).
 */
object WidgetGaugeRenderer {

    const val SIZE = 160
    private const val STROKE = 14f
    private const val ICON_STROKE = SIZE * 0.026f
    private val ICON_COLOR = MikrusText.toArgb()
    private val TRACK_COLOR = MikrusBorder.toArgb()

    /** Wartość „brak danych” w kluczach cache (procent bywa `null`) — nie myli się z 0%. */
    private const val NO_VALUE = -1

    private enum class Icon { RAM, DISK, CPU, STORAGE }

    /** Ile gotowych pierścieni trzymamy. Bitmapa 160×160 ARGB_8888 to ~102 kB, więc 24 szt. ≈ 2,5 MB. */
    private const val MAX_CACHED_GAUGES = 24

    /**
     * Gotowe bitmapy pierścieni (LRU). Pierścienie RAM/dysku/storage zależą od **całego** procentu (0–100),
     * więc te same obrazki powstają w kółko: kilka widżetów tego samego serwera, kliknięcie ↻ bez zmiany
     * wartości, suwak w podglądzie ustawień. Klucze są **rozłączne między pierścieniami**
     * (`ram:`/`disk:`/`storage:`/`amf:`) — pomylenie kluczy pokazałoby np. procent RAM na pierścieniu dysku,
     * dlatego pilnuje tego test.
     *
     * Pierścienia obciążenia (load) **nie** cache'ujemy: jego wartości zmieniają się ciągle, więc trafienie
     * byłoby przypadkiem, a pamięć zostałaby zajęta na stałe. Ikona ↻ jest osobno, jako jedna instancja.
     *
     * Bitmap nigdy nie modyfikujemy po narysowaniu — dzięki temu może być współdzielony przez widżety
     * i podgląd (Glance kopiuje go przy pakowaniu do `RemoteViews`).
     */
    private val cache = object : LinkedHashMap<String, Bitmap>(8, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, Bitmap>?): Boolean =
            size > MAX_CACHED_GAUGES
    }

    private fun cached(key: String, draw: () -> Bitmap): Bitmap = synchronized(cache) {
        cache[key] ?: draw().also { cache[key] = it }
    }

    /** Klucz pierścienia RAM. **Stan amfetaminy należy do klucza** — zmienia wygląd (piorun). */
    internal fun keyRam(percent: Int?, state: WidgetAmfetaminaState): String =
        "ram:${percent ?: NO_VALUE}:$state"

    internal fun keyDisk(percent: Int?): String = "disk:${percent ?: NO_VALUE}"

    internal fun keyStorage(percent: Int?): String = "storage:${percent ?: NO_VALUE}"

    /**
     * Klucz przycisku amfetaminy: ułamek zaokrąglony do 1% (pierścień to 360°, więc 1% = 3,6° — różnica
     * niewidoczna), a brak ułamka (pełny pierścień: gotowa/aktywna) ma własną wartość.
     */
    internal fun keyAmfetamina(state: WidgetAmfetaminaState, fraction: Float?): String =
        "amf:$state:${fraction?.let { (it.coerceIn(0f, 1f) * 100f).roundToInt() } ?: NO_VALUE}"

    /** RAM: pierścień + ikonka; piorun zależnie od stanu amfetaminy. */
    fun ram(percent: Int?, amfetaminaState: WidgetAmfetaminaState): Bitmap =
        cached(keyRam(percent, amfetaminaState)) { drawRam(percent, amfetaminaState) }

    private fun drawRam(percent: Int?, amfetaminaState: WidgetAmfetaminaState): Bitmap {
        val bmp = Bitmap.createBitmap(SIZE, SIZE, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        val radius = SIZE / 2f - STROKE
        canvas.drawTrack(radius)
        canvas.drawRing((percent ?: 0) / 100f, radius, metricColorArgb(percent))
        canvas.drawIcon(Icon.RAM, radius * 0.66f)
        when (amfetaminaState) {
            WidgetAmfetaminaState.ACTIVE -> drawBolt(canvas, MikrusGold.toArgb())
            WidgetAmfetaminaState.COOLDOWN -> drawBolt(canvas, MikrusMuted.toArgb())
            WidgetAmfetaminaState.READY -> Unit
        }
        return bmp
    }

    /** Dysk: pojedynczy pierścień + ikonka. */
    fun disk(percent: Int?): Bitmap = cached(keyDisk(percent)) { drawDisk(percent) }

    private fun drawDisk(percent: Int?): Bitmap {
        val bmp = Bitmap.createBitmap(SIZE, SIZE, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        val radius = SIZE / 2f - STROKE
        canvas.drawTrack(radius)
        canvas.drawRing((percent ?: 0) / 100f, radius, metricColorArgb(percent))
        canvas.drawIcon(Icon.DISK, radius * 0.66f)
        return bmp
    }

    /**
     * Dokupiony **storage** (`/storage`): pierścień jak dla dysku, ale z ikoną „stosu talerzy”,
     * żeby nie mylił się z dyskiem głównym.
     */
    fun storage(percent: Int?): Bitmap = cached(keyStorage(percent)) { drawStorage(percent) }

    private fun drawStorage(percent: Int?): Bitmap {
        val bmp = Bitmap.createBitmap(SIZE, SIZE, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        val radius = SIZE / 2f - STROKE
        canvas.drawTrack(radius)
        canvas.drawRing((percent ?: 0) / 100f, radius, metricColorArgb(percent))
        canvas.drawIcon(Icon.STORAGE, radius * 0.66f)
        return bmp
    }

    /**
     * Obciążenie (load average) — trzy współśrodkowe pierścienie: zewn. 1 min, środ. 5 min, wewn. 15 min.
     * **Skala względna:** największy z trzech loadów jest ~pełny, pozostałe proporcjonalnie — pokazuje
     * **trend** (czy obciążenie rośnie/spada), a nie zawsze pełne pierścienie. Dane z `/stats` (bez `/exec`).
     */
    fun cpu(load1: Double?, load5: Double?, load15: Double?): Bitmap {
        val bmp = Bitmap.createBitmap(SIZE, SIZE, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        val ringStroke = 11f
        val outer = SIZE / 2f - ringStroke
        val middle = outer - (ringStroke + 3f)
        val inner = middle - (ringStroke + 3f)

        canvas.drawTrack(outer, ringStroke)
        canvas.drawTrack(middle, ringStroke)
        canvas.drawTrack(inner, ringStroke)

        // Skala względna: największy load ~0.83 pierścienia (×1.2), reszta proporcjonalnie.
        val maxLoad = maxOf(load1 ?: 0.0, load5 ?: 0.0, load15 ?: 0.0, 0.1)
        val reference = maxLoad * 1.2
        canvas.drawRing(((load1 ?: 0.0) / reference).toFloat(), outer, MikrusGreen.toArgb(), ringStroke)
        canvas.drawRing(((load5 ?: 0.0) / reference).toFloat(), middle, MikrusOrangeBright.toArgb(), ringStroke)
        canvas.drawRing(((load15 ?: 0.0) / reference).toFloat(), inner, MikrusInfo.toArgb(), ringStroke)

        val center = load1?.let { String.format(Locale.US, "%.1f", it) } ?: "\u2014"
        canvas.drawCenterText(center, sizeRatio = 0.17f)
        return bmp
    }

    /**
     * Okrągły przycisk amfetaminy (rozmiar jak pierścienie). Kolor zależny od stanu:
     * pomarańczowy = gotowa, zielony = aktywna, szary = cooldown.
     */
    fun amfetaminaButton(state: WidgetAmfetaminaState, remainingFraction: Float?): Bitmap =
        cached(keyAmfetamina(state, remainingFraction)) { drawAmfetaminaButton(state, remainingFraction) }

    private fun drawAmfetaminaButton(state: WidgetAmfetaminaState, remainingFraction: Float?): Bitmap {
        val bmp = Bitmap.createBitmap(SIZE, SIZE, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        val c = SIZE / 2f
        val radius = SIZE / 2f - STROKE
        val color = when (state) {
            WidgetAmfetaminaState.ACTIVE -> MikrusGreen.toArgb()
            WidgetAmfetaminaState.COOLDOWN -> MikrusMuted.toArgb()
            WidgetAmfetaminaState.READY -> MikrusOrangeBright.toArgb()
        }

        val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
            this.color = color
            alpha = 0x2E
        }
        canvas.drawCircle(c, c, radius, fill)
        canvas.drawTrack(radius)

        val frac = remainingFraction?.coerceIn(0f, 1f)
        if (frac == null) {
            // Gotowa — pełny pierścień.
            val ring = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = STROKE
                this.color = color
            }
            canvas.drawCircle(c, c, radius, ring)
        } else if (frac > 0f) {
            // Ile czasu zostało (do deaktywacji / do ponownej aktywacji).
            canvas.drawRing(frac, radius, color)
        }

        drawBoltCentered(canvas, color)
        return bmp
    }

    /**
     * Ikona „odśwież” na przycisk widgetu. Rysujemy ją sami (Canvas) zamiast używać literki ↻:
     * litera jest osadzana na linii pisma wraz z zapasem na zejście, więc wychodziła nierówno
     * względem okrągłego tła. Łuk ma geometryczny środek w środku bitmapy (i brak zapasu
     * czcionki), dzięki czemu jest wyśrodkowany co do piksela na każdym pulpicie.
     *
     * Ikona nie zależy od żadnych danych, więc rysujemy ją **raz na proces** (`by lazy`) — przy każdym
     * przerysowaniu widgetu powstawała nowa bitmapa.
     */
    fun refreshIcon(): Bitmap = refreshIconBitmap

    private val refreshIconBitmap: Bitmap by lazy { drawRefreshIcon() }

    private fun drawRefreshIcon(): Bitmap {
        val bmp = Bitmap.createBitmap(SIZE, SIZE, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        val c = SIZE / 2f
        val radius = SIZE * 0.29f
        val stroke = SIZE * 0.075f
        val color = MikrusOrangeBright.toArgb()

        val arc = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = stroke
            strokeCap = Paint.Cap.ROUND
            this.color = color
        }
        // Szczelina po prawej stronie (przez godzinę 3.), grot w prawym górnym rogu.
        val startAngle = 25f
        val endAngle = 315f
        canvas.drawArc(
            RectF(c - radius, c - radius, c + radius, c + radius),
            startAngle,
            endAngle - startAngle,
            false,
            arc,
        )

        // Grot strzałki na końcu łuku, skierowany zgodnie z ruchem wskazówek zegara.
        val rad = Math.toRadians(endAngle.toDouble())
        val tipX = c + radius * cos(rad).toFloat()
        val tipY = c + radius * sin(rad).toFloat()
        val tangentX = -sin(rad).toFloat()
        val tangentY = cos(rad).toFloat()
        val normalX = -tangentY
        val normalY = tangentX
        val head = stroke * 2.1f
        val baseX = tipX - tangentX * head * 0.25f
        val baseY = tipY - tangentY * head * 0.25f
        val path = Path().apply {
            moveTo(tipX + tangentX * head * 0.85f, tipY + tangentY * head * 0.85f)
            lineTo(baseX + normalX * head * 0.55f, baseY + normalY * head * 0.55f)
            lineTo(baseX - normalX * head * 0.55f, baseY - normalY * head * 0.55f)
            close()
        }
        canvas.drawPath(
            path,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.FILL
                this.color = color
            },
        )
        return bmp
    }

    /** Piorun wyśrodkowany (na przycisku amfetaminy). */
    private fun drawBoltCentered(canvas: Canvas, color: Int) {        val w = SIZE * 0.32f
        val h = SIZE * 0.42f
        val cx = SIZE / 2f
        val cy = SIZE / 2f
        val x = cx - w / 2f
        val y = cy - h / 2f
        val path = Path().apply {
            moveTo(x + w * 0.55f, y)
            lineTo(x, y + h * 0.58f)
            lineTo(x + w * 0.42f, y + h * 0.58f)
            lineTo(x + w * 0.18f, y + h)
            lineTo(x + w, y + h * 0.40f)
            lineTo(x + w * 0.5f, y + h * 0.40f)
            close()
        }
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
            this.color = color
        }
        canvas.drawPath(path, paint)
    }

    // --- Realne wartości pod pierścieniami -------------------------------------------------

    // Podpisy pisane zwięźle (bez spacji przy „/”) — przy pięciu pierścieniach kolumna ma ~64 dp
    // i każdy znak na wagę: dzięki temu czcionka zostaje większa (patrz `WidgetLayout`).
    fun ramInfo(usedMb: Long?, totalMb: Long?): String =
        if (usedMb != null && totalMb != null) "$usedMb/$totalMb MB" else "\u2014"

    fun diskInfo(usedGb: Double?, totalGb: Double?): String =
        if (usedGb != null && totalGb != null) {
            String.format(Locale.US, "%.1f/%.0f GB", usedGb, totalGb)
        } else {
            "\u2014"
        }

    /** Dokupiony storage: „użyte / całe GB”. */
    fun storageInfo(usedGb: Double?, totalGb: Double?): String = diskInfo(usedGb, totalGb)

    /**
     * Obciążenie „1/5/15” pod pierścieniem. Duże wartości bez miejsca po przecinku („23/14/12”),
     * małe z jednym („0.3/0.2/0.1”) — dzięki temu podpis mieści się pod pierścieniem także wtedy,
     * gdy kolumn jest pięć (kolumna ~62 dp), a nie traci sensu przy spokojnym serwerze.
     */
    fun cpuInfo(load1: Double?, load5: Double?, load15: Double?): String =
        if (load1 != null || load5 != null || load15 != null) {
            listOf(load1, load5, load15).joinToString("/") { formatLoad(it ?: 0.0) }
        } else {
            "\u2014"
        }

    private fun formatLoad(value: Double): String =
        if (value >= 10.0) String.format(Locale.US, "%.0f", value)
        else String.format(Locale.US, "%.1f", value)

    // --- Rysowanie -------------------------------------------------------------------------

    private fun Canvas.drawRing(fraction: Float, radius: Float, color: Int, stroke: Float = STROKE) {
        val cx = SIZE / 2f
        val rect = RectF(cx - radius, cx - radius, cx + radius, cx + radius)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = stroke
            strokeCap = Paint.Cap.ROUND
            this.color = color
        }
        drawArc(rect, -90f, 360f * fraction.coerceIn(0f, 1f), false, paint)
    }

    private fun Canvas.drawTrack(radius: Float, stroke: Float = STROKE) {
        val cx = SIZE / 2f
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = stroke
            color = TRACK_COLOR
        }
        drawCircle(cx, cx, radius, paint)
    }

    /**
     * Ikonka w środku pierścienia. Wszystkie ikonki mieszczą się w tej samej kwadratowej
     * ramce o boku `2 * radius`, dzięki czemu są tej samej wielkości.
     */
    private fun Canvas.drawIcon(icon: Icon, radius: Float) {
        val c = SIZE / 2f
        val box = radius * 1.25f
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = ICON_STROKE
            strokeJoin = Paint.Join.ROUND
            strokeCap = Paint.Cap.ROUND
            color = ICON_COLOR
        }
        val pin = box * 0.12f
        when (icon) {
            Icon.RAM -> {
                val w = box
                val h = box * 0.60f
                drawRoundRect(RectF(c - w / 2, c - h / 2, c + w / 2, c + h / 2), h * 0.16f, h * 0.16f, paint)
                for (i in 1..2) {
                    val x = c - w / 2 + w * i / 3f
                    drawLine(x, c - h * 0.28f, x, c + h * 0.28f, paint)
                }
                for (i in 0..3) {
                    val x = c - w * 0.3f + w * 0.2f * i
                    drawLine(x, c + h / 2, x, c + h / 2 + pin, paint)
                }
            }

            Icon.DISK -> {
                val w = box * 0.96f
                val h = box * 0.68f
                drawRoundRect(RectF(c - w / 2, c - h / 2, c + w / 2, c + h / 2), h * 0.2f, h * 0.2f, paint)
                drawCircle(c - w * 0.17f, c, h * 0.26f, paint)
                drawCircle(c - w * 0.17f, c, h * 0.06f, paint)
                val led = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    style = Paint.Style.FILL
                    color = ICON_COLOR
                }
                drawCircle(c + w * 0.27f, c, h * 0.09f, led)
            }

            Icon.CPU -> {
                val w = box * 0.80f
                drawRoundRect(RectF(c - w / 2, c - w / 2, c + w / 2, c + w / 2), w * 0.14f, w * 0.14f, paint)
                val core = RectF(c - w * 0.22f, c - w * 0.22f, c + w * 0.22f, c + w * 0.22f)
                drawRoundRect(core, w * 0.08f, w * 0.08f, paint)
                for (i in -1..1) {
                    val o = i * w * 0.28f
                    drawLine(c + o, c - w / 2, c + o, c - w / 2 - pin, paint)
                    drawLine(c + o, c + w / 2, c + o, c + w / 2 + pin, paint)
                    drawLine(c - w / 2, c + o, c - w / 2 - pin, c + o, paint)
                    drawLine(c + w / 2, c + o, c + w / 2 + pin, c + o, paint)
                }
            }

            /** Dokupiony storage: stos „talerzy” (dyski jeden nad drugim). */
            Icon.STORAGE -> {
                val w = box * 0.94f
                val plate = box * 0.20f
                val step = box * 0.32f
                val first = c - step
                val led = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    style = Paint.Style.FILL
                    color = ICON_COLOR
                }
                for (i in 0..2) {
                    val top = first + i * step - plate / 2
                    drawRoundRect(
                        RectF(c - w / 2, top, c + w / 2, top + plate),
                        plate / 2,
                        plate / 2,
                        paint,
                    )
                    drawCircle(c + w * 0.32f, top + plate / 2, plate * 0.14f, led)
                }
            }
        }
    }

    /** Piorun amfetaminy (żółty = aktywna, szary = cooldown). */
    private fun drawBolt(canvas: Canvas, color: Int) {
        val w = SIZE * 0.30f
        val h = SIZE * 0.36f
        val x = SIZE * 0.62f
        val y = SIZE * 0.03f
        val path = Path().apply {
            moveTo(x + w * 0.55f, y)
            lineTo(x, y + h * 0.58f)
            lineTo(x + w * 0.42f, y + h * 0.58f)
            lineTo(x + w * 0.18f, y + h)
            lineTo(x + w, y + h * 0.40f)
            lineTo(x + w * 0.5f, y + h * 0.40f)
            close()
        }
        val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 6f
            this.color = MikrusSurface.toArgb()
            strokeJoin = Paint.Join.ROUND
        }
        val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
            this.color = color
        }
        canvas.drawPath(path, stroke)
        canvas.drawPath(path, fill)
    }

    /** Tekst wyśrodkowany w kole (np. wartość load w środku pierścieni). */
    private fun Canvas.drawCenterText(text: String, sizeRatio: Float = 0.24f) {
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = MikrusText.toArgb()
            textSize = SIZE * sizeRatio
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val cx = SIZE / 2f
        val y = cx - (paint.descent() + paint.ascent()) / 2f
        drawText(text, cx, y, paint)
    }

    private fun metricColorArgb(percent: Int?): Int = when {
        percent == null -> MikrusMuted.toArgb()
        percent >= 85 -> MikrusDanger.toArgb()
        percent >= 60 -> MikrusWarning.toArgb()
        else -> MikrusGreen.toArgb()
    }
}
