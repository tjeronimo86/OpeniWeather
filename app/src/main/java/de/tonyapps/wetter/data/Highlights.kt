package de.tonyapps.wetter.data

import de.tonyapps.wetter.R
import kotlin.math.abs
import kotlin.math.roundToInt

enum class HighlightKind { SUMMARY, WIND, FROST, TEMP, UV, RAIN_TOMORROW }

data class Highlight(val kind: HighlightKind, val text: String)

/** Ab diesen Boeen bekommt der Wind eine eigene Zeile. */
private const val GUST_HIGHLIGHT = 40.0

/**
 * Die Highlights oben auf der Seite: das Wichtigste des Tages in wenigen Saetzen.
 * Die erste Zeile ist immer der Kurztext zum Wetter, danach folgen nur Dinge,
 * die wirklich auffallen. Hoechstens vier Zeilen.
 */
fun highlights(w: Weather): List<Highlight> {
    val next = w.hoursFromNow.take(13)
    val out = mutableListOf<Highlight>()

    // Boeen stehen bei starkem Wind in einer eigenen Zeile mit Uhrzeit
    val strongest = next.drop(1).filter { !it.gust.isNaN() }.maxByOrNull { it.gust }
    val windLine = strongest != null && strongest.gust >= GUST_HIGHLIGHT
    out += Highlight(HighlightKind.SUMMARY, summary(w, withGusts = !windLine))
    if (windLine && strongest != null) {
        out += Highlight(HighlightKind.WIND, tr(R.string.hl_gusts, strongest.gust.roundToInt(), clock(strongest.time, w.zone)))
    }

    // Frost in den naechsten 18 Stunden, wenn es gerade noch ueber null ist
    val now = w.current.temp
    if (!now.isNaN() && now > 0) {
        w.hoursFromNow.take(19).drop(1).firstOrNull { it.temp <= 0 }?.let {
            out += Highlight(HighlightKind.FROST, tr(R.string.hl_frost, clock(it.time, w.zone)))
        }
    }

    // Deutlicher Temperaturwechsel in den naechsten 12 Stunden
    val later = next.drop(1).filter { !it.temp.isNaN() }
    val low = later.minByOrNull { it.temp }
    val high = later.maxByOrNull { it.temp }
    if (!now.isNaN()) {
        when {
            low != null && now - low.temp >= 5 ->
                out += Highlight(HighlightKind.TEMP, tr(R.string.hl_temp_falls, clock(low.time, w.zone), low.temp.deg()))
            high != null && high.temp - now >= 5 ->
                out += Highlight(HighlightKind.TEMP, tr(R.string.hl_temp_rises, clock(high.time, w.zone), high.temp.deg()))
        }
    }

    // Vergleich mit gestern; Open-Meteo liefert wegen past_days=1 den Vortag mit
    val today = w.today
    val yesterday = w.days.firstOrNull { it.date == today.date.minusDays(1) }
    if (yesterday != null && !yesterday.max.isNaN() && !today.max.isNaN()) {
        val diff = (today.max - yesterday.max).roundToInt()
        if (abs(diff) >= 3) {
            out += Highlight(
                HighlightKind.TEMP,
                tr(if (diff > 0) R.string.hl_warmer else R.string.hl_cooler, abs(diff)),
            )
        }
    }

    // Hoher UV-Index heute
    val strongUv = w.hoursOf(today.date).filter { it.uv >= 6 && it.time + 3600 > w.current.time }
    if (strongUv.isNotEmpty()) {
        out += Highlight(
            HighlightKind.UV,
            tr(R.string.hl_uv, clock(strongUv.first().time.coerceAtLeast(w.current.time), w.zone), clock(strongUv.last().time + 3600, w.zone)),
        )
    }

    // Regen morgen, wenn heute nichts mehr kommt
    val wetSoon = next.any { it.pop >= 50 || it.precip >= .2 }
    val tomorrow = w.upcomingDays.getOrNull(1)
    if (!wetSoon && tomorrow != null && tomorrow.pop >= 60) {
        out += Highlight(HighlightKind.RAIN_TOMORROW, tr(R.string.hl_rain_tomorrow, tomorrow.pop.roundToInt()))
    }

    return out.take(4)
}

/** Niederschlag mit einer Nachkommastelle, z. B. "0,4 mm". */
fun mm(v: Double): String =
    if (v.isNaN()) "–" else String.format(java.util.Locale.getDefault(), "%.1f mm", v)

fun kmh(v: Double): String = if (v.isNaN()) "–" else "${v.roundToInt()} km/h"
