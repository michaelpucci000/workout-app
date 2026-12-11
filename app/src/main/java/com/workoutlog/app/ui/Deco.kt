package com.workoutlog.app.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Card
import androidx.compose.material3.CardColors
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.foundation.border
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** Arena's card outline: a fine ink border with a thin offset edge underneath, like a stone slab. */
fun Modifier.decoFrame(): Modifier = composed {
    if (!arena) return@composed Modifier
    val ink = LocalExtraColors.current.ink
    val shape = MaterialTheme.shapes.medium
    Modifier
        .drawBehind {
            val o = shape.createOutline(size, layoutDirection, this)
            translate(top = 2.dp.toPx()) { drawOutline(o, ink) }
        }
        .border(1.5.dp, ink, shape)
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

/** Ornamental rule: the Greek key band in Arena, nothing in Classic. */
@Composable
fun DecoRule(modifier: Modifier = Modifier) {
    if (arena) GreekKeyBand(modifier)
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
