package org.gachichio.capsule.ui.capsule

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp

/** Small vector glyphs drawn in code, so the capsule needs no icon library and no emoji font. */
enum class G { PLAY, PAUSE, NEXT, PREV, STOP, END, MIC, CLOSE, DOT }

@Composable
fun Glyph(g: G, color: Color, size: Dp, modifier: Modifier = Modifier) {
    Canvas(modifier.size(size)) {
        val w = this.size.width; val h = this.size.height
        fun tri(x0: Float, x1: Float) = Path().apply { moveTo(x0, h * .2f); lineTo(x1, h / 2); lineTo(x0, h * .8f); close() }
        when (g) {
            G.PLAY -> drawPath(tri(w * .28f, w * .8f), color)
            G.PAUSE -> { drawRoundRect(color, Offset(w * .25f, h * .2f), Size(w * .17f, h * .6f), CornerRadius(2f))
                drawRoundRect(color, Offset(w * .58f, h * .2f), Size(w * .17f, h * .6f), CornerRadius(2f)) }
            G.NEXT -> { drawPath(tri(w * .18f, w * .62f), color); drawRect(color, Offset(w * .66f, h * .2f), Size(w * .12f, h * .6f)) }
            G.PREV -> { drawPath(Path().apply { moveTo(w * .82f, h * .2f); lineTo(w * .38f, h / 2); lineTo(w * .82f, h * .8f); close() }, color)
                drawRect(color, Offset(w * .22f, h * .2f), Size(w * .12f, h * .6f)) }
            G.STOP -> drawRoundRect(color, Offset(w * .25f, h * .25f), Size(w * .5f, h * .5f), CornerRadius(3f))
            G.END -> drawRoundRect(color, Offset(w * .12f, h * .38f), Size(w * .76f, h * .24f), CornerRadius(h * .12f))
            G.MIC -> { drawRoundRect(color, Offset(w * .38f, h * .12f), Size(w * .24f, h * .46f), CornerRadius(w * .12f))
                drawArc(color, 0f, 180f, false, Offset(w * .26f, h * .3f), Size(w * .48f, h * .42f), style = Stroke(w * .07f))
                drawRect(color, Offset(w * .47f, h * .72f), Size(w * .06f, h * .14f)) }
            G.CLOSE -> { drawLine(color, Offset(w * .25f, h * .25f), Offset(w * .75f, h * .75f), w * .1f)
                drawLine(color, Offset(w * .75f, h * .25f), Offset(w * .25f, h * .75f), w * .1f) }
            G.DOT -> drawCircle(color, w * .32f)
        }
    }
}
