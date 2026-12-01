package com.dylan.thermostat.widget

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.action.ActionParameters
import androidx.glance.action.actionStartActivity
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.action.ActionCallback
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.appwidget.updateAll
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.layout.width
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import com.dylan.thermostat.MainActivity
import com.dylan.thermostat.data.BrokerSettings
import com.dylan.thermostat.data.Limits
import com.dylan.thermostat.data.MqttRepo
import com.dylan.thermostat.data.Topics
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.Locale

private val Bg = Color(0xFFFFFFFF)
private val Ink = Color(0xFF1C2238)
private val Muted = Color(0xFF8A90A6)
private val Accent = Color(0xFF4361EE)
private val AccentSoft = Color(0xFFE8ECFD)
private val Warm = Color(0xFFFF7A45)

class ThermoWidget : GlanceAppWidget() {
    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val snap = WidgetStore.load(context)
        provideContent { Content(snap) }
    }

    @Composable
    private fun Content(s: WidgetStore.Snapshot) {
        Column(
            GlanceModifier.fillMaxSize().background(Bg).cornerRadius(24.dp).padding(14.dp)
                .clickable(actionStartActivity<MainActivity>()),
        ) {
            Row(GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    when {
                        !s.heatingOn -> "Heating off"
                        s.flame -> "Heating · burning"
                        s.heating -> "Heating"
                        else -> "Idle"
                    },
                    style = TextStyle(color = ColorProvider(if (s.heating) Warm else Muted), fontSize = 12.sp, fontWeight = FontWeight.Medium),
                    modifier = GlanceModifier.defaultWeight(),
                )
                Box(
                    GlanceModifier.size(8.dp).cornerRadius(4.dp)
                        .background(if (s.online) Color(0xFF22C55E) else Color(0xFFBBBFCC)),
                ) {}
            }
            Spacer(GlanceModifier.height(4.dp))
            Row(verticalAlignment = Alignment.Bottom) {
                Text(
                    s.room?.let { "%.1f°".format(it) } ?: "--",
                    style = TextStyle(color = ColorProvider(Ink), fontSize = 34.sp, fontWeight = FontWeight.Bold),
                )
                Spacer(GlanceModifier.width(6.dp))
                Text(
                    s.humidity?.let { "%.0f%%".format(it) } ?: "",
                    style = TextStyle(color = ColorProvider(Muted), fontSize = 13.sp),
                    modifier = GlanceModifier.padding(bottom = 6.dp),
                )
            }
            Spacer(GlanceModifier.defaultWeight())
            Row(GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                StepButton("−", actionRunCallback<LowerAction>())
                Column(GlanceModifier.defaultWeight(), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("Target", style = TextStyle(color = ColorProvider(Muted), fontSize = 11.sp))
                    Text(
                        s.target?.let { "%.1f°".format(it) } ?: "--",
                        style = TextStyle(color = ColorProvider(if (s.heating) Warm else Accent), fontSize = 18.sp, fontWeight = FontWeight.Bold),
                    )
                }
                StepButton("+", actionRunCallback<RaiseAction>())
            }
        }
    }

    @Composable
    private fun StepButton(label: String, action: androidx.glance.action.Action) {
        Box(
            GlanceModifier.size(40.dp).cornerRadius(20.dp).background(AccentSoft).clickable(action),
            contentAlignment = Alignment.Center,
        ) {
            Text(label, style = TextStyle(color = ColorProvider(Accent), fontSize = 20.sp, fontWeight = FontWeight.Bold))
        }
    }
}

class ThermoWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = ThermoWidget()

    override fun onEnabled(context: Context) {
        super.onEnabled(context)
        WidgetUpdater.schedule(context)
        WidgetUpdater.refreshNow(context)
    }

    override fun onDisabled(context: Context) {
        super.onDisabled(context)
        WidgetUpdater.cancel(context)
    }
}

/** Shared logic for the − / + buttons: change the target by half a degree. */
private suspend fun step(context: Context, delta: Float) {
    val snap = WidgetStore.load(context)
    val current = snap.target ?: return
    val next = Limits.clamp(current + delta)
    // Show the new value straight away, then send it.
    WidgetStore.save(context, snap.copy(target = next))
    ThermoWidget().updateAll(context)
    val ok = withContext(Dispatchers.IO) {
        MqttRepo.publishOnce(
            BrokerSettings.load(context), Topics.TARGET_CMD, String.format(Locale.US, "%.1f", next),
        )
    }
    if (!ok) {
        WidgetStore.save(context, snap)       // roll back if it couldn't be sent
        ThermoWidget().updateAll(context)
    } else {
        WidgetUpdater.refreshNow(context)     // confirm with the thermostat's own value
    }
}

class RaiseAction : ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) =
        step(context, Limits.STEP)
}

class LowerAction : ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) =
        step(context, -Limits.STEP)
}
