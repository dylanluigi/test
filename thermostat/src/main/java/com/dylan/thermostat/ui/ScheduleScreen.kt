package com.dylan.thermostat.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.dylan.thermostat.data.ConnState
import com.dylan.thermostat.data.ThermostatState

/** Mirrors the fixed timetable in the firmware (thermostat.yaml → time: on_time). */
private data class Period(val startH: Float, val endH: Float)
private val WEEKDAY_COMFORT = Period(6.5f, 23f)
private val WEEKEND_COMFORT = Period(8.5f, 23f)

@Composable
fun ScheduleScreen(s: ThermostatState, conn: ConnState, vm: ThermostatViewModel) {
    val canControl = conn is ConnState.Connected
    ScreenHeader("Day & night", "Schedule") { StatusPill(conn, s.online) }

    SoftCard(Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("Automatic schedule", style = Type.Card)
                Text(
                    if (s.scheduleEnabled == true) "Switches between Comfort and Eco by itself"
                    else "Off: the target stays where you set it",
                    style = Type.Sub,
                )
            }
            Spacer(Modifier.width(12.dp))
            PowerToggle(s.scheduleEnabled, vm::setSchedule, canControl)
        }
    }

    Spacer(Modifier.height(12.dp))
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        TempCard(Modifier.weight(1f), Glyph.Sun, Palette.Accent, Palette.AccentSoft, "Comfort", "Daytime", s.comfortTemp, canControl) { vm.setComfort(it) }
        TempCard(Modifier.weight(1f), Glyph.Moon, Palette.Cool, Palette.CoolSoft, "Eco", "Night", s.ecoTemp, canControl) { vm.setEco(it) }
    }

    Spacer(Modifier.height(12.dp))
    SoftCard(Modifier.fillMaxWidth().alpha(if (s.scheduleEnabled == false) 0.45f else 1f)) {
        Text("Timetable", style = Type.Card)
        Spacer(Modifier.height(16.dp))
        DayBar("Mon – Fri", WEEKDAY_COMFORT)
        Spacer(Modifier.height(14.dp))
        DayBar("Sat – Sun", WEEKEND_COMFORT)
        Spacer(Modifier.height(6.dp))
        Row(Modifier.fillMaxWidth().padding(start = 84.dp)) {
            listOf("00", "06", "12", "18", "24").forEachIndexed { i, t ->
                Text(t, style = Type.Sub.copy(fontSize = 11.sp), modifier = if (i < 4) Modifier.weight(1f) else Modifier)
            }
        }
        Spacer(Modifier.height(18.dp))
        EventRow(Glyph.Sun, Palette.Accent, Palette.AccentSoft, "06:30", "Mon – Fri", "Comfort ${s.comfortTemp.deg()}")
        EventRow(Glyph.Sun, Palette.Accent, Palette.AccentSoft, "08:30", "Sat – Sun", "Comfort ${s.comfortTemp.deg()}")
        EventRow(Glyph.Moon, Palette.Cool, Palette.CoolSoft, "23:00", "Every day", "Eco ${s.ecoTemp.deg()}")
    }
    Spacer(Modifier.height(10.dp))
    Text(
        "Changing Comfort or Eco takes effect at the next switch time. The times themselves live in the thermostat firmware.",
        style = Type.Sub, modifier = Modifier.padding(horizontal = 8.dp),
    )
}

@Composable
private fun TempCard(
    modifier: Modifier, glyph: Glyph, tint: Color, bubble: Color,
    title: String, sub: String, value: Float?, enabled: Boolean, onSet: (Float) -> Unit,
) {
    SoftCard(modifier, padding = 16.dp) {
        IconBubble(glyph, tint, bubble)
        Spacer(Modifier.height(14.dp))
        Text(title, style = Type.Card.copy(fontSize = 16.sp))
        Text(sub, style = Type.Sub)
        Spacer(Modifier.height(6.dp))
        Text("${value.deg()}C", style = Type.Big)
        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            RoundButton(Glyph.Minus, { value?.let { onSet(it - 0.5f) } }, bg = Palette.Bg, size = 44.dp, enabled = enabled && value != null)
            RoundButton(Glyph.Plus, { value?.let { onSet(it + 0.5f) } }, bg = tint, tint = Color.White, size = 44.dp, enabled = enabled && value != null)
        }
    }
}

@Composable
private fun DayBar(label: String, comfort: Period) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(label, style = Type.Body, modifier = Modifier.width(84.dp))
        Canvas(Modifier.weight(1f).height(26.dp)) {
            val r = CornerRadius(size.height / 2)
            drawRoundRect(Palette.CoolSoft, cornerRadius = r)
            val x0 = size.width * comfort.startH / 24f
            val x1 = size.width * comfort.endH / 24f
            drawRoundRect(Palette.Accent, topLeft = Offset(x0, 0f), size = Size(x1 - x0, size.height), cornerRadius = r)
        }
    }
}

@Composable
private fun EventRow(glyph: Glyph, tint: Color, bubble: Color, time: String, days: String, what: String) {
    Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        IconBubble(glyph, tint, bubble, size = 38.dp)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(time, style = Type.Body.copy(fontWeight = FontWeight.SemiBold, fontSize = 16.sp))
            Text(days, style = Type.Sub)
        }
        Text(what, style = Type.Body.copy(fontWeight = FontWeight.Medium))
    }
}
