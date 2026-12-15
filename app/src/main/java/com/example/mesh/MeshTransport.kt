package com.example.mesh

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import java.util.concurrent.ConcurrentHashMap

enum class BatteryDutyCycle {
    AGGRESSIVE,
    BALANCED,
    LOW_POWER
}

enum class TransportPeerState {
    FOUND,
    LOST,
    CONNECTED,
    DISCONNECTED
}

data class TransportPeerEvent(
    val endpointId: String,
    val displayName: String,
    val state: TransportPeerState,
    val rssiDbm: Int = -62
)

data class IncomingTransportFrame(
    val senderEndpointId: String,
    val bytes: ByteArray
) {
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is IncomingTransportFrame) return false
        return senderEndpointId == other.senderEndpointId && bytes.contentEquals(other.bytes)
    }

    override fun hashCode(): Int = 31 * senderEndpointId.hashCode() + bytes.contentHashCode()
}

/**
 * Abstract link-layer transport so [MeshRouter] can run identically over
 * Google Nearby Connections in production and [SimulatedMeshNetwork] in tests.
 */
interface MeshTransport {
    val peerEvents: Flow<TransportPeerEvent>
    val frames: Flow<IncomingTransportFrame>

    suspend fun startDiscovery()
    suspend fun stopDiscovery()
    suspend fun startAdvertising(displayName: String)
    suspend fun stopAdvertising()
    suspend fun connect(endpointId: String)
    suspend fun disconnect(endpointId: String)
    suspend fun sendBytes(endpointId: String, bytes: ByteArray)
    suspend fun setBatteryMode(mode: BatteryDutyCycle)
}

/**
 * In-memory multi-node network simulator used by unit tests to verify
 * multi-hop flooding, partition healing, loop freedom, and relay jitter.
 */
class SimulatedMeshNetwork {
    private val nodes = ConcurrentHashMap<String, InMemoryMeshTransport>()
    private val links = ConcurrentHashMap<String, MutableSet<String>>()

    fun createNode(nodeId: String, displayName: String): InMemoryMeshTransport {
        val transport = InMemoryMeshTransport(nodeId, displayName, this)
        nodes[nodeId] = transport
        links.putIfAbsent(nodeId, ConcurrentHashMap.newKeySet())
        return transport
    }

    suspend fun linkPeers(a: String, b: String) {
        if (a == b) return
        links.getOrPut(a) { ConcurrentHashMap.newKeySet() }.add(b)
        links.getOrPut(b) { ConcurrentHashMap.newKeySet() }.add(a)

        val nodeA = nodes[a]
        val nodeB = nodes[b]
        if (nodeA != null && nodeB != null) {
            nodeA.emitPeerEvent(TransportPeerEvent(b, nodeB.displayName, TransportPeerState.FOUND))
            nodeB.emitPeerEvent(TransportPeerEvent(a, nodeA.displayName, TransportPeerState.FOUND))
            nodeA.emitPeerEvent(TransportPeerEvent(b, nodeB.displayName, TransportPeerState.CONNECTED))
            nodeB.emitPeerEvent(TransportPeerEvent(a, nodeA.displayName, TransportPeerState.CONNECTED))
        }
    }

    suspend fun unlinkPeers(a: String, b: String) {
        links[a]?.remove(b)
        links[b]?.remove(a)
        val nodeA = nodes[a]
        val nodeB = nodes[b]
        if (nodeA != null && nodeB != null) {
            nodeA.emitPeerEvent(TransportPeerEvent(b, nodeB.displayName, TransportPeerState.DISCONNECTED))
            nodeB.emitPeerEvent(TransportPeerEvent(a, nodeA.displayName, TransportPeerState.DISCONNECTED))
        }
    }

    suspend fun routeFrame(fromId: String, toId: String, bytes: ByteArray) {
        if (links[fromId]?.contains(toId) != true) return
        nodes[toId]?.emitFrame(IncomingTransportFrame(fromId, bytes))
    }
}

class InMemoryMeshTransport(
    val nodeId: String,
    var displayName: String,
    private val network: SimulatedMeshNetwork
) : MeshTransport {

    private val _peerEvents = MutableSharedFlow<TransportPeerEvent>(extraBufferCapacity = 128)
    override val peerEvents: Flow<TransportPeerEvent> = _peerEvents.asSharedFlow()

    private val _frames = MutableSharedFlow<IncomingTransportFrame>(extraBufferCapacity = 256)
    override val frames: Flow<IncomingTransportFrame> = _frames.asSharedFlow()

    var batteryMode: BatteryDutyCycle = BatteryDutyCycle.BALANCED
        private set

    internal suspend fun emitPeerEvent(event: TransportPeerEvent) {
        _peerEvents.emit(event)
    }

    internal suspend fun emitFrame(frame: IncomingTransportFrame) {
        _frames.emit(frame)
    }

    override suspend fun startDiscovery() = Unit
    override suspend fun stopDiscovery() = Unit
    override suspend fun startAdvertising(displayName: String) {
        this.displayName = displayName
    }
    override suspend fun stopAdvertising() = Unit

    override suspend fun connect(endpointId: String) {
        network.linkPeers(nodeId, endpointId)
    }

    override suspend fun disconnect(endpointId: String) {
        network.unlinkPeers(nodeId, endpointId)
    }

    override suspend fun sendBytes(endpointId: String, bytes: ByteArray) {
        network.routeFrame(nodeId, endpointId, bytes)
    }

    override suspend fun setBatteryMode(mode: BatteryDutyCycle) {
        batteryMode = mode
    }
}
