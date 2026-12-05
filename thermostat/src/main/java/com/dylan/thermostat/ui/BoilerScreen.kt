package com.dylan.thermostat.ui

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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.dylan.thermostat.data.ConnState
import com.dylan.thermostat.data.EnergyRecord
import com.dylan.thermostat.data.ThermostatState

@Composable
fun BoilerScreen(s: ThermostatState, conn: ConnState, history: List<EnergyRecord> = emptyList()) {
    ScreenHeader("OpenTherm", "Boiler") { StatusPill(conn, s.online) }

    SoftCard(Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("Flow temperature", style = Type.Sub.copy(fontSize = 14.sp))
                Row(verticalAlignment = Alignment.Bottom) {
                    Text(s.flowTemp.deg(1), fontSize = 52.sp, fontWeight = FontWeight.SemiBold, color = Palette.Ink)
                    Spacer(Modifier.width(6.dp))
                    Text("C", style = Type.Sub.copy(fontSize = 18.sp), modifier = Modifier.padding(bottom = 10.dp))
                }
            }
            IconBubble(
                Glyph.Flame,
                if (s.flame == true) androidx.compose.ui.graphics.Color.White else Palette.Muted,
                if (s.flame == true) Palette.Accent else Palette.Bg,
                size = 56.dp,
            )
        }
        Spacer(Modifier.height(4.dp))
        ValuePill(
            if (s.flame == true) "Flame on" else "Flame off",
            bg = if (s.flame == true) Palette.AccentSoft else Palette.Bg,
            fg = if (s.flame == true) Palette.Accent else Palette.Muted,
        )
        Spacer(Modifier.height(20.dp))
        MeterRow("Burner power (modulation)", s.modulation, Palette.Accent)
        Spacer(Modifier.height(14.dp))
        MeterRow("Heat demand from thermostat", s.heatDemand, Palette.Cool)
    }

    Spacer(Modifier.height(16.dp))
    Text("Details", style = Type.Card, modifier = Modifier.padding(start = 4.dp, bottom = 12.dp))
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        SettingRow(Glyph.Gauge, Palette.Accent, Palette.AccentSoft, "Flow requested", "What the thermostat asks for", "${s.flowRequest.deg(0)}C")
        SettingRow(Glyph.Thermo, Palette.Cool, Palette.CoolSoft, "Return temperature", "Water coming back", "${s.returnTemp.deg(0)}C")
        SettingRow(Glyph.Sun, Palette.Muted, Palette.Bg, "Outside temperature", s.outsideSource?.let { "From $it" } ?: "Used for the weather curve", "${s.outsideTemp.deg(0)}C")
        SettingRow(Glyph.Drop, Palette.Water, Palette.WaterSoft, "Hot water", if (s.dhwActive == true) "Heating tap water now" else "Idle", "${s.dhwSetpoint.deg(0)}C")
        SettingRow(
            Glyph.Link, if (s.boilerLink == false) Palette.Accent else Palette.Good,
            if (s.boilerLink == false) Palette.AccentSoft else Palette.GoodSoft,
            "OpenTherm link", "Thermostat ↔ boiler", when (s.boilerLink) { true -> "OK"; false -> "Lost"; null -> "--" },
        )
        SettingRow(
            Glyph.Alert, if (s.boilerFault == true) Palette.Accent else Palette.Muted,
            if (s.boilerFault == true) Palette.AccentSoft else Palette.Bg,
            "Boiler fault", "Reported by the boiler", when (s.boilerFault) { true -> "FAULT"; false -> "None"; null -> "--" },
        )
    }

    Spacer(Modifier.height(16.dp))
    EnergySection(s, history)
}

@Composable
private fun MeterRow(label: String, value: Float?, color: androidx.compose.ui.graphics.Color) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(label, style = Type.Body, modifier = Modifier.weight(1f))
        Text(value.pct(), style = Type.Body.copy(fontWeight = FontWeight.SemiBold))
    }
    Spacer(Modifier.height(8.dp))
    Meter((value ?: 0f) / 100f, color, Modifier.fillMaxWidth())
}
