package com.example.sadaqayejariyah.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import com.example.sadaqayejariyah.R
import kotlin.math.cos
import kotlin.math.sin

/**
 * Faint corner watermark used as decorative header art across Home, Profile, Tasbih, etc.
 * Deliberately quiet — a whisper of texture behind the real content, never competing with it.
 */
@Composable
fun MosqueSkylineBackground(
    modifier: Modifier = Modifier,
    alpha: Float = 0.10f,
) {
    Box(modifier = modifier) {
        Image(
            painter = painterResource(R.drawable.mosque_skyline),
            contentDescription = null,
            modifier = Modifier
                .fillMaxHeight(0.95f)
                .align(Alignment.BottomEnd),
            alignment = Alignment.BottomEnd,
            contentScale = ContentScale.FillHeight,
            alpha = alpha,
        )
    }
}

/**
 * Fills an otherwise-empty image slot (a blog with no cover, a competition/donation banner
 * before an admin uploads one) with the brand mosque illustration instead of a blank box,
 * so no card ever looks unfinished.
 */
@Composable
fun MosqueFallbackImage(
    modifier: Modifier = Modifier,
    backgroundColor: Color = MaterialTheme.colorScheme.primaryContainer,
    padding: androidx.compose.ui.unit.Dp = 0.dp,
) {
    Box(
        modifier = modifier.background(backgroundColor),
        contentAlignment = Alignment.Center,
    ) {
        Image(
            painter = painterResource(R.drawable.mosque_skyline),
            contentDescription = null,
            modifier = Modifier.fillMaxSize().padding(padding),
            contentScale = ContentScale.Crop,
        )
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
