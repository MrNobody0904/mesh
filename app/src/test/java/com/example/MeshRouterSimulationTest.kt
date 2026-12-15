package com.example

import com.example.mesh.EnvelopeType
import com.example.mesh.MeshEnvelope
import com.example.mesh.MeshRouter
import com.example.mesh.MeshRouterDelegate
import com.example.mesh.SimulatedMeshNetwork
import com.example.security.MeshCryptoEngine
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.nio.charset.StandardCharsets
import java.util.concurrent.ConcurrentHashMap

@OptIn(ExperimentalCoroutinesApi::class)
class MeshRouterSimulationTest {

    private class InMemoryDelegate(
        private val publicKeys: Map<String, ByteArray>
    ) : MeshRouterDelegate {
        val seen = ConcurrentHashMap<String, Long>()
        val outbox = ConcurrentHashMap<String, MeshEnvelope>()
        val receivedLocally = mutableListOf<MeshEnvelope>()
        val ackedIds = mutableListOf<String>()

        override suspend fun isMessageSeen(msgId: String): Boolean = seen.containsKey(msgId)

        override suspend fun markMessageSeen(msgId: String, expiresAtMillis: Long) {
            seen[msgId] = expiresAtMillis
        }

        override suspend fun storeOutboxEnvelope(envelope: MeshEnvelope, expiresAtMillis: Long) {
            outbox[envelope.msgId] = envelope
        }

        override suspend fun getActiveOutboxEnvelopes(nowMillis: Long): List<MeshEnvelope> =
            outbox.values.toList()

        override suspend fun getEnvelopeById(msgId: String): MeshEnvelope? = outbox[msgId]

        override suspend fun onLocalEnvelopeReceived(envelope: MeshEnvelope, fromEndpointId: String) {
            synchronized(receivedLocally) { receivedLocally.add(envelope) }
        }

        override suspend fun onDeliveryAckReceived(ackedMsgId: String, hopCount: Int) {
            synchronized(ackedIds) { ackedIds.add(ackedMsgId) }
        }

        override suspend fun resolveSenderPublicKey(senderId: String): ByteArray? = publicKeys[senderId]

        override suspend fun isRelayEnabled(): Boolean = true
    }

    @Test
    fun `envelope binary codec preserves fields and ignores mutable hop fields in signableBytes`() {
        val env = MeshEnvelope(
            msgId = "uuid-123",
            type = EnvelopeType.DIRECT,
            senderId = "nodeA",
            targetId = "nodeC",
            ttl = 6,
            hopCount = 0,
            createdAtMillis = 123456789L,
            payload = "hello".toByteArray(),
            signature = byteArrayOf(1, 2, 3)
        )
        val decoded = MeshEnvelope.decode(env.encode())
        assertNotNull(decoded)
        assertEquals(env, decoded)
        assertTrue(env.signableBytes().contentEquals(env.advanceHop().signableBytes()))
    }

    @Test
    fun `multi-hop relay delivers message across 4-node chain and heals partitioned node via summary sync`() = runBlocking {
        val network = SimulatedMeshNetwork()
        val keys = (1..4).associate { idx ->
            "node$idx" to MeshCryptoEngine.generateIdentityKeyPair()
        }
        val pubMap = keys.mapValues { it.value.publicKeyX509 }

        val delegates = (1..4).associate { idx -> "node$idx" to InMemoryDelegate(pubMap) }
        val transports = (1..4).associate { idx ->
            "node$idx" to network.createNode("node$idx", "Node $idx")
        }
        val routers = (1..4).associate { idx ->
            val id = "node$idx"
            id to MeshRouter(
                localNodeId = id,
                localPrivateKeyPkcs8 = { keys[id]?.privateKeyPkcs8 },
                transport = transports.getValue(id),
                delegate = delegates.getValue(id),
                scope = this,
                relayJitterRangeMs = 0..5
            )
        }

        routers.values.forEach { it.start() }
        delay(25)

        // Link 1 <-> 2 <-> 3 (4 is partitioned initially)
        network.linkPeers("node1", "node2")
        network.linkPeers("node2", "node3")
        delay(50)

        val published = routers.getValue("node1").publishEnvelope(
            type = EnvelopeType.DIRECT,
            targetId = "node4",
            payload = "Offline packet for node4".toByteArray(StandardCharsets.UTF_8)
        )
        delay(120)

        // Node 2 and 3 should have stored the envelope in outbox; Node 4 hasn't received it yet.
        assertTrue(delegates.getValue("node3").outbox.containsKey(published.msgId))
        assertTrue(delegates.getValue("node4").receivedLocally.isEmpty())

        // Heal partition: Node 3 <-> Node 4 connect -> Summary-Vector sync transfers missing envelope!
        network.linkPeers("node3", "node4")
        delay(150)

        val deliveredAtNode4 = delegates.getValue("node4").receivedLocally
        assertEquals(1, deliveredAtNode4.size)
        assertEquals(published.msgId, deliveredAtNode4.first().msgId)

        routers.values.forEach { it.stop() }
    }
}
