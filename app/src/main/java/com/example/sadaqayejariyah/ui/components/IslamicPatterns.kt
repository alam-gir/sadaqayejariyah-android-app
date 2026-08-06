package com.example.sadaqayejariyah.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import kotlin.math.cos
import kotlin.math.sin

/** Faint mosque skyline silhouette used as a decorative header background, matching the mocks. */
@Composable
fun MosqueSkylineBackground(
    modifier: Modifier = Modifier,
    color: Color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.06f),
    backgroundColor: Color = MaterialTheme.colorScheme.background,
) {
    Canvas(modifier = modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height
        val baseline = h * 0.92f

        fun dome(cx: Float, domeW: Float, domeH: Float, minaretH: Float) {
            // minaret
            drawRect(color, topLeft = Offset(cx - domeW * 0.06f, baseline - minaretH), size = androidx.compose.ui.geometry.Size(domeW * 0.12f, minaretH))
            drawCircle(color, radius = domeW * 0.09f, center = Offset(cx, baseline - minaretH))
            // body
            drawRect(color, topLeft = Offset(cx - domeW / 2, baseline - domeH * 0.55f), size = androidx.compose.ui.geometry.Size(domeW, domeH * 0.55f))
            // dome
            drawArc(
                color = color,
                startAngle = 180f,
                sweepAngle = 180f,
                useCenter = true,
                topLeft = Offset(cx - domeW / 2, baseline - domeH),
                size = androidx.compose.ui.geometry.Size(domeW, domeH)
            )
        }

        dome(w * 0.20f, w * 0.16f, h * 0.5f, h * 0.15f)
        dome(w * 0.42f, w * 0.24f, h * 0.72f, h * 0.28f)
        dome(w * 0.66f, w * 0.20f, h * 0.58f, h * 0.20f)
        dome(w * 0.86f, w * 0.14f, h * 0.42f, h * 0.12f)

        drawLine(color, start = Offset(0f, baseline), end = Offset(w, baseline), strokeWidth = 2f)

        // crescent moon (drawn as an offset circle over a background-colored circle to "cut" the crescent)
        drawCircle(color, radius = h * 0.09f, center = Offset(w * 0.78f, h * 0.16f))
        drawCircle(backgroundColor, radius = h * 0.075f, center = Offset(w * 0.815f, h * 0.135f))
    }
}

/** Decorative dashed mandala ring — used behind avatars per the design system. */
@Composable
fun MandalaRing(
    modifier: Modifier = Modifier,
    color: Color = MaterialTheme.colorScheme.primary.copy(alpha = 0.35f),
) {
    Canvas(modifier = modifier) {
        val radius = size.minDimension / 2f
        val center = Offset(size.width / 2f, size.height / 2f)
        // outer dotted ring
        val dots = 36
        for (i in 0 until dots) {
            val angle = (2 * Math.PI * i / dots)
            val r = radius * 0.98f
            val x = center.x + (r * cos(angle)).toFloat()
            val y = center.y + (r * sin(angle)).toFloat()
            drawCircle(color, radius = radius * 0.02f, center = Offset(x, y))
        }
        // inner ring
        drawCircle(
            color = color,
            radius = radius * 0.88f,
            center = center,
            style = Stroke(width = radius * 0.02f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(radius * 0.15f, radius * 0.1f)))
        )
    }
}

@Composable
fun MandalaBackdrop(modifier: Modifier = Modifier, content: @Composable androidx.compose.foundation.layout.BoxScope.() -> Unit) {
    Box(modifier = modifier) {
        MandalaRing(modifier = Modifier.fillMaxSize())
        content()
    }
}
