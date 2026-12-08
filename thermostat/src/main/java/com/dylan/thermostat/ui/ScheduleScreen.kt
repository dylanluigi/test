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
import androidx.compose.foundation.clickable
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.TimePickerDefaults
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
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

/** Firmware defaults (thermostat.yaml substitutions), shown until the thermostat reports its own. */
private const val DEF_WEEKDAY = 390   // 06:30
private const val DEF_WEEKEND = 510   // 08:30
private const val DEF_ECO = 1380      // 23:00

private fun hhmm(min: Int): String = "%02d:%02d".format(min / 60, min % 60)

/** Which start time the picker dialog is editing. */
private enum class Slot { Weekday, Weekend, Eco }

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

    val wd = s.weekdayStartMin ?: DEF_WEEKDAY
    val we = s.weekendStartMin ?: DEF_WEEKEND
    val eco = s.ecoStartMin ?: DEF_ECO
    var editing by remember { mutableStateOf<Slot?>(null) }

    Spacer(Modifier.height(12.dp))
    SoftCard(Modifier.fillMaxWidth().alpha(if (s.scheduleEnabled == false) 0.45f else 1f)) {
        Text("Timetable", style = Type.Card)
        Spacer(Modifier.height(16.dp))
        DayBar("Mon – Fri", wd, eco)
        Spacer(Modifier.height(14.dp))
        DayBar("Sat – Sun", we, eco)
        Spacer(Modifier.height(6.dp))
        Row(Modifier.fillMaxWidth().padding(start = 84.dp)) {
            listOf("00", "06", "12", "18", "24").forEachIndexed { i, t ->
                Text(t, style = Type.Sub.copy(fontSize = 11.sp), modifier = if (i < 4) Modifier.weight(1f) else Modifier)
            }
        }
        Spacer(Modifier.height(18.dp))
        EventRow(Glyph.Sun, Palette.Accent, Palette.AccentSoft, hhmm(wd), "Mon – Fri", "Comfort ${s.comfortTemp.deg()}", canControl) { editing = Slot.Weekday }
        EventRow(Glyph.Sun, Palette.Accent, Palette.AccentSoft, hhmm(we), "Sat – Sun", "Comfort ${s.comfortTemp.deg()}", canControl) { editing = Slot.Weekend }
        EventRow(Glyph.Moon, Palette.Cool, Palette.CoolSoft, hhmm(eco), "Every day", "Eco ${s.ecoTemp.deg()}", canControl) { editing = Slot.Eco }
    }
    Spacer(Modifier.height(10.dp))
    Text(
        "Tap a time to change it. Times are saved on the thermostat, so the schedule keeps running without Wi-Fi. " +
            "Changes take effect at the next switch time.",
        style = Type.Sub, modifier = Modifier.padding(horizontal = 8.dp),
    )

    editing?.let { slot ->
        val (title, current) = when (slot) {
            Slot.Weekday -> "Comfort starts (Mon – Fri)" to wd
            Slot.Weekend -> "Comfort starts (Sat – Sun)" to we
            Slot.Eco -> "Eco starts (every night)" to eco
        }
        TimeDialog(title, current, onDismiss = { editing = null }) { m ->
            when (slot) {
                Slot.Weekday -> vm.setWeekdayStart(m)
                Slot.Weekend -> vm.setWeekendStart(m)
                Slot.Eco -> vm.setEcoStart(m)
            }
            editing = null
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TimeDialog(title: String, minutes: Int, onDismiss: () -> Unit, onSet: (Int) -> Unit) {
    val st = rememberTimePickerState(initialHour = minutes / 60, initialMinute = minutes % 60, is24Hour = true)
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Palette.Card,
        title = { Text(title, style = Type.Card) },
        text = {
            TimePicker(
                state = st,
                colors = TimePickerDefaults.colors(
                    clockDialColor = Palette.Bg,
                    selectorColor = Palette.Accent,
                    timeSelectorSelectedContainerColor = Palette.AccentSoft,
                    timeSelectorUnselectedContainerColor = Palette.Bg,
                ),
            )
        },
        confirmButton = { TextButton({ onSet(st.hour * 60 + st.minute) }) { Text("Save", color = Palette.Accent) } },
        dismissButton = { TextButton(onDismiss) { Text("Cancel", color = Palette.Ink) } },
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

/** One day: Comfort from [startMin] until [ecoMin]; wraps past midnight if Eco is earlier than the start. */
@Composable
private fun DayBar(label: String, startMin: Int, ecoMin: Int) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(label, style = Type.Body, modifier = Modifier.width(84.dp))
        Canvas(Modifier.weight(1f).height(26.dp)) {
            val r = CornerRadius(size.height / 2)
            drawRoundRect(Palette.CoolSoft, cornerRadius = r)
            fun seg(a: Int, b: Int) {
                val x0 = size.width * a / 1440f
                val x1 = size.width * b / 1440f
                if (x1 > x0) drawRoundRect(Palette.Accent, topLeft = Offset(x0, 0f), size = Size(x1 - x0, size.height), cornerRadius = r)
            }
            if (ecoMin > startMin) seg(startMin, ecoMin) else { seg(startMin, 1440); seg(0, ecoMin) }
        }
    }
}

@Composable
private fun EventRow(
    glyph: Glyph, tint: Color, bubble: Color, time: String, days: String, what: String,
    enabled: Boolean, onClick: () -> Unit,
) {
    Row(
        Modifier.fillMaxWidth().clickable(enabled = enabled, onClick = onClick).padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconBubble(glyph, tint, bubble, size = 38.dp)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(time, style = Type.Body.copy(fontWeight = FontWeight.SemiBold, fontSize = 16.sp))
            Text(days, style = Type.Sub)
        }
        Text(what, style = Type.Body.copy(fontWeight = FontWeight.Medium))
        if (enabled) {
            Spacer(Modifier.width(10.dp))
            ValuePill("Edit")
        }
    }
}
