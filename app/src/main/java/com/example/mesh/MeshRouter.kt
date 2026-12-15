package com.example.mesh

import com.example.security.MeshCryptoEngine
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.nio.charset.StandardCharsets
import java.util.Collections
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import kotlin.random.Random

/**
 * Persistence and delivery hook interface used by [MeshRouter] so routing
 * decisions are testable without Room while persisting across restarts in production.
 */
interface MeshRouterDelegate {
    suspend fun isMessageSeen(msgId: String): Boolean
    suspend fun markMessageSeen(msgId: String, expiresAtMillis: Long)
    suspend fun storeOutboxEnvelope(envelope: MeshEnvelope, expiresAtMillis: Long)
    suspend fun getActiveOutboxEnvelopes(nowMillis: Long): List<MeshEnvelope>
    suspend fun getEnvelopeById(msgId: String): MeshEnvelope?
    suspend fun onLocalEnvelopeReceived(envelope: MeshEnvelope, fromEndpointId: String)
    suspend fun onDeliveryAckReceived(ackedMsgId: String, hopCount: Int)
    suspend fun resolveSenderPublicKey(senderId: String): ByteArray?
    suspend fun isRelayEnabled(): Boolean
}

data class MeshRouterStats(
    val sentCount: Int = 0,
    val relayedCount: Int = 0,
    val deliveredCount: Int = 0,
    val droppedInvalidCount: Int = 0,
    val droppedDuplicateCount: Int = 0,
    val droppedRateLimitedCount: Int = 0
)

/**
 * Multi-hop store-and-forward mesh router implementing:
 * - Controlled flooding (TTL 6 default, TTL 10 for SOS)
 * - Seen-ID LRU deduplication
 * - 50-300 ms randomized relay jitter (0 ms for SOS)
 * - Origin signature verification before relay forwarding
 * - Summary-vector epidemic sync on peer connection
 * - Per-sender token-bucket rate limiting
 */
class MeshRouter(
    val localNodeId: String,
    private val localPrivateKeyPkcs8: () -> ByteArray?,
    private val transport: MeshTransport,
    private val delegate: MeshRouterDelegate,
    private val scope: CoroutineScope,
    private val relayJitterRangeMs: IntRange = 50..300
) {
    private val connectedPeers = ConcurrentHashMap.newKeySet<String>()
    private val seenLru: MutableSet<String> = Collections.synchronizedSet(
        object : LinkedHashMap<String, Boolean>(MAX_MEMORY_SEEN_IDS, 0.75f, true) {
            override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, Boolean>?): Boolean {
                return size > MAX_MEMORY_SEEN_IDS
            }
        }.let { Collections.newSetFromMap(it) }
    )
    private val rateBuckets = ConcurrentHashMap<String, SenderRateBucket>()

    private val _stats = MutableStateFlow(MeshRouterStats())
    val stats: StateFlow<MeshRouterStats> = _stats.asStateFlow()

    private val _events = MutableSharedFlow<MeshEnvelope>(extraBufferCapacity = 64)
    val events: SharedFlow<MeshEnvelope> = _events.asSharedFlow()

    private var jobs: List<Job> = emptyList()

    fun start() {
        if (jobs.isNotEmpty()) return
        val peerJob = scope.launch {
            transport.peerEvents.collect { event ->
                when (event.state) {
                    TransportPeerState.CONNECTED -> {
                        connectedPeers.add(event.endpointId)
                        sendSummaryVector(event.endpointId)
                    }
                    TransportPeerState.DISCONNECTED,
                    TransportPeerState.LOST -> {
                        connectedPeers.remove(event.endpointId)
                    }
                    TransportPeerState.FOUND -> Unit
                }
            }
        }
        val frameJob = scope.launch {
            transport.frames.collect { frame ->
                handleIncomingBytes(frame.senderEndpointId, frame.bytes)
            }
        }
        jobs = listOf(peerJob, frameJob)
    }

    fun stop() {
        jobs.forEach { it.cancel() }
        jobs = emptyList()
        connectedPeers.clear()
    }

    suspend fun publishEnvelope(
        type: EnvelopeType,
        targetId: String,
        payload: ByteArray,
        ttl: Int = if (type == EnvelopeType.SOS) MeshEnvelope.SOS_TTL else MeshEnvelope.DEFAULT_TTL
    ): MeshEnvelope {
        val now = System.currentTimeMillis()
        val unsigned = MeshEnvelope(
            msgId = UUID.randomUUID().toString(),
            type = type,
            senderId = localNodeId,
            targetId = targetId,
            ttl = ttl,
            hopCount = 0,
            createdAtMillis = now,
            payload = payload
        )
        val privKey = localPrivateKeyPkcs8()
        val signature = if (privKey != null) {
            MeshCryptoEngine.sign(privKey, unsigned.signableBytes())
        } else {
            ByteArray(0)
        }
        val signed = unsigned.copy(signature = signature)

        markSeen(signed.msgId, now + OUTBOX_EXPIRY_MILLIS)
        if (type != EnvelopeType.SUMMARY && type != EnvelopeType.REQUEST) {
            delegate.storeOutboxEnvelope(signed, now + OUTBOX_EXPIRY_MILLIS)
        }

        val encoded = signed.encode()
        connectedPeers.toList().forEach { endpointId ->
            transport.sendBytes(endpointId, encoded)
        }
        _stats.value = _stats.value.copy(sentCount = _stats.value.sentCount + 1)
        return signed
    }

    suspend fun handleIncomingBytes(fromEndpointId: String, raw: ByteArray) {
        if (raw.size > MeshEnvelope.MAX_FRAME_BYTES) {
            _stats.value = _stats.value.copy(droppedInvalidCount = _stats.value.droppedInvalidCount + 1)
            return
        }
        val envelope = MeshEnvelope.decode(raw) ?: run {
            _stats.value = _stats.value.copy(droppedInvalidCount = _stats.value.droppedInvalidCount + 1)
            return
        }

        if (!allowSenderFrame(envelope.senderId)) {
            _stats.value = _stats.value.copy(droppedRateLimitedCount = _stats.value.droppedRateLimitedCount + 1)
            return
        }

        if (envelope.type == EnvelopeType.SUMMARY) {
            handleSummaryVector(fromEndpointId, envelope)
            return
        }
        if (envelope.type == EnvelopeType.REQUEST) {
            handleEnvelopeRequest(fromEndpointId, envelope)
            return
        }

        if (isAlreadySeen(envelope.msgId)) {
            _stats.value = _stats.value.copy(droppedDuplicateCount = _stats.value.droppedDuplicateCount + 1)
            return
        }

        // Verify origin signature if we have the sender's public key and frame carries a signature.
        val senderKey = delegate.resolveSenderPublicKey(envelope.senderId)
        if (senderKey != null && envelope.signature.isNotEmpty()) {
            val valid = MeshCryptoEngine.verify(senderKey, envelope.signableBytes(), envelope.signature)
            if (!valid) {
                _stats.value = _stats.value.copy(droppedInvalidCount = _stats.value.droppedInvalidCount + 1)
                return
            }
        }

        val now = System.currentTimeMillis()
        markSeen(envelope.msgId, now + OUTBOX_EXPIRY_MILLIS)
        _events.tryEmit(envelope)

        val isForLocal = envelope.targetId == localNodeId ||
            envelope.targetId == BROADCAST_TARGET ||
            envelope.type == EnvelopeType.SOS

        if (envelope.type == EnvelopeType.ACK && envelope.targetId == localNodeId) {
            val ackedId = String(envelope.payload, StandardCharsets.UTF_8)
            delegate.onDeliveryAckReceived(ackedId, envelope.hopCount)
            _stats.value = _stats.value.copy(deliveredCount = _stats.value.deliveredCount + 1)
            return
        }

        if (isForLocal && envelope.senderId != localNodeId) {
            delegate.onLocalEnvelopeReceived(envelope, fromEndpointId)
            if (envelope.type == EnvelopeType.DIRECT || envelope.type == EnvelopeType.FILE_META) {
                publishEnvelope(
                    type = EnvelopeType.ACK,
                    targetId = envelope.senderId,
                    payload = envelope.msgId.toByteArray(StandardCharsets.UTF_8)
                )
            }
        }

        // Relay controlled flooding to all neighbors except the one it arrived from.
        if (envelope.ttl > 1 && delegate.isRelayEnabled()) {
            val forwarded = envelope.advanceHop()
            delegate.storeOutboxEnvelope(forwarded, now + OUTBOX_EXPIRY_MILLIS)
            val recipients = connectedPeers.filter { it != fromEndpointId }
            if (recipients.isNotEmpty()) {
                scope.launch {
                    if (!forwarded.isSos && relayJitterRangeMs.last > 0) {
                        val jitter = Random.nextInt(relayJitterRangeMs.first, relayJitterRangeMs.last + 1)
                        delay(jitter.toLong())
                    }
                    val bytes = forwarded.encode()
                    recipients.forEach { endpointId ->
                        transport.sendBytes(endpointId, bytes)
                    }
                    _stats.value = _stats.value.copy(relayedCount = _stats.value.relayedCount + 1)
                }
            }
        }
    }

    private suspend fun sendSummaryVector(endpointId: String) {
        val active = delegate.getActiveOutboxEnvelopes(System.currentTimeMillis())
        if (active.isEmpty()) return
        val idsCsv = active.take(MAX_SUMMARY_IDS).joinToString(",") { it.msgId }
        val summaryEnv = MeshEnvelope(
            msgId = UUID.randomUUID().toString(),
            type = EnvelopeType.SUMMARY,
            senderId = localNodeId,
            targetId = endpointId,
            ttl = 1,
            hopCount = 0,
            createdAtMillis = System.currentTimeMillis(),
            payload = idsCsv.toByteArray(StandardCharsets.UTF_8)
        )
        transport.sendBytes(endpointId, summaryEnv.encode())
    }

    private suspend fun handleSummaryVector(fromEndpointId: String, summary: MeshEnvelope) {
        val remoteIds = String(summary.payload, StandardCharsets.UTF_8)
            .split(',')
            .filter { it.isNotBlank() }
        val missing = mutableListOf<String>()
        for (id in remoteIds) {
            if (!isAlreadySeen(id)) {
                missing += id
            }
        }
        if (missing.isEmpty()) return
        val requestEnv = MeshEnvelope(
            msgId = UUID.randomUUID().toString(),
            type = EnvelopeType.REQUEST,
            senderId = localNodeId,
            targetId = fromEndpointId,
            ttl = 1,
            hopCount = 0,
            createdAtMillis = System.currentTimeMillis(),
            payload = missing.joinToString(",").toByteArray(StandardCharsets.UTF_8)
        )
        transport.sendBytes(fromEndpointId, requestEnv.encode())
    }

    private suspend fun handleEnvelopeRequest(fromEndpointId: String, request: MeshEnvelope) {
        val requestedIds = String(request.payload, StandardCharsets.UTF_8)
            .split(',')
            .filter { it.isNotBlank() }
        for (id in requestedIds) {
            val env = delegate.getEnvelopeById(id) ?: continue
            transport.sendBytes(fromEndpointId, env.encode())
        }
    }

    private suspend fun isAlreadySeen(msgId: String): Boolean {
        if (seenLru.contains(msgId)) return true
        if (delegate.isMessageSeen(msgId)) {
            seenLru.add(msgId)
            return true
        }
        return false
    }

    private suspend fun markSeen(msgId: String, expiresAtMillis: Long) {
        seenLru.add(msgId)
        delegate.markMessageSeen(msgId, expiresAtMillis)
    }

    private fun allowSenderFrame(senderId: String): Boolean {
        val now = System.currentTimeMillis()
        val bucket = rateBuckets.getOrPut(senderId) { SenderRateBucket(now, MAX_FRAMES_PER_WINDOW) }
        return bucket.tryConsume(now)
    }

    private class SenderRateBucket(
        private var windowStartMillis: Long,
        private var remaining: Int
    ) {
        @Synchronized
        fun tryConsume(nowMillis: Long): Boolean {
            if (nowMillis - windowStartMillis >= RATE_WINDOW_MILLIS) {
                windowStartMillis = nowMillis
                remaining = MAX_FRAMES_PER_WINDOW
            }
            if (remaining <= 0) return false
            remaining--
            return true
        }
    }

    companion object {
        const val BROADCAST_TARGET = "*"
        const val OUTBOX_EXPIRY_MILLIS = 48L * 60L * 60L * 1000L
        private const val MAX_MEMORY_SEEN_IDS = 4096
        private const val MAX_SUMMARY_IDS = 200
        private const val RATE_WINDOW_MILLIS = 10_000L
        private const val MAX_FRAMES_PER_WINDOW = 60
    }
}
