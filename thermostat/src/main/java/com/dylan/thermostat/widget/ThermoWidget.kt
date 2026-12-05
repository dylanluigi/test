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
import com.dylan.thermostat.data.MqttOneShot
import com.dylan.thermostat.data.SettingsStore
import com.dylan.thermostat.data.Topics
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.Locale

// Same palette as the app.
private val Bg = Color(0xFFFFFFFF)
private val Ink = Color(0xFF141414)
private val Muted = Color(0xFF8E8E8A)
private val Line = Color(0xFFE5E5E0)
private val Accent = Color(0xFFF2542D)
private val AccentSoft = Color(0xFFFDE8E1)
private val Soft = Color(0xFFF2F2EF)

class ThermoWidget : GlanceAppWidget() {
    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val snap = WidgetStore.load(context)
        provideContent { Content(snap) }
    }

    @Composable
    private fun Content(s: WidgetStore.Snapshot) {
        Column(
            GlanceModifier.fillMaxSize().background(Bg).cornerRadius(26.dp).padding(14.dp)
                .clickable(actionStartActivity<MainActivity>()),
        ) {
            Row(GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                // Flame indicator: orange dot while the burner is lit.
                Box(
                    GlanceModifier.size(9.dp).cornerRadius(5.dp)
                        .background(if (s.flame) Accent else Line),
                ) {}
                Spacer(GlanceModifier.width(6.dp))
                Text(
                    when {
                        !s.heatingOn -> "Heating off"
                        s.flame -> "Burning"
                        else -> "Idle"
                    },
                    style = TextStyle(color = ColorProvider(if (s.flame) Accent else Muted), fontSize = 12.sp, fontWeight = FontWeight.Medium),
                    modifier = GlanceModifier.defaultWeight(),
                )
                // Heating on/off pill.
                Box(
                    GlanceModifier.height(26.dp).width(48.dp).cornerRadius(13.dp)
                        .background(if (s.heatingOn) Accent else Soft)
                        .clickable(actionRunCallback<ToggleHeatingAction>()),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        if (s.heatingOn) "ON" else "OFF",
                        style = TextStyle(color = ColorProvider(if (s.heatingOn) Color.White else Muted), fontSize = 11.sp, fontWeight = FontWeight.Bold),
                    )
                }
            }
            Spacer(GlanceModifier.height(2.dp))
            Row(verticalAlignment = Alignment.Bottom) {
                Text(
                    s.room?.let { String.format(Locale.US, "%.1f°", it) } ?: "--",
                    style = TextStyle(color = ColorProvider(Ink), fontSize = 34.sp, fontWeight = FontWeight.Bold),
                )
                Spacer(GlanceModifier.width(6.dp))
                Text(
                    s.humidity?.let { String.format(Locale.US, "%.0f%%", it) } ?: "",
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
                        s.target?.let { String.format(Locale.US, "%.1f°", it) } ?: "--",
                        style = TextStyle(color = ColorProvider(if (s.heatingOn) Accent else Muted), fontSize = 18.sp, fontWeight = FontWeight.Bold),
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

/** Show the change at once, send it, roll back if it couldn't be sent, then confirm from the broker. */
private suspend fun sendFromWidget(
    context: Context, optimistic: WidgetStore.Snapshot, rollback: WidgetStore.Snapshot, topic: String, payload: String,
) {
    WidgetStore.save(context, optimistic)
    WidgetUpdater.redraw(context)
    val ok = withContext(Dispatchers.IO) { MqttOneShot.publish(SettingsStore(context).load(), topic, payload) }
    if (!ok) {
        WidgetStore.save(context, rollback)
        WidgetUpdater.redraw(context)
    } else {
        WidgetUpdater.refreshNow(context)
    }
}

private const val MIN_T = 10f
private const val MAX_T = 26f
private const val STEP = 0.5f

private suspend fun step(context: Context, delta: Float) {
    val snap = WidgetStore.load(context)
    val current = snap.target ?: return
    val next = (current + delta).coerceIn(MIN_T, MAX_T)
    sendFromWidget(context, snap.copy(target = next), snap, Topics.TARGET_CMD, String.format(Locale.US, "%.1f", next))
}

class RaiseAction : ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) = step(context, STEP)
}

class LowerAction : ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) = step(context, -STEP)
}

class ToggleHeatingAction : ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) {
        val snap = WidgetStore.load(context)
        val on = !snap.heatingOn
        sendFromWidget(context, snap.copy(heatingOn = on, flame = snap.flame && on), snap, Topics.MODE_CMD, if (on) "heat" else "off")
    }
}
