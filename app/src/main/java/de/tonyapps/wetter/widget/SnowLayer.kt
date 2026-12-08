package de.tonyapps.wetter.widget

import android.content.Context
import android.view.View
import android.widget.RemoteViews
import de.tonyapps.wetter.R
import kotlin.math.abs
import kotlin.math.ln

/**
 * Schnee im Widget als AnimatedVectorDrawable in einem ProgressBar.
 *
 * Ein ViewFlipper mit Bitmaps kommt im Widget nur auf etwa 7 Bilder pro Sekunde, der Schnee
 * sah deshalb abgehackt aus. Ein unbestimmter ProgressBar startet sein Bild selbst, und ein
 * AnimatedVectorDrawable laeuft im Startbildschirm auf dessen RenderThread: volle
 * Bildwiederholrate, kein Bildspeicher, keine Updates aus der App. Pausiert von selbst,
 * wenn das Widget nicht sichtbar ist.
 *
 * Die Bilder erzeugt tools/snow/gen_snow.py, je eins pro Widget-Groesse, damit die
 * Flocken rund bleiben und nicht verzerrt werden.
 */
object SnowLayer {
    private class Variant(val w: Float, val h: Float, val layout: Int)

    private val variants = listOf(
        Variant(158f, 158f, R.layout.widget_snow_s),
        Variant(338f, 158f, R.layout.widget_snow_m),
        Variant(338f, 354f, R.layout.widget_snow_l),
        Variant(338f, 560f, R.layout.widget_snow_xl),
    )

    /** Ab dieser Staerke kommen die grossen, nahen Flocken dazu. */
    private const val HEAVY = .45f

    fun view(context: Context, widthDp: Int, heightDp: Int, snow: Float): RemoteViews {
        val w = widthDp.coerceAtLeast(1).toFloat()
        val h = heightDp.coerceAtLeast(1).toFloat()
        // Naechste Groesse in beiden Richtungen, gemessen als Verhaeltnis
        val variant = variants.minBy { abs(ln(w / it.w)) + abs(ln(h / it.h)) }
        val view = RemoteViews(context.packageName, variant.layout)
        view.setViewVisibility(R.id.snow_near, if (snow >= HEAVY) View.VISIBLE else View.GONE)
        return view
    }
}
