package com.dylan.thermostat.data

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import org.eclipse.paho.client.mqttv3.IMqttActionListener
import org.eclipse.paho.client.mqttv3.IMqttDeliveryToken
import org.eclipse.paho.client.mqttv3.IMqttToken
import org.eclipse.paho.client.mqttv3.MqttAsyncClient
import org.eclipse.paho.client.mqttv3.MqttCallbackExtended
import org.eclipse.paho.client.mqttv3.MqttConnectOptions
import org.eclipse.paho.client.mqttv3.MqttException
import org.eclipse.paho.client.mqttv3.MqttMessage
import org.eclipse.paho.client.mqttv3.persist.MemoryPersistence
import java.util.concurrent.Executors
import javax.net.ssl.SSLException
import javax.net.ssl.SSLSocketFactory

sealed interface ConnState {
    data object Idle : ConnState
    data object Connecting : ConnState
    data object Connected : ConnState
    data class Failed(val reason: String) : ConnState
}

/**
 * Thin wrapper around the Paho async client. All connect/disconnect work runs on one
 * background thread, so the two can never interleave.
 */
class MqttRepository(private val scope: CoroutineScope) {
    private val io = Executors.newSingleThreadExecutor().asCoroutineDispatcher()

    private val _state = MutableStateFlow(ThermostatState())
    val state: StateFlow<ThermostatState> = _state.asStateFlow()

    private val _conn = MutableStateFlow<ConnState>(ConnState.Idle)
    val connection: StateFlow<ConnState> = _conn.asStateFlow()

    @Volatile private var client: MqttAsyncClient? = null

    val isConnected: Boolean get() = client?.isConnected == true

    fun connect(cfg: BrokerConfig) {
        if (!cfg.isComplete) return
        scope.launch(io) {
            if (client?.isConnected == true) return@launch
            closeQuietly()
            _conn.value = ConnState.Connecting
            try {
                val c = MqttAsyncClient(cfg.uri, cfg.clientId, MemoryPersistence())
                c.setCallback(object : MqttCallbackExtended {
                    override fun connectComplete(reconnect: Boolean, serverURI: String?) {
                        _conn.value = ConnState.Connected
                        runCatching { c.subscribe(Topics.ALL, 0) }
                    }
                    override fun connectionLost(cause: Throwable?) {
                        _conn.value = ConnState.Connecting       // automatic reconnect is on
                    }
                    override fun messageArrived(topic: String, message: MqttMessage) {
                        val payload = String(message.payload, Charsets.UTF_8)
                        _state.update { it.reduce(topic, payload) }
                    }
                    override fun deliveryComplete(token: IMqttDeliveryToken?) = Unit
                })
                val opts = MqttConnectOptions().apply {
                    userName = cfg.username.trim()
                    password = cfg.password.toCharArray()
                    isCleanSession = true
                    isAutomaticReconnect = true
                    maxReconnectDelay = 30_000
                    connectionTimeout = 15
                    keepAliveInterval = 30
                    if (cfg.tls) socketFactory = SSLSocketFactory.getDefault()   // system CAs
                }
                client = c
                c.connect(opts, null, object : IMqttActionListener {
                    override fun onSuccess(asyncActionToken: IMqttToken?) = Unit
                    override fun onFailure(asyncActionToken: IMqttToken?, exception: Throwable?) {
                        if (client === c) _conn.value = ConnState.Failed(describe(exception))
                    }
                })
            } catch (e: Exception) {
                _conn.value = ConnState.Failed(describe(e))
            }
        }
    }

    fun disconnect() {
        scope.launch(io) {
            closeQuietly()
            _conn.value = ConnState.Idle
        }
    }

    /** Publishes a command (QoS 0, not retained). Returns false when offline. */
    fun publish(topic: String, payload: String): Boolean {
        val c = client ?: return false
        if (!c.isConnected) return false
        return runCatching { c.publish(topic, payload.toByteArray(), 0, false) }.isSuccess
    }

    /** Optimistic UI: apply the expected state now; the retained echo from the device confirms it. */
    fun applyLocal(topic: String, payload: String) = _state.update { it.reduce(topic, payload) }

    private fun closeQuietly() {
        val c = client ?: return
        client = null
        runCatching { if (c.isConnected) c.disconnect(0).waitForCompletion(2_000) }
        runCatching { c.close() }
    }

    private fun describe(t: Throwable?): String {
        var e: Throwable? = t
        while (e != null) {
            if (e is SSLException) return "Secure connection failed. Check the address and that port 8883 uses TLS."
            if (e is java.net.UnknownHostException) return "Address not found. Check the broker address or your internet."
            e = e.cause
        }
        if (t is MqttException) return when (t.reasonCode.toInt()) {
            MqttException.REASON_CODE_FAILED_AUTHENTICATION.toInt(),
            MqttException.REASON_CODE_NOT_AUTHORIZED.toInt() -> "Wrong username or password."
            MqttException.REASON_CODE_SERVER_CONNECT_ERROR.toInt() -> "Can't reach the broker. Check address, port and internet."
            MqttException.REASON_CODE_CLIENT_TIMEOUT.toInt() -> "Connection timed out."
            else -> t.message ?: "Connection failed (${t.reasonCode})."
        }
        return t?.message ?: "Connection failed."
    }
}
