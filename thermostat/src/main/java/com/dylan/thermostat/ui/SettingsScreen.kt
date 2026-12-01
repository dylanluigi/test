package com.dylan.thermostat.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.dylan.thermostat.data.BrokerConfig
import com.dylan.thermostat.data.ConnState

@Composable
fun SettingsScreen(cfg: BrokerConfig, conn: ConnState, online: Boolean?, onSave: (BrokerConfig) -> Unit) {
    var host by rememberSaveable { mutableStateOf(cfg.host) }
    var port by rememberSaveable { mutableStateOf(cfg.port.toString()) }
    var user by rememberSaveable { mutableStateOf(cfg.username) }
    var pass by rememberSaveable { mutableStateOf(cfg.password) }
    var tls by rememberSaveable { mutableStateOf(cfg.tls) }
    var showPass by rememberSaveable { mutableStateOf(false) }
    val focus = LocalFocusManager.current

    ScreenHeader("Cloud broker", "Connection") { StatusPill(conn, online) }

    SoftCard(Modifier.fillMaxWidth()) {
        val (title, sub, color) = when (conn) {
            is ConnState.Connected -> Triple("Connected", "Receiving live data from the thermostat", Palette.Good)
            is ConnState.Connecting -> Triple("Connecting…", "Reaching the broker", Color(0xFFF2A62D))
            is ConnState.Failed -> Triple("Can't connect", conn.reason, Palette.Accent)
            ConnState.Idle -> Triple(
                if (cfg.isComplete) "Not connected" else "Set up the connection",
                if (cfg.isComplete) "Tap Save & connect" else "Enter your EMQX deployment details below",
                Palette.Muted,
            )
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.padding(end = 12.dp).clip(CircleShape).background(color).padding(6.dp))
            Column {
                Text(title, style = Type.Card)
                Text(sub, style = Type.Sub)
            }
        }
    }

    Spacer(Modifier.height(16.dp))
    SoftCard(Modifier.fillMaxWidth()) {
        Field("Broker address", host, { host = it }, placeholder = "xxxx.eu-central-1.emqxsl.com", keyboard = KeyboardType.Uri)
        Spacer(Modifier.height(10.dp))
        Row {
            Field("Port", port, { port = it.filter(Char::isDigit).take(5) }, Modifier.width(110.dp), keyboard = KeyboardType.Number)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f).padding(top = 8.dp)) {
                Text("Secure (TLS)", style = Type.Body.copy(fontWeight = FontWeight.Medium))
                Spacer(Modifier.height(6.dp))
                PowerToggle(tls, { tls = it; if (it && port == "1883") port = "8883"; if (!it && port == "8883") port = "1883" })
            }
        }
        Spacer(Modifier.height(10.dp))
        Field("Username", user, { user = it })
        Spacer(Modifier.height(10.dp))
        Field(
            "Password", pass, { pass = it }, keyboard = KeyboardType.Password,
            visual = if (showPass) VisualTransformation.None else PasswordVisualTransformation(),
        )
        Text(
            if (showPass) "Hide password" else "Show password",
            color = Palette.Accent, fontSize = 13.sp, fontWeight = FontWeight.Medium,
            modifier = Modifier.padding(top = 8.dp, start = 4.dp).clickable { showPass = !showPass },
        )
    }

    Spacer(Modifier.height(16.dp))
    Box(
        Modifier.fillMaxWidth().height(58.dp).clip(CircleShape).background(Palette.Accent).clickable {
            focus.clearFocus()
            onSave(
                BrokerConfig(
                    host = host.trim(), port = port.toIntOrNull() ?: 8883, tls = tls,
                    username = user.trim(), password = pass,
                ),
            )
        },
        contentAlignment = Alignment.Center,
    ) {
        Text("Save & connect", color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
    }

    Spacer(Modifier.height(14.dp))
    Text(
        "Settings are stored only on this phone. App ID: ${cfg.clientId}",
        style = Type.Sub, modifier = Modifier.padding(horizontal = 8.dp),
    )
}

@Composable
private fun Field(
    label: String,
    value: String,
    onChange: (String) -> Unit,
    modifier: Modifier = Modifier.fillMaxWidth(),
    placeholder: String? = null,
    keyboard: KeyboardType = KeyboardType.Text,
    visual: VisualTransformation = VisualTransformation.None,
) {
    OutlinedTextField(
        value = value,
        onValueChange = onChange,
        modifier = modifier,
        label = { Text(label) },
        placeholder = placeholder?.let { { Text(it, color = Palette.Muted) } },
        singleLine = true,
        shape = RoundedCornerShape(18.dp),
        keyboardOptions = KeyboardOptions(keyboardType = keyboard, autoCorrectEnabled = false),
        visualTransformation = visual,
        colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = Palette.Accent,
            unfocusedBorderColor = Palette.Line,
            focusedLabelColor = Palette.Accent,
            cursorColor = Palette.Accent,
            focusedContainerColor = Palette.Card,
            unfocusedContainerColor = Palette.Card,
        ),
    )
}
