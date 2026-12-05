package com.dylan.thermostat.ui

import android.widget.Toast
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle

private val TABS = listOf(Glyph.Home, Glyph.Flame, Glyph.Clock, Glyph.Tune)

@Composable
fun ThermostatApp(vm: ThermostatViewModel) {
    val s by vm.state.collectAsStateWithLifecycle()
    val conn by vm.connection.collectAsStateWithLifecycle()
    val cfg by vm.config.collectAsStateWithLifecycle()
    val history by vm.history.collectAsStateWithLifecycle()
    var tab by rememberSaveable { mutableIntStateOf(if (cfg.isComplete) 0 else 3) }
    val ctx = LocalContext.current

    LaunchedEffect(Unit) {
        vm.messages.collect { Toast.makeText(ctx, it, Toast.LENGTH_SHORT).show() }
    }

    Box(Modifier.fillMaxSize().background(Palette.Bg)) {
        AnimatedContent(
            targetState = tab,
            transitionSpec = { fadeIn() togetherWith fadeOut() },
            label = "tab",
        ) { t ->
            Column(
                Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .statusBarsPadding()
                    .imePadding()
                    .padding(horizontal = 20.dp),
            ) {
                when (t) {
                    0 -> HomeScreen(s, conn, vm, openBoiler = { tab = 1 }, openSchedule = { tab = 2 })
                    1 -> BoilerScreen(s, conn, history)
                    2 -> ScheduleScreen(s, conn, vm)
                    else -> SettingsScreen(cfg, conn, s.online) { vm.saveConfig(it); tab = 0 }
                }
                Spacer(Modifier.navigationBarsPadding().height(110.dp))
            }
        }

        // floating dark pill navigation
        Row(
            Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(bottom = 14.dp)
                .shadow(16.dp, CircleShape)
                .clip(CircleShape)
                .background(Palette.Dark)
                .padding(7.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            TABS.forEachIndexed { i, g ->
                val sel = i == tab
                Box(
                    Modifier
                        .size(56.dp)
                        .clip(CircleShape)
                        .background(if (sel) Palette.Accent else Palette.DarkItem)
                        .clickable { tab = i },
                    contentAlignment = Alignment.Center,
                ) { GlyphIcon(g, if (sel) Color.White else Color(0xFFD6D6D2), size = 22.dp) }
            }
        }
    }
}
