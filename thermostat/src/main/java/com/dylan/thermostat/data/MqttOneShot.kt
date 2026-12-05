package com.dylan.thermostat.data

import org.eclipse.paho.client.mqttv3.IMqttDeliveryToken
import org.eclipse.paho.client.mqttv3.MqttCallback
import org.eclipse.paho.client.mqttv3.MqttClient
import org.eclipse.paho.client.mqttv3.MqttConnectOptions
import org.eclipse.paho.client.mqttv3.MqttMessage
import org.eclipse.paho.client.mqttv3.persist.MemoryPersistence
import java.util.UUID
import javax.net.ssl.SSLSocketFactory

/**
 * Short blocking connections for the home-screen widget (it has no live connection).
 * Call from a background thread only.
 */
object MqttOneShot {
    private fun options(cfg: BrokerConfig) = MqttConnectOptions().apply {
        userName = cfg.username.trim()
        password = cfg.password.toCharArray()
        isCleanSession = true
        isAutomaticReconnect = false
        connectionTimeout = 15
        keepAliveInterval = 30
        if (cfg.tls) socketFactory = SSLSocketFactory.getDefault()
    }

    private fun newClient(cfg: BrokerConfig) =
        MqttClient(cfg.uri, "thermo-widget-" + UUID.randomUUID().toString().take(8), MemoryPersistence())

    /** Connects, collects the retained values for [listenMs], disconnects. Null on failure. */
    fun fetch(cfg: BrokerConfig, listenMs: Long = 2500): ThermostatState? {
        if (!cfg.isComplete) return null
        val lock = Any()
        var st = ThermostatState()
        val c = newClient(cfg)
        return try {
            c.setCallback(object : MqttCallback {
                override fun connectionLost(cause: Throwable?) = Unit
                override fun messageArrived(topic: String, message: MqttMessage) {
                    synchronized(lock) { st = st.reduce(topic, String(message.payload, Charsets.UTF_8)) }
                }
                override fun deliveryComplete(token: IMqttDeliveryToken?) = Unit
            })
            c.connect(options(cfg))
            c.subscribe(Topics.ALL, 0)
            Thread.sleep(listenMs)
            synchronized(lock) { st }
        } catch (e: Exception) {
            null
        } finally {
            runCatching { if (c.isConnected) c.disconnect(1000) }
            runCatching { c.close() }
        }
    }

    /** Publishes one command (QoS 1, not retained). */
    fun publish(cfg: BrokerConfig, topic: String, payload: String): Boolean {
        if (!cfg.isComplete) return false
        val c = newClient(cfg)
        return try {
            c.connect(options(cfg))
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
