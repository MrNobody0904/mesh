package com.example.mesh

import android.content.Context
import com.google.android.gms.nearby.Nearby
import com.google.android.gms.nearby.connection.*
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import java.util.concurrent.ConcurrentHashMap

/**
 * Production transport powered by Google Nearby Connections API ([Strategy.P2P_CLUSTER]).
 *
 * Gracefully degrades to a safe no-op state if Play Services or Bluetooth/Wi-Fi
 * radios are unavailable (such as inside headless CI or streaming emulators).
 */
class NearbyConnectionsTransport(
    context: Context
) : MeshTransport {

    private val appContext = context.applicationContext
    private val client: ConnectionsClient by lazy { Nearby.getConnectionsClient(appContext) }

    private val _peerEvents = MutableSharedFlow<TransportPeerEvent>(extraBufferCapacity = 64)
    override val peerEvents: Flow<TransportPeerEvent> = _peerEvents.asSharedFlow()

    private val _frames = MutableSharedFlow<IncomingTransportFrame>(extraBufferCapacity = 128)
    override val frames: Flow<IncomingTransportFrame> = _frames.asSharedFlow()

    private val peerNames = ConcurrentHashMap<String, String>()
    private val connectedEndpoints = ConcurrentHashMap.newKeySet<String>()
    private var localDisplayName: String = "MeshNode"
    private var batteryMode: BatteryDutyCycle = BatteryDutyCycle.BALANCED

    private val payloadCallback = object : PayloadCallback() {
        override fun onPayloadReceived(endpointId: String, payload: Payload) {
            if (payload.type == Payload.Type.BYTES) {
                val data = payload.asBytes() ?: return
                _frames.tryEmit(IncomingTransportFrame(endpointId, data))
            }
        }

        override fun onPayloadTransferUpdate(endpointId: String, update: PayloadTransferUpdate) = Unit
    }

    private val connectionLifecycle = object : ConnectionLifecycleCallback() {
        override fun onConnectionInitiated(endpointId: String, info: ConnectionInfo) {
            peerNames[endpointId] = info.endpointName
            runCatching { client.acceptConnection(endpointId, payloadCallback) }
        }

        override fun onConnectionResult(endpointId: String, result: ConnectionResolution) {
            val name = peerNames[endpointId] ?: endpointId
            if (result.status.isSuccess) {
                connectedEndpoints.add(endpointId)
                _peerEvents.tryEmit(
                    TransportPeerEvent(endpointId, name, TransportPeerState.CONNECTED)
                )
            } else {
                _peerEvents.tryEmit(
                    TransportPeerEvent(endpointId, name, TransportPeerState.DISCONNECTED)
                )
            }
        }

        override fun onDisconnected(endpointId: String) {
            connectedEndpoints.remove(endpointId)
            val name = peerNames[endpointId] ?: endpointId
            _peerEvents.tryEmit(
                TransportPeerEvent(endpointId, name, TransportPeerState.DISCONNECTED)
            )
        }
    }

    private val discoveryCallback = object : EndpointDiscoveryCallback() {
        override fun onEndpointFound(endpointId: String, info: DiscoveredEndpointInfo) {
            peerNames[endpointId] = info.endpointName
            _peerEvents.tryEmit(
                TransportPeerEvent(endpointId, info.endpointName, TransportPeerState.FOUND)
            )
            if (connectedEndpoints.size < MAX_CONCURRENT_PEERS) {
                runCatching {
                    client.requestConnection(localDisplayName, endpointId, connectionLifecycle)
                }
            }
        }

        override fun onEndpointLost(endpointId: String) {
            val name = peerNames[endpointId] ?: endpointId
            _peerEvents.tryEmit(
                TransportPeerEvent(endpointId, name, TransportPeerState.LOST)
            )
        }
    }

    override suspend fun startDiscovery() {
        val options = DiscoveryOptions.Builder()
            .setStrategy(Strategy.P2P_CLUSTER)
            .setLowPower(batteryMode == BatteryDutyCycle.LOW_POWER)
            .build()
        runCatching {
            client.startDiscovery(SERVICE_ID, discoveryCallback, options)
        }
    }

    override suspend fun stopDiscovery() {
        runCatching { client.stopDiscovery() }
    }

    override suspend fun startAdvertising(displayName: String) {
        localDisplayName = displayName
        val options = AdvertisingOptions.Builder()
            .setStrategy(Strategy.P2P_CLUSTER)
            .setLowPower(batteryMode == BatteryDutyCycle.LOW_POWER)
            .build()
        runCatching {
            client.startAdvertising(displayName, SERVICE_ID, connectionLifecycle, options)
        }
    }

    override suspend fun stopAdvertising() {
        runCatching { client.stopAdvertising() }
    }

    override suspend fun connect(endpointId: String) {
        runCatching {
            client.requestConnection(localDisplayName, endpointId, connectionLifecycle)
        }
    }

    override suspend fun disconnect(endpointId: String) {
        connectedEndpoints.remove(endpointId)
        runCatching { client.disconnectFromEndpoint(endpointId) }
    }

    override suspend fun sendBytes(endpointId: String, bytes: ByteArray) {
        if (!connectedEndpoints.contains(endpointId)) return
        runCatching {
            client.sendPayload(endpointId, Payload.fromBytes(bytes))
        }
    }

    override suspend fun setBatteryMode(mode: BatteryDutyCycle) {
        batteryMode = mode
    }

    companion object {
        const val SERVICE_ID = "com.meshconnect.p2p.v1"
        private const val MAX_CONCURRENT_PEERS = 6
    }
}
