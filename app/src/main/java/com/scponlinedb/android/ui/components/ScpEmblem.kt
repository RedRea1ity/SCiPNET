package com.scponlinedb.android.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.scponlinedb.android.ui.theme.LocalScpPalette

/**
 * Geometric SCP Foundation containment emblem (CC BY-SA 3.0 derivative).
 */
@Composable
fun ScpEmblem(
    modifier: Modifier = Modifier,
    size: Dp = 32.dp,
    inkColor: Color = LocalScpPalette.current.inkPrimary,
    accentColor: Color = LocalScpPalette.current.crimson
) {
    Canvas(modifier = modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val cx = w / 2f
        val cy = h / 2f
        val rOuter = w * 0.36f
        val rInner = w * 0.145f
        val strokeMain = (w * 0.048f).coerceAtLeast(1.6f)
        val strokeAccent = (w * 0.052f).coerceAtLeast(1.8f)

        // Outer containment ring
        drawCircle(
            color = inkColor,
            radius = rOuter,
            center = Offset(cx, cy),
            style = Stroke(width = strokeMain)
        )

        // Three inward arrows + outer brackets at 0, 120, 240 degrees
        listOf(0f, 120f, 240f).forEach { deg ->
            rotate(degrees = deg, pivot = Offset(cx, cy)) {
                // Outer bracket cap
                val capPath = Path().apply {
                    moveTo(cx - w * 0.11f, cy - rOuter)
                    lineTo(cx - w * 0.085f, cy - rOuter - w * 0.105f)
                    lineTo(cx + w * 0.085f, cy - rOuter - w * 0.105f)
                    lineTo(cx + w * 0.11f, cy - rOuter)
                }
                drawPath(
                    path = capPath,
                    color = inkColor,
                    style = Stroke(width = strokeMain, cap = StrokeCap.Square)
                )

                // Inward arrow
                val arrowPath = Path().apply {
                    moveTo(cx - w * 0.032f, cy - rOuter + w * 0.015f)
                    lineTo(cx + w * 0.032f, cy - rOuter + w * 0.015f)
                    lineTo(cx + w * 0.032f, cy - rInner - w * 0.10f)
                    lineTo(cx + w * 0.095f, cy - rInner - w * 0.10f)
                    lineTo(cx, cy - rInner - w * 0.012f)
                    lineTo(cx - w * 0.095f, cy - rInner - w * 0.10f)
                    lineTo(cx - w * 0.032f, cy - rInner - w * 0.10f)
                    close()
                }
                drawPath(path = arrowPath, color = inkColor)
            }
        }

        // Inner crimson containment ring
        drawCircle(
            color = accentColor,
            radius = rInner,
            center = Offset(cx, cy),
            style = Stroke(width = strokeAccent)
        )
    }
}
