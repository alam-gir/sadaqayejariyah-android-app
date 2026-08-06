package com.example.sadaqayejariyah.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.outlined.EmojiEvents
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.MenuBook
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import com.example.sadaqayejariyah.core.localization.LocalAppStrings
import kotlin.math.cos
import kotlin.math.sin

enum class MainTab(val route: String) {
    HOME("home"), TASBIH("tasbih"), COMPETITION("competition"), BLOGS("blogs"), PROFILE("profile")
}

/** Simple prayer-beads glyph (a ring of beads) — Material Icons has no tasbih icon. */
@Composable
fun TasbihGlyph(tint: Color, filled: Boolean, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier.size(24.dp)) {
        val radius = size.minDimension / 2.4f
        val center = Offset(size.width / 2f, size.height / 2f)
        val beadCount = 10
        val beadRadius = if (filled) size.minDimension * 0.09f else size.minDimension * 0.07f
        for (i in 0 until beadCount) {
            val angle = 2 * Math.PI * i / beadCount - Math.PI / 2
            val x = center.x + (radius * cos(angle)).toFloat()
            val y = center.y + (radius * sin(angle)).toFloat()
            if (filled) {
                drawCircle(tint, radius = beadRadius, center = Offset(x, y))
            } else {
                drawCircle(tint, radius = beadRadius, center = Offset(x, y), style = Stroke(width = 1.6.dp.toPx()))
            }
        }
        // hanging tassel bead
        drawCircle(tint, radius = beadRadius * 1.1f, center = Offset(center.x, center.y + radius * 0.15f))
    }
}

@Composable
fun AppBottomNavBar(current: MainTab, onSelect: (MainTab) -> Unit) {
    val strings = LocalAppStrings.current
    NavigationBar(
        containerColor = MaterialTheme.colorScheme.surface,
        tonalElevation = 3.dp,
    ) {
        val tabs = listOf(
            Triple(MainTab.HOME, strings.nav.home, 0),
            Triple(MainTab.TASBIH, strings.nav.tasbih, 1),
            Triple(MainTab.COMPETITION, strings.nav.competition, 2),
            Triple(MainTab.BLOGS, strings.nav.blogs, 3),
            Triple(MainTab.PROFILE, strings.nav.profile, 4),
        )
        tabs.forEach { (tab, label, kind) ->
            val selected = current == tab
            NavigationBarItem(
                selected = selected,
                onClick = { onSelect(tab) },
                icon = {
                    val tint = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                    when (kind) {
                        0 -> Icon(if (selected) Icons.Filled.Home else Icons.Outlined.Home, contentDescription = label, tint = tint)
                        1 -> TasbihGlyph(tint = tint, filled = selected)
                        2 -> Icon(if (selected) Icons.Filled.EmojiEvents else Icons.Outlined.EmojiEvents, contentDescription = label, tint = tint)
                        3 -> Icon(if (selected) Icons.Filled.MenuBook else Icons.Outlined.MenuBook, contentDescription = label, tint = tint)
                        else -> Icon(if (selected) Icons.Filled.Person else Icons.Outlined.Person, contentDescription = label, tint = tint)
                    }
                },
                label = { Text(label, style = MaterialTheme.typography.labelSmall) },
                colors = NavigationBarItemDefaults.colors(
                    selectedIconColor = MaterialTheme.colorScheme.primary,
                    selectedTextColor = MaterialTheme.colorScheme.primary,
                    indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                    unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            )
        }
    }
}
