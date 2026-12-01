package com.dylan.thermostat.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.LocalFireDepartment
import androidx.compose.material.icons.outlined.PowerSettingsNew
import androidx.compose.material.icons.outlined.Remove
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.WaterDrop
import androidx.compose.material.icons.outlined.WbSunny
import androidx.compose.material.icons.outlined.NightsStay
import androidx.compose.material3.Icon
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.dylan.thermostat.data.Conn
import com.dylan.thermostat.data.Limits
import com.dylan.thermostat.data.ThermoState
import java.util.Calendar

data class Actions(
    val setTarget: (Float) -> Unit,
    val setHeating: (Boolean) -> Unit,
    val setHotWater: (Boolean) -> Unit,
    val setSchedule: (Boolean) -> Unit,
    val openSettings: () -> Unit,
)

@Composable
fun HomeScreen(s: ThermoState, conn: Conn, error: String?, act: Actions) {
    val live = conn == Conn.Connected && s.online == true
    Column(
        Modifier
            .fillMaxSize()
            .background(Palette.Bg)
            .verticalScroll(rememberScrollState())
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = 20.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Header(conn, s.online, act.openSettings)
        if (error != null) Banner(error)
        DialCard(s, live, act)
        Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            ToggleCard(
                Modifier.weight(1f), "Heating",
                if (s.heatingOn) (if (s.isHeating) "Heating now" else "On · idle") else "Off",
                Icons.Outlined.PowerSettingsNew, s.heatingOn, live, act.setHeating,
            )
            ToggleCard(
                Modifier.weight(1f), "Hot water",
                if (s.hotWater == true) "On" else "Off",
                Icons.Outlined.WaterDrop, s.hotWater == true, live, act.setHotWater,
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            ToggleCard(
                Modifier.weight(1f), "Schedule",
                if (s.schedule == true) "Auto comfort / eco" else "Manual",
                Icons.Outlined.CalendarMonth, s.schedule == true, live, act.setSchedule,
            )
            BoilerCard(Modifier.weight(1f), s)
        }
        PresetRow(s, live, act.setTarget)
        StatsCard(s)
        Spacer(Modifier.height(8.dp))
    }
}

@Composable
private fun Header(conn: Conn, online: Boolean?, onSettings: () -> Unit) {
    val h = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
    val greet = when (h) { in 5..11 -> "Good morning,"; in 12..19 -> "Good afternoon,"; else -> "Good evening," }
    Row(Modifier.fillMaxWidth().padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text("$greet Dylan", style = androidx.compose.material3.MaterialTheme.typography.bodyMedium)
            Text("Thermostat", style = androidx.compose.material3.MaterialTheme.typography.headlineLarge)
        }
        StatusPill(conn, online)
        Spacer(Modifier.width(10.dp))
        Box(
            Modifier.size(44.dp).shadow(6.dp, CircleShape, ambientColor = Color(0x22000000))
                .clip(CircleShape).background(Palette.Card).clickable(onClick = onSettings),
            contentAlignment = Alignment.Center,
        ) { Icon(Icons.Outlined.Settings, "Settings", tint = Palette.Ink) }
    }
}

@Composable
private fun StatusPill(conn: Conn, online: Boolean?) {
    val (label, color) = when {
        conn == Conn.NoSettings -> "Set up" to Palette.Muted
        conn == Conn.Failed -> "No link" to Palette.Bad
        conn != Conn.Connected -> "Connecting" to Palette.Muted
        online == false -> "Offline" to Palette.Bad
        online == true -> "Online" to Palette.Good
        else -> "Waiting" to Palette.Muted
    }
    Row(
        Modifier.clip(RoundedCornerShape(50)).background(Palette.Card).padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(8.dp).clip(CircleShape).background(color))
        Spacer(Modifier.width(6.dp))
        Text(label, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = Palette.Ink)
    }
}

@Composable
private fun Banner(text: String) {
    Text(
        text,
        Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(Color(0xFFFDECEC)).padding(14.dp),
        color = Palette.Bad, fontSize = 13.sp,
    )
}

@Composable
private fun DialCard(s: ThermoState, live: Boolean, act: Actions) {
    Column(
        Modifier.fillMaxWidth()
            .shadow(12.dp, RoundedCornerShape(32.dp), ambientColor = Color(0x14000000), spotColor = Color(0x14000000))
            .clip(RoundedCornerShape(32.dp)).background(Palette.Card).padding(20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        val line = when {
            s.mode == "off" -> "Heating is off"
            s.isHeating && s.flame == true -> "Heating · boiler burning"
            s.isHeating -> "Heating up"
            s.action == "idle" -> "Idle · room is warm enough"
            else -> " "
        }
        Text(line, color = if (s.isHeating) Palette.Warm else Palette.Muted, fontSize = 14.sp, fontWeight = FontWeight.Medium)
        Spacer(Modifier.height(6.dp))
        Dial(
            target = s.target, room = s.roomTemp, heating = s.isHeating, enabled = live,
            onCommit = act.setTarget, modifier = Modifier.padding(horizontal = 8.dp),
        )
        Row(verticalAlignment = Alignment.CenterVertically) {
            RoundButton(Icons.Outlined.Remove, "Lower", live) { s.target?.let { act.setTarget(it - Limits.STEP) } }
            Spacer(Modifier.width(28.dp))
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(s.humidity?.let { "%.0f%%".format(it) } ?: "--", fontWeight = FontWeight.SemiBold, color = Palette.Ink)
                Text("Humidity", style = androidx.compose.material3.MaterialTheme.typography.labelMedium)
            }
            Spacer(Modifier.width(28.dp))
            RoundButton(Icons.Outlined.Add, "Raise", live) { s.target?.let { act.setTarget(it + Limits.STEP) } }
        }
    }
}

@Composable
private fun RoundButton(icon: ImageVector, desc: String, enabled: Boolean, onClick: () -> Unit) {
    Box(
        Modifier.size(52.dp).clip(CircleShape)
            .background(if (enabled) Palette.AccentSoft else Palette.Line)
            .clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) { Icon(icon, desc, tint = if (enabled) Palette.Accent else Palette.Muted) }
}

@Composable
private fun ToggleCard(
    modifier: Modifier, title: String, subtitle: String, icon: ImageVector,
    on: Boolean, enabled: Boolean, onChange: (Boolean) -> Unit,
) {
    val bg by animateColorAsState(if (on) Palette.Accent else Palette.Card, label = "bg")
    val fg = if (on) Color.White else Palette.Ink
    val sub = if (on) Color.White.copy(alpha = 0.8f) else Palette.Muted
    Column(
        modifier
            .shadow(8.dp, RoundedCornerShape(24.dp), ambientColor = Color(0x12000000), spotColor = Color(0x12000000))
            .clip(RoundedCornerShape(24.dp)).background(bg)
            .clickable(enabled = enabled) { onChange(!on) }
            .padding(16.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(if (on) "On" else "Off", fontSize = 12.sp, color = sub, modifier = Modifier.weight(1f))
            Switch(
                checked = on, onCheckedChange = onChange, enabled = enabled,
                colors = SwitchDefaults.colors(
                    checkedThumbColor = Palette.Accent, checkedTrackColor = Color.White,
                    uncheckedThumbColor = Color.White, uncheckedTrackColor = Palette.AccentSoft,
                    uncheckedBorderColor = Color.Transparent,
                ),
            )
        }
        Spacer(Modifier.height(10.dp))
        Icon(icon, null, tint = fg, modifier = Modifier.size(28.dp))
        Spacer(Modifier.height(10.dp))
        Text(title, color = fg, fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
        Text(subtitle, color = sub, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun BoilerCard(modifier: Modifier, s: ThermoState) {
    val burning = s.flame == true
    val bg by animateColorAsState(if (burning) Palette.Warm else Palette.Card, label = "boiler")
    val fg = if (burning) Color.White else Palette.Ink
    val sub = if (burning) Color.White.copy(alpha = 0.85f) else Palette.Muted
    Column(
        modifier
            .shadow(8.dp, RoundedCornerShape(24.dp), ambientColor = Color(0x12000000), spotColor = Color(0x12000000))
            .clip(RoundedCornerShape(24.dp)).background(bg).padding(16.dp),
    ) {
        val state = when {
            s.boilerFault == true -> "Fault"
            s.boilerConnected == false -> "Not connected"
            burning -> "Burning"
            else -> "Standby"
        }
        Text(state, fontSize = 12.sp, color = if (s.boilerFault == true && !burning) Palette.Bad else sub)
        Spacer(Modifier.height(22.dp))
        Icon(Icons.Outlined.LocalFireDepartment, null, tint = if (burning) Color.White else Palette.Warm, modifier = Modifier.size(28.dp))
        Spacer(Modifier.height(10.dp))
        Text("Boiler", color = fg, fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
        Text(
            s.flowTemp?.let { "Water %.0f°".format(it) + (s.modulation?.takeIf { burning }?.let { " · %.0f%%".format(it) } ?: "") } ?: "--",
            color = sub, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun PresetRow(s: ThermoState, enabled: Boolean, setTarget: (Float) -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
        Preset(Modifier.weight(1f), "Comfort", s.comfort, Icons.Outlined.WbSunny, Palette.Warm, Palette.WarmSoft, enabled, setTarget)
        Preset(Modifier.weight(1f), "Eco", s.eco, Icons.Outlined.NightsStay, Palette.Accent, Palette.AccentSoft, enabled, setTarget)
    }
}

@Composable
private fun Preset(
    modifier: Modifier, name: String, value: Float?, icon: ImageVector,
    tint: Color, soft: Color, enabled: Boolean, setTarget: (Float) -> Unit,
) {
    Row(
        modifier.clip(RoundedCornerShape(20.dp)).background(Palette.Card)
            .clickable(enabled = enabled && value != null) { value?.let(setTarget) }
            .padding(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(36.dp).clip(CircleShape).background(soft), contentAlignment = Alignment.Center) {
            Icon(icon, null, tint = tint, modifier = Modifier.size(20.dp))
        }
        Spacer(Modifier.width(10.dp))
        Column {
            Text(name, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, color = Palette.Ink)
            Text(value?.let { "%.1f° · tap to use".format(it) } ?: "--", fontSize = 11.sp, color = Palette.Muted)
        }
    }
}

@Composable
private fun StatsCard(s: ThermoState) {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(Palette.Card).padding(vertical = 16.dp),
        horizontalArrangement = Arrangement.SpaceEvenly,
    ) {
        Stat("Outside", s.outsideTemp?.let { "%.0f°".format(it) })
        Stat("Demand", s.heatDemand?.let { "%.0f%%".format(it) })
        Stat("Asks water", s.flowRequested?.let { if (it > 0f) "%.0f°".format(it) else "—" })
        Stat("Return", s.returnTemp?.let { "%.0f°".format(it) })
    }
}

@Composable
private fun Stat(label: String, value: String?) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value ?: "--", fontWeight = FontWeight.SemiBold, fontSize = 16.sp, color = Palette.Ink)
        Text(label, fontSize = 11.sp, color = Palette.Muted)
    }
}
