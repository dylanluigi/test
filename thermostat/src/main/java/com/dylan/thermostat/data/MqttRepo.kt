package com.dylan.thermostat.data

import android.content.Context
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import org.eclipse.paho.client.mqttv3.IMqttDeliveryToken
import org.eclipse.paho.client.mqttv3.MqttAsyncClient
import org.eclipse.paho.client.mqttv3.MqttCallbackExtended
import org.eclipse.paho.client.mqttv3.MqttClient
import org.eclipse.paho.client.mqttv3.MqttConnectOptions
import org.eclipse.paho.client.mqttv3.MqttMessage
import org.eclipse.paho.client.mqttv3.persist.MemoryPersistence
import java.util.UUID
import javax.net.ssl.SSLSocketFactory

enum class Conn { NoSettings, Connecting, Connected, Failed }

/**
 * Live MQTT link used while the app is open. Subscribes to everything under "thermostat/",
 * keeps [state] up to date and publishes commands. Reconnects by itself.
 */
object MqttRepo {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val _state = MutableStateFlow(ThermoState())
    val state: StateFlow<ThermoState> = _state.asStateFlow()
    private val _conn = MutableStateFlow(Conn.NoSettings)
    val conn: StateFlow<Conn> = _conn.asStateFlow()
    private val _error = MutableStateFlow<String?>(null)
    val error: StateFlow<String?> = _error.asStateFlow()

    @Volatile private var client: MqttAsyncClient? = null
    @Volatile private var current: BrokerSettings? = null

    fun start(ctx: Context) {
        val s = BrokerSettings.load(ctx.applicationContext)
        if (!s.isComplete) { _conn.value = Conn.NoSettings; return }
        if (s == current && client?.isConnected == true) return
        connect(s)
    }

    fun connect(s: BrokerSettings) {
        current = s
        scope.launch {
            runCatching { client?.disconnectForcibly(500) }
            runCatching { client?.close() }
            client = null
            _conn.value = Conn.Connecting
            _error.value = null
            try {
                val c = MqttAsyncClient(s.uri, "phone-" + UUID.randomUUID().toString().take(8), MemoryPersistence())
                c.setCallback(object : MqttCallbackExtended {
                    override fun connectComplete(reconnect: Boolean, serverURI: String?) {
                        _conn.value = Conn.Connected
                        runCatching { c.subscribe(Topics.ALL, 0) }
                    }
                    override fun connectionLost(cause: Throwable?) {
                        _conn.value = Conn.Connecting
                    }
                    override fun messageArrived(topic: String, message: MqttMessage) {
                        val payload = String(message.payload, Charsets.UTF_8)
                        _state.update { it.update(topic, payload) }
                    }
                    override fun deliveryComplete(token: IMqttDeliveryToken?) {}
                })
                c.connect(options(s)).waitForCompletion(15_000)
                client = c
            } catch (e: Exception) {
                _conn.value = Conn.Failed
                _error.value = friendly(e)
            }
        }
    }

    fun stop() {
        scope.launch {
            runCatching { client?.disconnect(1000)?.waitForCompletion(1500) }
            runCatching { client?.close() }
            client = null
            current = null
        }
    }

    /** Publish a command. Also updates the local state immediately so the UI feels instant. */
    fun publish(topic: String, payload: String, optimistic: (ThermoState) -> ThermoState = { it }) {
        _state.update(optimistic)
        scope.launch {
            runCatching { client?.publish(topic, payload.toByteArray(), 0, false) }
                .onFailure { _error.value = "Couldn't send: ${it.message ?: "not connected"}" }
        }
    }

    fun setTarget(t: Float) {
        val v = Limits.clamp(t)
        publish(Topics.TARGET_CMD, "%.1f".format(java.util.Locale.US, v)) { it.copy(target = v) }
    }
    fun setHeating(on: Boolean) =
        publish(Topics.MODE_CMD, if (on) "heat" else "off") { it.copy(mode = if (on) "heat" else "off") }
    fun setHotWater(on: Boolean) =
        publish(Topics.HOT_WATER_CMD, if (on) "ON" else "OFF") { it.copy(hotWater = on) }
    fun setSchedule(on: Boolean) =
        publish(Topics.SCHEDULE_CMD, if (on) "ON" else "OFF") { it.copy(schedule = on) }
    fun setComfort(t: Float) =
        publish(Topics.COMFORT_CMD, "%.1f".format(java.util.Locale.US, t)) { it.copy(comfort = t) }
    fun setEco(t: Float) =
        publish(Topics.ECO_CMD, "%.1f".format(java.util.Locale.US, t)) { it.copy(eco = t) }

    internal fun options(s: BrokerSettings) = MqttConnectOptions().apply {
        userName = s.username
        password = s.password.toCharArray()
        socketFactory = SSLSocketFactory.getDefault()   // system CAs (EMQX uses DigiCert)
        isCleanSession = true
        isAutomaticReconnect = true
        connectionTimeout = 15
        keepAliveInterval = 60
    }

    internal fun friendly(e: Throwable): String {
        val m = (e.cause?.message ?: e.message ?: e.javaClass.simpleName)
        return when {
            m.contains("Not authorized", true) || m.contains("Bad user name", true) ->
                "Wrong username or password"
            m.contains("UnknownHost", true) || m.contains("Unable to resolve", true) ->
                "Can't find the broker. Check the address and your internet"
            else -> m
        }
    }

    /**
     * One-shot read used by the widget (no app running): connect, collect the retained
     * messages for [listenMs], disconnect.
     */
    fun fetchOnce(s: BrokerSettings, listenMs: Long = 2500): ThermoState? {
        if (!s.isComplete) return null
        var st = ThermoState()
        val c = MqttClient(s.uri, "widget-" + UUID.randomUUID().toString().take(8), MemoryPersistence())
        return try {
            c.setCallback(object : MqttCallbackExtended {
                override fun connectComplete(reconnect: Boolean, serverURI: String?) {}
                override fun connectionLost(cause: Throwable?) {}
                override fun messageArrived(topic: String, message: MqttMessage) {
                    synchronized(this@MqttRepo) { st = st.update(topic, String(message.payload, Charsets.UTF_8)) }
                }
                override fun deliveryComplete(token: IMqttDeliveryToken?) {}
            })
            c.connect(options(s).apply { isAutomaticReconnect = false })
            c.subscribe(Topics.ALL, 0)
            Thread.sleep(listenMs)
            synchronized(this) { st }
        } catch (e: Exception) {
            null
        } finally {
            runCatching { if (c.isConnected) c.disconnect(1000) }
            runCatching { c.close() }
        }
    }

    /** One-shot publish used by the widget buttons. */
    fun publishOnce(s: BrokerSettings, topic: String, payload: String): Boolean {
        if (!s.isComplete) return false
        val c = MqttClient(s.uri, "widget-" + UUID.randomUUID().toString().take(8), MemoryPersistence())
        return try {
            c.connect(options(s).apply { isAutomaticReconnect = false })
            c.publish(topic, payload.toByteArray(), 1, false)
            true
        } catch (e: Exception) {
            false
        } finally {
            runCatching { if (c.isConnected) c.disconnect(1000) }
            runCatching { c.close() }
        }
    }
}
