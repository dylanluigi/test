package com.dylan.thermostat.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

object Palette {
    val Bg = Color(0xFFF3F5FA)
    val Card = Color(0xFFFFFFFF)
    val Ink = Color(0xFF1C2238)
    val Muted = Color(0xFF8A90A6)
    val Line = Color(0xFFE6E9F2)
    val Accent = Color(0xFF4361EE)
    val AccentSoft = Color(0xFFE8ECFD)
    val Warm = Color(0xFFFF7A45)
    val WarmSoft = Color(0xFFFFEEE6)
    val Good = Color(0xFF22C55E)
    val Bad = Color(0xFFEF4444)
}

@Composable
fun ThermoTheme(content: @Composable () -> Unit) {
    val scheme = lightColorScheme(
        primary = Palette.Accent,
        onPrimary = Color.White,
        secondary = Palette.Warm,
        background = Palette.Bg,
        onBackground = Palette.Ink,
        surface = Palette.Card,
        onSurface = Palette.Ink,
        outline = Palette.Line,
    )
    val type = Typography(
        headlineLarge = TextStyle(fontSize = 30.sp, fontWeight = FontWeight.Bold, color = Palette.Ink),
        titleMedium = TextStyle(fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = Palette.Ink),
        bodyMedium = TextStyle(fontSize = 14.sp, color = Palette.Muted),
        labelMedium = TextStyle(fontSize = 12.sp, fontWeight = FontWeight.Medium, color = Palette.Muted),
    )
    MaterialTheme(colorScheme = scheme, typography = type, content = content)
}
