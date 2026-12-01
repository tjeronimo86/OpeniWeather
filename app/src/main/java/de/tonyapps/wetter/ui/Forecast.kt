package de.tonyapps.wetter.ui

import de.tonyapps.wetter.R
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.*
import de.tonyapps.wetter.data.*

/** Die drei Ansichten der Vorhersage, wie in iOS 27: Bedingungen, Niederschlag, Wind. */
enum class ForecastMode(val glyph: Glyph, val title: Int) {
    CONDITIONS(Glyph.CLOUD_SUN, R.string.mode_conditions),
    PRECIP(Glyph.DROP, R.string.mode_precip),
    WIND(Glyph.WIND, R.string.mode_wind),
}

val RainBlue = Color(0xFF5AC8FA)
private val WindGreen = Color(0xFF5EE0C8)

// ---------- Highlights ----------

@Composable
fun HighlightsCard(w: Weather, key: Any, sticky: StickyContext, onOpen: () -> Unit) {
    val list = remember(w) { highlights(w) }
    GlassCard(
        key, sticky, Modifier.fillMaxWidth(), onClick = onOpen,
        header = {
            Column {
                CardTitle(Glyph.SPARKLE, tr(R.string.t_highlights))
                Hairline(Modifier.padding(start = 14.dp))
            }
        },
    ) {
        Column(
            Modifier.padding(start = 14.dp, end = 14.dp, top = 9.dp, bottom = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            list.forEachIndexed { i, h ->
                val reveal by rememberReveal(80L + i * 90L, 600)
                Row(
                    verticalAlignment = Alignment.Top,
                    modifier = Modifier.graphicsAlpha(reveal),
                ) {
                    Box(Modifier.padding(top = 2.dp).size(18.dp), contentAlignment = Alignment.Center) {
                        GlyphIcon(glyphOf(h.kind), 15.dp, colorOf(h.kind))
                    }
                    Spacer(Modifier.width(9.dp))
                    Text(
                        h.text,
                        fontSize = if (i == 0) 15.sp else 14.sp,
                        lineHeight = if (i == 0) 20.sp else 19.sp,
                        fontWeight = if (i == 0) FontWeight.Medium else FontWeight.Normal,
                    )
                }
            }
        }
    }
}

private fun Modifier.graphicsAlpha(a: Float): Modifier = graphicsLayer {
    alpha = a
    translationY = (1f - a) * 14f
}

private fun glyphOf(k: HighlightKind): Glyph = when (k) {
    HighlightKind.SUMMARY -> Glyph.CLOUD_SUN
    HighlightKind.WIND -> Glyph.WIND
    HighlightKind.FROST -> Glyph.SNOWFLAKE
    HighlightKind.TEMP -> Glyph.THERMO
    HighlightKind.UV -> Glyph.SUN
    HighlightKind.RAIN_TOMORROW -> Glyph.DROP
}

private fun colorOf(k: HighlightKind): Color = when (k) {
    HighlightKind.SUMMARY -> Color.White
    HighlightKind.WIND -> WindGreen
    HighlightKind.FROST -> Color(0xFFB8E1FF)
    HighlightKind.TEMP -> Color(0xFFFFB340)
    HighlightKind.UV -> Color(0xFFFFD60A)
    HighlightKind.RAIN_TOMORROW -> RainBlue
}

// ---------- Umschalter ----------

/** Kopf der Stundenkarte: Titel der Ansicht links, drei runde Schalter rechts. */
@Composable
fun ModeHeader(mode: ForecastMode, onMode: (ForecastMode) -> Unit) {
    Row(
        Modifier.fillMaxWidth().padding(start = 14.dp, end = 8.dp, top = 6.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        GlyphIcon(mode.glyph, 13.dp, Color.White.copy(alpha = .6f))
        Spacer(Modifier.width(6.dp))
        Text(
            tr(mode.title).uppercase(), fontSize = 12.sp, fontWeight = FontWeight.Medium,
            color = Color.White.copy(alpha = .6f), letterSpacing = .3.sp, modifier = Modifier.weight(1f),
        )
        ForecastMode.entries.forEach { m ->
            val selected = m == mode
            val bg by animateColorAsState(if (selected) Color.White.copy(alpha = .92f) else Color.White.copy(alpha = .12f), tween(220), label = "bg")
            val fg by animateColorAsState(if (selected) Color(0xFF1C3D66) else Color.White, tween(220), label = "fg")
            Box(
                Modifier
                    .padding(horizontal = 3.dp)
                    .size(30.dp)
                    .clip(CircleShape)
                    .background(bg)
                    .clickable(remember { MutableInteractionSource() }, null) { onMode(m) },
                contentAlignment = Alignment.Center,
            ) {
                GlyphIcon(m.glyph, 15.dp, fg)
            }
        }
    }
}

// ---------- Stundenspalten fuer Niederschlag und Wind ----------

/** Eine Stunde in der Niederschlagsansicht: Balken nach Menge, darunter Wahrscheinlichkeit und mm. */
@Composable
fun PrecipHour(label: String, h: Hour, scaleMm: Double, delayMs: Long) {
    val grow by rememberReveal(delayMs, 650)
    val amount = if (h.precip.isNaN()) 0.0 else h.precip
    val target = (amount / scaleMm).toFloat().coerceIn(0f, 1f)
    val level by animateFloatAsState(target, tween(600), label = "lvl")
    Column(Modifier.width(62.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Text(label, fontSize = 13.sp, fontWeight = FontWeight.Medium, maxLines = 1)
        Spacer(Modifier.height(7.dp))
        Canvas(Modifier.width(16.dp).height(44.dp)) {
            val r = CornerRadius(4.dp.toPx())
            drawRoundRect(Color.Black.copy(alpha = .18f), cornerRadius = r)
            val h0 = if (amount > 0) (size.height * level * grow).coerceAtLeast(3.dp.toPx() * grow) else 0f
            if (h0 > 0f) {
                drawRoundRect(
                    Brush.verticalGradient(listOf(Color(0xFF9BE3FF), Color(0xFF0A84FF)), size.height - h0, size.height),
                    Offset(0f, size.height - h0), Size(size.width, h0), r,
                )
            }
        }
        Spacer(Modifier.height(4.dp))
        Text(
            if (h.pop.isNaN()) "–" else "${(h.pop / 10).toInt() * 10} %",
            fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = RainBlue, maxLines = 1,
        )
        Text(
            if (amount < .05) "0" else String.format(java.util.Locale.getDefault(), "%.1f", amount),
            fontSize = 16.sp, fontWeight = FontWeight.Medium, maxLines = 1,
        )
    }
}

/** Eine Stunde in der Windansicht: Pfeil in Zugrichtung, Geschwindigkeit, Boeen. */
@Composable
fun WindHour(label: String, h: Hour, speed: Double, delayMs: Long) {
    val turn by rememberReveal(delayMs, 900)
    Column(Modifier.width(62.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Text(label, fontSize = 13.sp, fontWeight = FontWeight.Medium, maxLines = 1)
        Spacer(Modifier.height(7.dp))
        Box(Modifier.height(44.dp), contentAlignment = Alignment.Center) {
            if (!h.windDir.isNaN()) {
                // Meteorologisch zaehlt die Herkunft; der Pfeil zeigt, wohin der Wind weht
                GlyphIcon(Glyph.ARROW, 22.dp, WindGreen, Modifier.rotate(((h.windDir + 180) % 360).toFloat() * turn))
            }
        }
        Spacer(Modifier.height(4.dp))
        Text(speed.int(), fontSize = 18.sp, fontWeight = FontWeight.Medium, maxLines = 1)
        Text(
            tr(R.string.gust_short, h.gust.int()),
            fontSize = 11.sp, color = Color.White.copy(alpha = .62f), maxLines = 1,
        )
    }
}

// ---------- Tageszeilen fuer Niederschlag und Wind ----------

/** Tageszeile Niederschlag: Wahrscheinlichkeit links, Balken nach Tagessumme, Menge rechts. */
@Composable
fun PrecipDayRow(d: Day, maxMm: Double, delayMs: Long, modifier: Modifier = Modifier) {
    val grow by rememberReveal(delayMs, 700)
    val amount = if (d.precip.isNaN()) 0.0 else d.precip
    val target = (amount / maxMm).toFloat().coerceIn(0f, 1f)
    val level by animateFloatAsState(target, tween(700), label = "day")
    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        Text(
            if (d.pop.isNaN()) "–" else "${(d.pop / 10).toInt() * 10} %",
            fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = RainBlue,
            textAlign = TextAlign.End, modifier = Modifier.width(48.dp),
        )
        Spacer(Modifier.width(9.dp))
        Canvas(Modifier.weight(1f).height(14.dp)) {
            val barH = 6.dp.toPx()
            val top = (size.height - barH) / 2
            val corner = CornerRadius(barH / 2)
            drawRoundRect(Color.Black.copy(alpha = .20f), Offset(0f, top), Size(size.width, barH), corner)
            if (amount >= .05) {
                val wd = (size.width * level * grow).coerceAtLeast(barH * grow)
                drawRoundRect(Brush.horizontalGradient(listOf(Color(0xFF9BE3FF), Color(0xFF0A84FF)), 0f, size.width), Offset(0f, top), Size(wd, barH), corner)
            }
        }
        Spacer(Modifier.width(9.dp))
        Text(mm(amount), fontSize = 15.sp, fontWeight = FontWeight.Medium, textAlign = TextAlign.End, modifier = Modifier.width(64.dp), maxLines = 1)
    }
}

/** Tageszeile Wind: Richtung, Spitzenwind links, Balken bis zu den Boeen, Boeen rechts. */
@Composable
fun WindDayRow(d: Day, maxGust: Double, delayMs: Long, modifier: Modifier = Modifier) {
    val grow by rememberReveal(delayMs, 700)
    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.width(20.dp), contentAlignment = Alignment.Center) {
            if (!d.windDir.isNaN()) GlyphIcon(Glyph.ARROW, 14.dp, WindGreen, Modifier.rotate(((d.windDir + 180) % 360).toFloat()))
        }
        Text(d.windMax.int(), fontSize = 17.sp, fontWeight = FontWeight.Medium, textAlign = TextAlign.End, modifier = Modifier.width(28.dp))
        Spacer(Modifier.width(9.dp))
        Canvas(Modifier.weight(1f).height(14.dp)) {
            val barH = 4.5.dp.toPx()
            val top = (size.height - barH) / 2
            val corner = CornerRadius(barH / 2)
            val span = maxGust.toFloat().coerceAtLeast(10f)
            drawRoundRect(Color.Black.copy(alpha = .20f), Offset(0f, top), Size(size.width, barH), corner)
            fun x(v: Double) = if (v.isNaN()) 0f else (v.toFloat() / span * size.width).coerceIn(0f, size.width)
            drawRoundRect(WindGreen.copy(alpha = .38f), Offset(0f, top), Size(x(d.gustMax) * grow, barH), corner)
            drawRoundRect(WindGreen, Offset(0f, top), Size(x(d.windMax) * grow, barH), corner)
        }
        Spacer(Modifier.width(9.dp))
        Text(
            tr(R.string.gust_short, d.gustMax.int()),
            fontSize = 14.sp, fontWeight = FontWeight.Medium, color = Color.White.copy(alpha = .7f),
            textAlign = TextAlign.End, modifier = Modifier.width(52.dp), maxLines = 1,
        )
    }
}
