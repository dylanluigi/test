package com.dylan.thermostat.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.dylan.thermostat.data.ConnState

@Composable
fun SoftCard(
    modifier: Modifier = Modifier,
    color: Color = Palette.Card,
    padding: Dp = 20.dp,
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(
        modifier
            .clip(RoundedCornerShape(30.dp))
            .background(color)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(padding),
        content = content,
    )
}

/** Orange pill switch with a white power knob, as in the reference designs. */
@Composable
fun PowerToggle(checked: Boolean?, onChange: (Boolean) -> Unit, enabled: Boolean = true) {
    val on = checked == true
    val x by animateDpAsState(if (on) 28.dp else 0.dp, label = "knob")
    val track by animateColorAsState(if (on) Palette.Accent else Palette.Line, label = "track")
    Box(
        Modifier
            .alpha(if (enabled && checked != null) 1f else 0.45f)
            .width(64.dp).height(36.dp)
            .clip(CircleShape)
            .background(track)
            .clickable(enabled = enabled && checked != null) { onChange(!on) }
            .padding(4.dp),
    ) {
        Box(
            Modifier.offset(x = x).size(28.dp).shadow(2.dp, CircleShape).clip(CircleShape).background(Color.White),
            contentAlignment = Alignment.Center,
        ) {
            GlyphIcon(Glyph.Power, if (on) Palette.Ink else Palette.Muted, size = 15.dp)
        }
    }
}

@Composable
fun IconBubble(glyph: Glyph, tint: Color, bg: Color, size: Dp = 44.dp) {
    Box(Modifier.size(size).clip(CircleShape).background(bg), contentAlignment = Alignment.Center) {
        GlyphIcon(glyph, tint, size = size * 0.5f)
    }
}

@Composable
fun RoundButton(glyph: Glyph, onClick: () -> Unit, bg: Color = Palette.Card, tint: Color = Palette.Ink, size: Dp = 52.dp, enabled: Boolean = true) {
    Box(
        Modifier.size(size).alpha(if (enabled) 1f else 0.4f).clip(CircleShape).background(bg)
            .clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) { GlyphIcon(glyph, tint, size = size * 0.42f) }
}

@Composable
fun Chip(text: String, selected: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Box(
        modifier
            .clip(CircleShape)
            .background(if (selected) Palette.Accent else Palette.Card)
            .clickable(onClick = onClick)
            .padding(horizontal = 26.dp, vertical = 14.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(text, color = if (selected) Color.White else Palette.Ink, fontSize = 15.sp, fontWeight = FontWeight.Medium)
    }
}

@Composable
fun ValuePill(text: String, modifier: Modifier = Modifier, bg: Color = Palette.Bg, fg: Color = Palette.Ink) {
    Box(modifier.clip(CircleShape).background(bg).padding(horizontal = 14.dp, vertical = 8.dp), contentAlignment = Alignment.Center) {
        Text(text, color = fg, fontSize = 13.sp, fontWeight = FontWeight.Medium)
    }
}

@Composable
fun StatusPill(conn: ConnState, online: Boolean?) {
    val (label, color) = when {
        conn is ConnState.Connected && online == false -> "Thermostat offline" to Palette.Accent
        conn is ConnState.Connected -> "Online" to Palette.Good
        conn is ConnState.Connecting -> "Connecting" to Color(0xFFF2A62D)
        conn is ConnState.Failed -> "No connection" to Palette.Accent
        else -> "Offline" to Palette.Muted
    }
    Row(
        Modifier.clip(CircleShape).background(Palette.Card).padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(8.dp).clip(CircleShape).background(color))
        Spacer(Modifier.width(8.dp))
        Text(label, fontSize = 13.sp, fontWeight = FontWeight.Medium, color = Palette.Ink)
    }
}

@Composable
fun ScreenHeader(kicker: String, title: String, trailing: @Composable () -> Unit = {}) {
    Row(Modifier.padding(top = 12.dp, bottom = 20.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(kicker, style = Type.Sub.copy(fontSize = 15.sp))
            Spacer(Modifier.height(2.dp))
            Text(title, style = Type.Title)
        }
        trailing()
    }
}

/** Horizontal 0–100 % bar. */
@Composable
fun Meter(fraction: Float, color: Color, modifier: Modifier = Modifier) {
    Box(modifier.height(10.dp).clip(CircleShape).background(Palette.Bg)) {
        Box(
            Modifier.fillMaxWidth(fraction.coerceIn(0f, 1f)).height(10.dp).clip(CircleShape).background(color),
        )
    }
}

@Composable
fun SettingRow(glyph: Glyph, tint: Color, bg: Color, title: String, sub: String?, value: String) {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(26.dp)).background(Palette.Card).padding(14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        IconBubble(glyph, tint, bg)
        Column(Modifier.weight(1f)) {
            Text(title, style = Type.Body.copy(fontWeight = FontWeight.Medium, fontSize = 15.sp))
            if (sub != null) Text(sub, style = Type.Sub)
        }
        Text(value, style = Type.Body.copy(fontWeight = FontWeight.SemiBold, fontSize = 16.sp))
    }
}
