package com.workoutlog.app.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.GenericShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardColors
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.foundation.border
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/** A diamond (square on its point) centred at [c] with half-diagonal [r]. */
fun diamondPath(c: Offset, r: Float) = Path().apply {
    moveTo(c.x, c.y - r); lineTo(c.x + r, c.y); lineTo(c.x, c.y + r); lineTo(c.x - r, c.y); close()
}

/**
 * The deco frame: an outer gilt rule, a fine inner rule and a small gilt diamond on each corner.
 * Drawn over the content, so it works on top of any background.
 */
fun Modifier.decoFrame(inset: Dp = 5.dp, jewels: Boolean = true): Modifier = composed {
    if (arena) {
        // A fine ink outline with a thin offset edge underneath, like a stone slab.
        val ink = LocalExtraColors.current.ink
        val shape = MaterialTheme.shapes.medium
        return@composed Modifier
            .drawBehind {
                val o = shape.createOutline(size, layoutDirection, this)
                translate(top = 2.dp.toPx()) { drawOutline(o, ink) }
            }
            .border(1.5.dp, ink, shape)
    }
    if (!gilded) return@composed Modifier
    val extra = LocalExtraColors.current
    val inner = MaterialTheme.colorScheme.outlineVariant
    drawWithContent {
        drawContent()
        val px = 1.dp.toPx()
        val i = inset.toPx()
        drawRect(extra.giltDim, topLeft = Offset(px / 2, px / 2), size = Size(size.width - px, size.height - px), style = Stroke(px))
        drawRect(inner, topLeft = Offset(i, i), size = Size(size.width - 2 * i, size.height - 2 * i), style = Stroke(px))
        if (jewels) {
            val r = 4.dp.toPx()
            listOf(Offset(0f, 0f), Offset(size.width, 0f), Offset(0f, size.height), Offset(size.width, size.height))
                .forEach { drawPath(diamondPath(it, r), extra.gilt) }
        }
    }
}

/** A Card with the deco frame. Same parameters as the Material card it wraps. */
@Composable
fun DecoCard(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    colors: CardColors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
    content: @Composable ColumnScope.() -> Unit,
) {
    val m = modifier.decoFrame()
    if (onClick != null) Card(onClick = onClick, modifier = m, colors = colors, shape = MaterialTheme.shapes.medium, content = content)
    else Card(modifier = m, colors = colors, shape = MaterialTheme.shapes.medium, content = content)
}

/** Ornamental rule: line, dot, diamond, dot, line. */
@Composable
fun DecoRule(modifier: Modifier = Modifier) {
    if (arena) { GreekKeyBand(modifier); return }
    if (!gilded) return
    val gilt = LocalExtraColors.current.gilt
    Canvas(modifier.fillMaxWidth().height(14.dp)) {
        val y = size.height / 2
        val cx = size.width / 2
        val gap = 20.dp.toPx()
        val px = 1.dp.toPx()
        drawLine(gilt, Offset(0f, y), Offset(cx - gap, y), px)
        drawLine(gilt, Offset(cx + gap, y), Offset(size.width, y), px)
        drawCircle(gilt, 1.6.dp.toPx(), Offset(cx - gap + 6.dp.toPx(), y))
        drawCircle(gilt, 1.6.dp.toPx(), Offset(cx + gap - 6.dp.toPx(), y))
        drawPath(diamondPath(Offset(cx, y), 5.dp.toPx()), gilt, style = Stroke(px))
    }
}

/** Sunburst fan over a half-circle, used above screen titles. */
@Composable
fun Sunburst(modifier: Modifier = Modifier, color: Color = LocalExtraColors.current.gilt, background: Color = MaterialTheme.colorScheme.background) {
    if (!gilded) return
    Canvas(modifier.size(width = 120.dp, height = 44.dp)) { drawSunburst(color, background) }
}

fun DrawScope.drawSunburst(color: Color, background: Color, rays: Int = 7) {
    val origin = Offset(size.width / 2, size.height)
    val len = size.height
    for (k in 0 until rays) {
        val a = PI * (k + 1) / (rays + 1)
        drawLine(color, origin, Offset(origin.x - (cos(a) * len * 1.25).toFloat(), origin.y - (sin(a) * len).toFloat()), 1.dp.toPx())
    }
    val r = size.height * 0.45f
    drawArc(background, 180f, 180f, true, Offset(origin.x - r, origin.y - r), Size(2 * r, 2 * r))
    drawArc(color, 180f, 180f, false, Offset(origin.x - r, origin.y - r), Size(2 * r, 2 * r), style = Stroke(1.dp.toPx()))
}

/** Ribbon with notched ends, for the "move up" flag. */
val RibbonShape = GenericShape { size, _ ->
    val n = size.height * 0.32f
    moveTo(0f, 0f); lineTo(size.width, 0f); lineTo(size.width - n, size.height / 2); lineTo(size.width, size.height)
    lineTo(0f, size.height); lineTo(n, size.height / 2); close()
}

/** A small diamond outline or fill, e.g. behind set numbers. */
@Composable
fun Diamond(size: Dp, color: Color, filled: Boolean, modifier: Modifier = Modifier) {
    Canvas(modifier.size(size)) {
        val c = Offset(this.size.width / 2, this.size.height / 2)
        if (filled) drawPath(diamondPath(c, this.size.width / 2), color)
        else drawPath(diamondPath(c, this.size.width / 2 - 0.5.dp.toPx()), color, style = Stroke(1.dp.toPx()))
    }
}


/** Arena: a gold band with ink edges and a running Greek key (meander). */
@Composable
fun GreekKeyBand(modifier: Modifier = Modifier) {
    val extra = LocalExtraColors.current
    val key = Color(0xFF7A4E10)
    Canvas(modifier.fillMaxWidth().height(16.dp)) {
        drawRect(extra.gilt)
        val px = 1.5.dp.toPx()
        drawLine(extra.ink, Offset(0f, px / 2), Offset(size.width, px / 2), px)
        drawLine(extra.ink, Offset(0f, size.height - px / 2), Offset(size.width, size.height - px / 2), px)
        val u = size.height / 16f
        var x = 0f
        val step = 18 * u
        while (x < size.width) {
            val p = Path().apply {
                moveTo(x + 1 * u, 13.5f * u); lineTo(x + 15 * u, 13.5f * u); lineTo(x + 15 * u, 2.5f * u)
                lineTo(x + 4.5f * u, 2.5f * u); lineTo(x + 4.5f * u, 9.5f * u); lineTo(x + 11.5f * u, 9.5f * u)
                lineTo(x + 11.5f * u, 6f * u); lineTo(x + 8f * u, 6f * u)
            }
            drawPath(p, key, style = Stroke(1.6f * u))
            x += step
        }
    }
}

/** Arena: a gold coin with an ink rim, behind set numbers and other small markers. */
@Composable
fun Coin(size: Dp, modifier: Modifier = Modifier) {
    val extra = LocalExtraColors.current
    Canvas(modifier.size(size)) {
        drawCircle(extra.gilt)
        drawCircle(extra.ink, style = Stroke(1.5.dp.toPx()), radius = this.size.minDimension / 2 - 0.75.dp.toPx())
    }
}

/** Title bar colors: sky blue in Arena, the default elsewhere. */
@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
fun appBarColors(): androidx.compose.material3.TopAppBarColors =
    if (arena) androidx.compose.material3.TopAppBarDefaults.topAppBarColors(
        containerColor = LocalExtraColors.current.appBar,
        titleContentColor = MaterialTheme.colorScheme.primary,
    ) else androidx.compose.material3.TopAppBarDefaults.topAppBarColors()
