package com.dylan.thermostat.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import java.util.Locale

object Palette {
    val Bg = Color(0xFFF2F2EF)
    val Card = Color(0xFFFFFFFF)
    val Ink = Color(0xFF141414)
    val Muted = Color(0xFF8E8E8A)
    val Line = Color(0xFFE5E5E0)
    val Accent = Color(0xFFF2542D)
    val AccentSoft = Color(0xFFFDE8E1)
    val Cool = Color(0xFF3F7BF5)
    val CoolSoft = Color(0xFFE4ECFE)
    val Water = Color(0xFF16A3C9)
    val WaterSoft = Color(0xFFDDF3F9)
    val Good = Color(0xFF2FB463)
    val GoodSoft = Color(0xFFDDF5E7)
    val Dark = Color(0xFF1B1B1D)
    val DarkItem = Color(0xFF2E2E31)
}

@Composable
fun ThermoTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = lightColorScheme(
            primary = Palette.Accent,
            onPrimary = Color.White,
            background = Palette.Bg,
            surface = Palette.Card,
            onSurface = Palette.Ink,
            onBackground = Palette.Ink,
        ),
        typography = Typography(
            bodyLarge = TextStyle(fontSize = 16.sp, color = Palette.Ink),
            bodyMedium = TextStyle(fontSize = 14.sp, color = Palette.Ink),
        ),
        content = content,
    )
}

object Type {
    val Title = TextStyle(fontSize = 32.sp, fontWeight = FontWeight.SemiBold, color = Palette.Ink, lineHeight = 36.sp)
    val Card = TextStyle(fontSize = 18.sp, fontWeight = FontWeight.SemiBold, color = Palette.Ink)
    val Body = TextStyle(fontSize = 14.sp, color = Palette.Ink)
    val Sub = TextStyle(fontSize = 13.sp, color = Palette.Muted)
    val Big = TextStyle(fontSize = 34.sp, fontWeight = FontWeight.SemiBold, color = Palette.Ink)
}

/** "21.5°" or "--" when unknown. */
fun Float?.deg(decimals: Int = 1): String =
    this?.let { String.format(Locale.US, "%.${decimals}f°", it) } ?: "--"

fun Float?.pct(): String = this?.let { String.format(Locale.US, "%.0f%%", it) } ?: "--"
