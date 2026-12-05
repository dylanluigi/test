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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.dylan.thermostat.data.EnergyDay
import com.dylan.thermostat.data.EnergyRecord
import com.dylan.thermostat.data.ThermostatState
import java.time.format.DateTimeFormatter
import java.util.Locale

private fun Float?.fmt(decimals: Int, suffix: String = ""): String =
    this?.let { String.format(Locale.US, "%.${decimals}f", it) + suffix } ?: "--"

/** Energy card: today vs yesterday, plus the daily history saved on this phone. */
@Composable
fun EnergySection(s: ThermostatState, history: List<EnergyRecord>) {
    Text("Energy", style = Type.Card, modifier = Modifier.padding(start = 4.dp, bottom = 12.dp))
    SoftCard(Modifier.fillMaxWidth()) {
        Row(Modifier.fillMaxWidth()) {
            Spacer(Modifier.weight(1.6f))
            Text("Today", style = Type.Sub, modifier = Modifier.weight(1f), textAlign = TextAlign.End)
            Text("Yesterday", style = Type.Sub, modifier = Modifier.weight(1f), textAlign = TextAlign.End)
        }
        Spacer(Modifier.height(10.dp))
        val t = s.today; val y = s.yesterday
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            CompareRow("Gas cost (est.)", t.costEur.fmt(2, " €"), y.costEur.fmt(2, " €"))
            CompareRow("Gas used (est.)", t.gasKwh.fmt(1, " kWh"), y.gasKwh.fmt(1, " kWh"))
            CompareRow("Burner hours", t.burnerHours.fmt(1, " h"), y.burnerHours.fmt(1, " h"))
            CompareRow("Burner starts", t.starts.fmt(0), y.starts.fmt(0))
            CompareRow("Short cycles (< 5 min)", t.shortCycles.fmt(0), y.shortCycles.fmt(0))
            CompareRow("Condensing time", t.condensingPct.fmt(0, "%"), y.condensingPct.fmt(0, "%"))
            CompareRow("Avg flow (burning)", t.flowAvg.fmt(0, "°C"), y.flowAvg.fmt(0, "°C"))
            CompareRow("Avg return (burning)", t.returnAvg.fmt(0, "°C"), y.returnAvg.fmt(0, "°C"))
            CompareRow("Degree-days (cold)", t.degreeDays.fmt(1), y.degreeDays.fmt(1))
        }
        Spacer(Modifier.height(14.dp))
        Text(
            "Cost = gas used × your Endesa price incl. VAT (fixed 0.23 €/day not included); " +
                "an estimate until calibrated with the gas meter. " +
                "Condensing = return water below 55 °C, when the boiler is most efficient. " +
                "Outside temperature from ${s.outsideSource ?: "--"}" +
                (s.burnerHoursTotal?.let { String.format(Locale.US, " · %.0f h burner total", it) } ?: "") + ".",
            style = Type.Sub.copy(fontSize = 12.sp),
        )
    }

    if (history.isNotEmpty()) {
        Spacer(Modifier.height(16.dp))
        Text("Daily history", style = Type.Card, modifier = Modifier.padding(start = 4.dp, bottom = 12.dp))
        SoftCard(Modifier.fillMaxWidth()) {
            Row(Modifier.fillMaxWidth()) {
                Text("Day", style = Type.Sub, modifier = Modifier.weight(1.3f))
                Text("Burner", style = Type.Sub, modifier = Modifier.weight(1f), textAlign = TextAlign.End)
                Text("Cost", style = Type.Sub, modifier = Modifier.weight(0.9f), textAlign = TextAlign.End)
                Text("Starts", style = Type.Sub, modifier = Modifier.weight(0.8f), textAlign = TextAlign.End)
                Text("Cond.", style = Type.Sub, modifier = Modifier.weight(0.8f), textAlign = TextAlign.End)
                Text("Kd", style = Type.Sub, modifier = Modifier.weight(0.7f), textAlign = TextAlign.End)
            }
            Spacer(Modifier.height(8.dp))
            val maxH = history.take(14).maxOf { it.day.burnerHours ?: 0f }.coerceAtLeast(0.1f)
            val df = DateTimeFormatter.ofPattern("EEE d MMM", Locale.getDefault())
            history.take(14).forEach { r -> HistoryRow(r.date.format(df), r.day, maxH) }
        }
    }
}

@Composable
private fun CompareRow(label: String, today: String, yesterday: String) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(label, style = Type.Body, modifier = Modifier.weight(1.6f))
        Text(today, style = Type.Body.copy(fontWeight = FontWeight.SemiBold), modifier = Modifier.weight(1f), textAlign = TextAlign.End)
        Text(yesterday, style = Type.Body.copy(color = Palette.Muted), modifier = Modifier.weight(1f), textAlign = TextAlign.End)
    }
}

@Composable
private fun HistoryRow(day: String, d: EnergyDay, maxH: Float) {
    Column(Modifier.padding(vertical = 5.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(day, style = Type.Body, modifier = Modifier.weight(1.3f))
            Text(d.burnerHours.fmt(1, " h"), style = Type.Body.copy(fontWeight = FontWeight.SemiBold), modifier = Modifier.weight(1f), textAlign = TextAlign.End)
            Text(d.costEur.fmt(2, "€"), style = Type.Body, modifier = Modifier.weight(0.9f), textAlign = TextAlign.End)
            Text(d.starts.fmt(0), style = Type.Body, modifier = Modifier.weight(0.8f), textAlign = TextAlign.End)
            Text(d.condensingPct.fmt(0, "%"), style = Type.Body, modifier = Modifier.weight(0.8f), textAlign = TextAlign.End)
            Text(d.degreeDays.fmt(1), style = Type.Body.copy(color = Palette.Muted), modifier = Modifier.weight(0.7f), textAlign = TextAlign.End)
        }
        Spacer(Modifier.height(4.dp))
        Meter((d.burnerHours ?: 0f) / maxH, Palette.Accent, Modifier.fillMaxWidth())
        Spacer(Modifier.width(0.dp))
    }
}
