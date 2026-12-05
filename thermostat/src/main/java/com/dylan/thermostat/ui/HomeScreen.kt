package com.dylan.thermostat.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.dylan.thermostat.data.ConnState
import com.dylan.thermostat.data.ThermostatState
import java.time.LocalTime

@Composable
fun HomeScreen(
    s: ThermostatState,
    conn: ConnState,
    vm: ThermostatViewModel,
    openBoiler: () -> Unit,
    openSchedule: () -> Unit,
) {
    val canControl = conn is ConnState.Connected
    val hour = LocalTime.now().hour
    val greeting = when (hour) {
        in 5..11 -> "Good morning"
        in 12..19 -> "Good afternoon"
        else -> "Good evening"
    }

    ScreenHeader(greeting, "Your home") { StatusPill(conn, s.online) }

    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Chip("Heat", selected = s.heatingOn, onClick = { vm.setHeating(true) })
        Chip("Off", selected = s.mode == "off", onClick = { vm.setHeating(false) })
    }
    Spacer(Modifier.height(16.dp))

    // ---- main dial card
    SoftCard(Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("Heating", style = Type.Card.copy(fontSize = 20.sp))
                Text(actionText(s), style = Type.Sub.copy(fontSize = 14.sp))
            }
            PowerToggle(s.mode?.let { it == "heat" }, onChange = vm::setHeating, enabled = canControl)
        }
        TemperatureDial(
            target = s.target,
            room = s.roomTemp,
            active = s.heatingOn,
            enabled = canControl,
            onSet = vm::setTarget,
            modifier = Modifier.padding(vertical = 4.dp),
        )
        // stepper bar
        Row(
            Modifier.fillMaxWidth().clip(CircleShape).background(Palette.Bg).padding(6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            RoundButton(Glyph.Minus, { s.target?.let { vm.setTarget(it - 0.5f) } }, enabled = canControl && s.target != null)
            Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(if (s.flame == true) "Boiler burning" else "Boiler resting", style = Type.Body.copy(fontWeight = FontWeight.Medium))
                Text("Flow ${s.flowTemp.deg(0)}C", style = Type.Sub)
            }
            RoundButton(Glyph.Plus, { s.target?.let { vm.setTarget(it + 0.5f) } }, bg = Palette.Accent, tint = Color.White, enabled = canControl && s.target != null)
        }
    }

    Spacer(Modifier.height(16.dp))
    Text("Devices", style = Type.Card, modifier = Modifier.padding(start = 4.dp, bottom = 12.dp))

    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        MiniCard(
            Modifier.weight(1f), Glyph.Thermo, Palette.Accent, Palette.AccentSoft,
            title = "Room", sub = "Main unit sensor", pill = "${s.roomTemp.deg()}C",
            extra = "Humidity ${s.humidity?.let { "%.0f%%".format(it) } ?: "--"}",
        )
        MiniCard(
            Modifier.weight(1f), Glyph.Flame,
            if (s.flame == true) Palette.Accent else Palette.Muted,
            if (s.flame == true) Palette.AccentSoft else Palette.Bg,
            title = "Boiler", sub = if (s.flame == true) "Burning" else "Not burning",
            pill = "${s.flowTemp.deg(0)}C flow", onClick = openBoiler,
        )
    }
    Spacer(Modifier.height(12.dp))
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        MiniCard(
            Modifier.weight(1f), Glyph.Drop, Palette.Water, Palette.WaterSoft,
            title = "Hot water", sub = if (s.dhwActive == true) "Heating water now" else "Ready",
            pill = "Set ${s.dhwSetpoint.deg(0)}C",
            toggle = s.dhwEnabled, onToggle = vm::setDhw, enabled = canControl,
        )
        MiniCard(
            Modifier.weight(1f), Glyph.Clock, Palette.Cool, Palette.CoolSoft,
            title = "Schedule", sub = "${s.comfortTemp.deg()} day · ${s.ecoTemp.deg()} night",
            pill = if (s.scheduleEnabled == true) "Automatic" else "Manual",
            toggle = s.scheduleEnabled, onToggle = vm::setSchedule, enabled = canControl, onClick = openSchedule,
        )
    }
}

private fun actionText(s: ThermostatState): String = when {
    s.online == false -> "Thermostat is offline"
    s.mode == "off" -> "Heating is switched off"
    s.action == "heating" && s.flame == true -> "Warming up to ${s.target.deg()}C"
    s.action == "heating" -> "Heat requested, boiler resting"
    s.action == "idle" -> "At temperature"
    else -> "Waiting for data"
}

@Composable
private fun MiniCard(
    modifier: Modifier,
    glyph: Glyph,
    tint: Color,
    bubble: Color,
    title: String,
    sub: String,
    pill: String,
    extra: String? = null,
    toggle: Boolean? = null,
    onToggle: ((Boolean) -> Unit)? = null,
    enabled: Boolean = true,
    onClick: (() -> Unit)? = null,
) {
    SoftCard(modifier, padding = 16.dp, onClick = onClick) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconBubble(glyph, tint, bubble)
            Spacer(Modifier.weight(1f))
            if (onToggle != null) PowerToggle(toggle, onToggle, enabled)
        }
        Spacer(Modifier.height(18.dp))
        Text(title, style = Type.Card.copy(fontSize = 16.sp))
        Text(sub, style = Type.Sub, maxLines = 1)
        if (extra != null) Text(extra, style = Type.Sub, maxLines = 1)
        Spacer(Modifier.height(14.dp))
        Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
            ValuePill(pill, Modifier.fillMaxWidth())
        }
        Spacer(Modifier.width(0.dp))
    }
}
