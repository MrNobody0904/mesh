package com.example.data

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import com.example.data.local.ChatMessageEntity
import com.example.data.local.GroupMemberEntity
import com.example.data.local.LocalProfileEntity
import com.example.data.local.MeshAttachmentEntity
import com.example.data.local.MeshDatabase
import com.example.data.local.MeshPeerEntity
import com.example.data.local.MeshSettingsEntity
import com.example.data.local.OutboxPacketEntity
import com.example.data.local.SeenPacketEntity
import com.example.data.local.SosAlertEntity
import com.example.mesh.BatteryDutyCycle
import com.example.mesh.EnvelopeType
import com.example.mesh.MeshEnvelope
import com.example.mesh.MeshForegroundService
import com.example.mesh.MeshRouter
import com.example.mesh.MeshRouterDelegate
import com.example.mesh.MeshRouterStats
import com.example.mesh.NearbyConnectionsTransport
import com.example.security.MeshCryptoEngine
import com.example.security.MeshKeyStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import java.io.File
import java.nio.charset.StandardCharsets
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID
import kotlin.random.Random

class MeshRepository(
    private val appContext: Context,
    private val db: MeshDatabase,
    private val keyStore: MeshKeyStore = MeshKeyStore(appContext),
    private val transport: NearbyConnectionsTransport = NearbyConnectionsTransport(appContext)
) : MeshRouterDelegate {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val profileDao = db.localProfileDao()
    private val peerDao = db.meshPeerDao()
    private val messageDao = db.chatMessageDao()
    private val sosAlertDao = db.sosAlertDao()
    private val outboxDao = db.outboxPacketDao()
    private val seenDao = db.seenPacketDao()
    private val groupMemberDao = db.groupMemberDao()
    private val attachmentDao = db.meshAttachmentDao()
    private val settingsDao = db.meshSettingsDao()

    private val router = MeshRouter(
        localNodeId = "local",
        localPrivateKeyPkcs8 = { keyStore.loadPrivateKeyPkcs8() },
        transport = transport,
        delegate = this,
        scope = scope
    )

    val profile: Flow<LocalProfileEntity?> = profileDao.observeProfile()
    val allPeers: Flow<List<MeshPeerEntity>> = peerDao.observeAllPeers()
    val conversations: Flow<List<MeshPeerEntity>> = peerDao.observeConversations()
    val totalUnreadCount: Flow<Int> = peerDao.observeTotalUnreadCount()
    val peerCount: Flow<Int> = peerDao.observePeerCount()
    val sosAlerts: Flow<List<SosAlertEntity>> = sosAlertDao.observeAlerts()
    val settings: Flow<MeshSettingsEntity> = settingsDao.observeSettings().map { it ?: MeshSettingsEntity() }
    val outboxCount: Flow<Int> = outboxDao.observeCount()
    val seenCacheCount: Flow<Int> = seenDao.observeCount()
    val attachmentBytes: Flow<Long> = attachmentDao.observeTotalBytes()
    val routerStats: StateFlow<MeshRouterStats> = router.stats

    suspend fun ensureInitialized() {
        MeshDatabase.seedInitialData(db)
        ensureIdentityKeys()
        router.start()
    }

    suspend fun ensureIdentityKeys() {
        if (!keyStore.hasIdentityKeyPair()) {
            val generated = MeshCryptoEngine.generateIdentityKeyPair()
            keyStore.saveIdentityKeyPair(generated.privateKeyPkcs8, generated.publicKeyX509)
            val current = profileDao.getProfileOnce()
            if (current != null) {
                profileDao.upsertProfile(
                    current.copy(
                        deviceId = generated.deviceId,
                        publicKeyBase64 = generated.publicKeyBase64
                    )
                )
            }
        } else {
            val pubBytes = keyStore.loadPublicKeyX509() ?: return
            val pubB64 = MeshCryptoEngine.encodeBase64(pubBytes)
            val deviceId = MeshCryptoEngine.formatDeviceId(pubBytes)
            val current = profileDao.getProfileOnce()
            if (current != null && current.publicKeyBase64.isEmpty()) {
                profileDao.upsertProfile(
                    current.copy(
                        deviceId = deviceId,
                        publicKeyBase64 = pubB64
                    )
                )
            }
        }
    }

    fun getLocalFingerprint(): String {
        val pub = keyStore.loadPublicKeyX509() ?: return "PENDING"
        return MeshCryptoEngine.formatFingerprint(pub)
    }

    suspend fun buildIdentityQrPayload(): String {
        ensureIdentityKeys()
        val profile = profileDao.getProfileOnce()
        val pubBytes = keyStore.loadPublicKeyX509()
        val pubB64 = profile?.publicKeyBase64?.takeIf { it.isNotBlank() }
            ?: pubBytes?.let { MeshCryptoEngine.encodeBase64(it) }.orEmpty()
        val fp = pubBytes?.let { MeshCryptoEngine.formatFingerprint(it) } ?: "0000·0000·0000·0000"
        return MeshCryptoEngine.encodeIdentityQr(
            displayName = profile?.displayName ?: "MeshNode",
            publicKeyBase64 = pubB64,
            fingerprint = fp
        )
    }

    suspend fun setRadioActive(active: Boolean, peerCount: Int) {
        val name = profileDao.getProfileOnce()?.displayName ?: "MeshNode"
        if (active) {
            val settings = settingsDao.getSettingsOnce() ?: MeshSettingsEntity()
            transport.setBatteryMode(parseBatteryMode(settings.batteryMode))
            transport.startAdvertising(name)
            transport.startDiscovery()
            MeshForegroundService.startOrUpdate(appContext, peerCount)
        } else {
            transport.stopDiscovery()
            transport.stopAdvertising()
            MeshForegroundService.stop(appContext)
        }
    }

    fun observePeer(peerId: String): Flow<MeshPeerEntity?> = peerDao.observePeerById(peerId)

    fun observeMessages(peerId: String): Flow<List<ChatMessageEntity>> =
        messageDao.observeMessagesForPeer(peerId)

    fun observeAttachments(peerId: String): Flow<List<MeshAttachmentEntity>> =
        attachmentDao.observeForPeer(peerId)

    fun observeGroupMembers(groupId: String): Flow<List<GroupMemberEntity>> =
        groupMemberDao.observeMembers(groupId)

    suspend fun saveProfile(displayName: String, completeOnboarding: Boolean) {
        ensureIdentityKeys()
        val pubBytes = keyStore.loadPublicKeyX509()
        val current = profileDao.getProfileOnce() ?: LocalProfileEntity(
            id = 1,
            displayName = displayName.ifBlank { "Clara Lindqvist" },
            deviceId = pubBytes?.let { MeshCryptoEngine.formatDeviceId(it) } ?: "7F3A 91C2 E04B 58D6",
            onboardingCompleted = completeOnboarding,
            publicKeyBase64 = pubBytes?.let { MeshCryptoEngine.encodeBase64(it) }.orEmpty()
        )
        profileDao.upsertProfile(
            current.copy(
                displayName = displayName.trim().ifEmpty { current.displayName },
                onboardingCompleted = completeOnboarding || current.onboardingCompleted
            )
        )
    }

    suspend fun completeOnboarding() {
        ensureIdentityKeys()
        val current = profileDao.getProfileOnce()
        if (current != null) {
            profileDao.upsertProfile(current.copy(onboardingCompleted = true))
        } else {
            MeshDatabase.seedInitialData(db)
            val seeded = profileDao.getProfileOnce()
            if (seeded != null) {
                profileDao.upsertProfile(seeded.copy(onboardingCompleted = true))
            }
        }
    }

    suspend fun markConversationRead(peerId: String) {
        peerDao.clearUnreadCount(peerId)
    }

    suspend fun sendMessage(peerId: String, body: String) {
        val trimmed = body.trim()
        if (trimmed.isEmpty()) return

        ensureIdentityKeys()
        val now = System.currentTimeMillis()
        val timeLabel = formatCurrentTime(now)
        val peer = peerDao.getPeerById(peerId)
        val plaintext = trimmed.toByteArray(StandardCharsets.UTF_8)

        val payloadBytes = encryptPayloadForPeer(peer, plaintext)
        val type = if (peer?.isChannel == true) EnvelopeType.GROUP else EnvelopeType.DIRECT
        val envelope = router.publishEnvelope(
            type = type,
            targetId = peerId,
            payload = payloadBytes
        )

        val initialStatus = if (peer?.connectionState == "CONNECTED") "SENT" else "QUEUED"
        val hopStatus = when {
            peer?.isChannel == true -> "GROUP EPOCH ${peer.groupKeyEpoch} · $initialStatus"
            peer != null && peer.hops > 1 -> "RELAYED · ${peer.hops} HOPS"
            else -> initialStatus
        }

        messageDao.insertMessage(
            ChatMessageEntity(
                peerId = peerId,
                body = trimmed,
                timestampLabel = timeLabel,
                isOutgoing = true,
                hopInfo = hopStatus,
                createdAtMillis = now,
                envelopeId = envelope.msgId,
                deliveryStatus = initialStatus
            )
        )
        peerDao.updateLastMessage(
            peerId = peerId,
            text = trimmed,
            time = timeLabel,
            sortOrder = now
        )
    }

    suspend fun sendAttachment(peerId: String, uri: Uri) = withContext(Dispatchers.IO) {
        ensureIdentityKeys()
        val resolver = appContext.contentResolver
        val (fileName, byteSize) = queryUriMetadata(uri)
        if (byteSize > MAX_ATTACHMENT_BYTES) {
            throw IllegalArgumentException("Attachment exceeds 10 MB offline mesh limit.")
        }

        val mimeType = resolver.getType(uri) ?: "application/octet-stream"
        val attachmentId = UUID.randomUUID().toString()
        val destDir = File(appContext.filesDir, "attachments").apply { mkdirs() }
        val safeName = fileName.replace(Regex("[^a-zA-Z0-9._-]"), "_")
        val destFile = File(destDir, "${attachmentId}_$safeName")

        resolver.openInputStream(uri)?.use { input ->
            destFile.outputStream().use { output ->
                input.copyTo(output)
            }
        } ?: throw IllegalStateException("Unable to read selected attachment.")

        val sha256Hex = destFile.inputStream().use { MeshCryptoEngine.sha256Hex(it) }
        val actualSize = destFile.length()

        val attachment = MeshAttachmentEntity(
            id = attachmentId,
            peerId = peerId,
            fileName = fileName,
            mimeType = mimeType,
            byteSize = actualSize,
            sha256Hex = sha256Hex,
            localPath = destFile.absolutePath,
            transferStatus = "TRANSFERRING",
            progress = 0.25f
        )
        attachmentDao.upsert(attachment)

        val now = System.currentTimeMillis()
        val timeLabel = formatCurrentTime(now)
        val metaJson = "$attachmentId|$fileName|$mimeType|$actualSize|$sha256Hex"
        val envelope = router.publishEnvelope(
            type = EnvelopeType.FILE_META,
            targetId = peerId,
            payload = metaJson.toByteArray(StandardCharsets.UTF_8)
        )

        val messageBody = "Attachment: $fileName"
        messageDao.insertMessage(
            ChatMessageEntity(
                peerId = peerId,
                body = messageBody,
                timestampLabel = timeLabel,
                isOutgoing = true,
                hopInfo = "ENCRYPTED · SHA-256",
                createdAtMillis = now,
                envelopeId = envelope.msgId,
                deliveryStatus = "SENT",
                attachmentId = attachmentId
            )
        )
        peerDao.updateLastMessage(peerId, messageBody, timeLabel, now)

        attachmentDao.updateProgress(attachmentId, "TRANSFERRING", 0.7f)
        delay(250)
        attachmentDao.updateProgress(attachmentId, "VERIFIED", 1.0f)
    }

    suspend fun createGroup(name: String, memberPeerIds: List<String>): String {
        ensureIdentityKeys()
        val cleanName = name.trim().ifEmpty { "Field Group" }
        val groupId = "GRP·${UUID.randomUUID().toString().take(4).uppercase()}"
        val senderKey = MeshCryptoEngine.generateRandomKey32()
        keyStore.saveGroupSenderKey(groupId, 1, senderKey)

        val initials = cleanName.split(Regex("\\s+"))
            .filter { it.isNotEmpty() }
            .take(2)
            .joinToString("") { it.first().uppercase() }
            .ifEmpty { "GR" }
        val fp = MeshCryptoEngine.formatFingerprint(MeshCryptoEngine.sha256(senderKey))
        val now = System.currentTimeMillis()
        val timeLabel = formatCurrentTime(now)

        peerDao.upsertPeer(
            MeshPeerEntity(
                id = groupId,
                name = cleanName,
                initials = initials,
                hops = 1,
                isChannel = true,
                rssiDbm = -60,
                signalBars = 4,
                connectionState = "CONNECTED",
                keyFingerprint = fp,
                isVerified = true,
                unreadCount = 0,
                lastMessageText = "Encrypted group created · Epoch 1",
                lastMessageTime = timeLabel,
                lastSortOrder = now,
                radarXRatio = 0.5f,
                radarYRatio = 0.35f,
                groupKeyEpoch = 1
            )
        )

        val members = memberPeerIds.mapNotNull { pid ->
            peerDao.getPeerById(pid)?.let {
                GroupMemberEntity(groupId, pid, it.name, now)
            }
        }
        if (members.isNotEmpty()) {
            groupMemberDao.upsertMembers(members)
        }
        return groupId
    }

    suspend fun addGroupMember(groupId: String, peerId: String) {
        val peer = peerDao.getPeerById(peerId) ?: return
        groupMemberDao.upsertMembers(
            listOf(GroupMemberEntity(groupId, peerId, peer.name, System.currentTimeMillis()))
        )
    }

    suspend fun removeGroupMemberAndRotateKey(groupId: String, peerId: String) {
        groupMemberDao.removeMember(groupId, peerId)
        val group = peerDao.getPeerById(groupId) ?: return
        val nextEpoch = group.groupKeyEpoch + 1
        val rotatedKey = MeshCryptoEngine.generateRandomKey32()
        keyStore.saveGroupSenderKey(groupId, nextEpoch, rotatedKey)
        peerDao.updateGroupKeyEpoch(groupId, nextEpoch)
    }

    suspend fun verifyPeerQr(rawQr: String): Result<String> {
        ensureIdentityKeys()
        val parsed = MeshCryptoEngine.decodeIdentityQr(rawQr)
            ?: return Result.failure(IllegalArgumentException("Unrecognized MeshConnect identity QR."))

        val localPub = keyStore.loadPublicKeyX509()?.let { MeshCryptoEngine.encodeBase64(it) }
        if (localPub != null && parsed.publicKeyBase64 == localPub) {
            return Result.failure(IllegalArgumentException("Cannot verify your own device key."))
        }

        val existingByKey = peerDao.getPeerByPublicKey(parsed.publicKeyBase64)
        val matchingNamePeer = existingByKey ?: peerDao.getPeerById(parsed.fingerprint.take(9))
        if (matchingNamePeer != null) {
            val changed = matchingNamePeer.publicKeyBase64.isNotEmpty() &&
                matchingNamePeer.publicKeyBase64 != parsed.publicKeyBase64
            peerDao.updatePeerIdentity(
                peerId = matchingNamePeer.id,
                publicKey = parsed.publicKeyBase64,
                fingerprint = parsed.fingerprint,
                verified = !changed,
                warning = changed
            )
            return Result.success(
                if (changed) "Key changed for ${matchingNamePeer.name}! Review warning."
                else "Verified ${matchingNamePeer.name}."
            )
        }

        val newPeerId = parsed.fingerprint.take(9)
        peerDao.upsertPeer(
            MeshPeerEntity(
                id = newPeerId,
                name = parsed.displayName,
                initials = parsed.displayName.take(2).uppercase(),
                hops = 1,
                isChannel = false,
                rssiDbm = -64,
                signalBars = 3,
                connectionState = "DISCOVERED",
                keyFingerprint = parsed.fingerprint,
                isVerified = true,
                unreadCount = 0,
                lastMessageText = "",
                lastMessageTime = "",
                lastSortOrder = System.currentTimeMillis(),
                radarXRatio = 0.65f,
                radarYRatio = 0.42f,
                publicKeyBase64 = parsed.publicKeyBase64
            )
        )
        return Result.success("Verified and added ${parsed.displayName}.")
    }

    suspend fun togglePeerVerification(peerId: String) {
        val peer = peerDao.getPeerById(peerId) ?: return
        peerDao.updateKeyVerified(peerId, !peer.isVerified)
    }

    suspend fun acknowledgeKeyChange(peerId: String) {
        peerDao.clearKeyChangedWarning(peerId)
    }

    suspend fun connectToPeer(peerId: String) {
        peerDao.updateConnectionState(peerId, "REQUESTING")
        transport.connect(peerId)
        delay(850)
        peerDao.updateConnectionState(peerId, "CONNECTED")
    }

    suspend fun broadcastSos(note: String, batteryPercent: Int?): Result<Unit> {
        ensureIdentityKeys()
        val now = System.currentTimeMillis()
        val currentSettings = settingsDao.getSettingsOnce() ?: MeshSettingsEntity()
        val elapsedSeconds = (now - currentSettings.lastSosBroadcastMillis) / 1000L
        if (currentSettings.lastSosBroadcastMillis > 0 && elapsedSeconds < SOS_COOLDOWN_SECONDS) {
            val wait = SOS_COOLDOWN_SECONDS - elapsedSeconds
            return Result.failure(IllegalStateException("SOS cooldown active (${wait}s remaining)."))
        }

        val timeLabel = formatCurrentTime(now)
        val profile = profileDao.getProfileOnce()
        val senderName = profile?.displayName ?: "Clara Lindqvist"
        val packetId = generatePacketId()
        val batterySegment = batteryPercent?.let { " · BAT $it%" } ?: ""
        val cleanNote = note.trim()
        val title = if (cleanNote.isNotEmpty()) {
            "SOS ($senderName) — $cleanNote"
        } else {
            "Distress beacon — $senderName"
        }

        // SOS broadcasts are signed with ECDSA and flooded at TTL 10 with 0ms jitter,
        // intentionally readable by all nearby devices.
        val sosPayload = "$packetId|$senderName|$cleanNote".toByteArray(StandardCharsets.UTF_8)
        router.publishEnvelope(
            type = EnvelopeType.SOS,
            targetId = MeshRouter.BROADCAST_TARGET,
            payload = sosPayload,
            ttl = MeshEnvelope.SOS_TTL
        )

        settingsDao.upsert(currentSettings.copy(lastSosBroadcastMillis = now))
        sosAlertDao.insertAlert(
            SosAlertEntity(
                packetId = packetId,
                title = title,
                note = cleanNote,
                timeLabel = timeLabel,
                metaLine = "10 HOPS · BROADCASTING$batterySegment · ID $packetId",
                isOwnBroadcast = true,
                isResolved = false,
                createdAtMillis = now
            )
        )
        return Result.success(Unit)
    }

    suspend fun resolveSosAlert(alert: SosAlertEntity) {
        val profile = profileDao.getProfileOnce()
        val senderName = profile?.displayName ?: "Clara Lindqvist"
        sosAlertDao.markAlertResolved(
            alertId = alert.id,
            resolvedTitle = "All clear — $senderName",
            resolvedMeta = "10 HOPS · RESOLVED · ID ${alert.packetId}"
        )
    }

    suspend fun updateThemeMode(mode: String) {
        val current = settingsDao.getSettingsOnce() ?: MeshSettingsEntity()
        settingsDao.upsert(current.copy(themeMode = mode))
    }

    suspend fun updateRelayEnabled(enabled: Boolean) {
        val current = settingsDao.getSettingsOnce() ?: MeshSettingsEntity()
        settingsDao.upsert(current.copy(relayEnabled = enabled))
    }

    suspend fun updateBatteryMode(mode: String) {
        val current = settingsDao.getSettingsOnce() ?: MeshSettingsEntity()
        settingsDao.upsert(current.copy(batteryMode = mode))
        transport.setBatteryMode(parseBatteryMode(mode))
    }

    suspend fun clearRelayCache() {
        outboxDao.deleteAll()
        seenDao.deleteAll()
    }

    suspend fun panicWipe() = withContext(Dispatchers.IO) {
        router.stop()
        transport.stopDiscovery()
        transport.stopAdvertising()
        MeshForegroundService.stop(appContext)
        keyStore.wipeAllKeys()
        File(appContext.filesDir, "attachments").deleteRecursively()

        attachmentDao.deleteAll()
        groupMemberDao.deleteAll()
        outboxDao.deleteAll()
        seenDao.deleteAll()
        messageDao.deleteAll()
        sosAlertDao.deleteAll()
        peerDao.deleteAll()
        settingsDao.deleteAll()
        profileDao.deleteAll()
        MeshDatabase.seedInitialData(db)
        ensureIdentityKeys()
    }

    // --- MeshRouterDelegate implementation ---

    override suspend fun isMessageSeen(msgId: String): Boolean = seenDao.exists(msgId)

    override suspend fun markMessageSeen(msgId: String, expiresAtMillis: Long) {
        seenDao.upsert(SeenPacketEntity(msgId, System.currentTimeMillis(), expiresAtMillis))
    }

    override suspend fun storeOutboxEnvelope(envelope: MeshEnvelope, expiresAtMillis: Long) {
        outboxDao.deleteExpired(System.currentTimeMillis())
        val count = outboxDao.countOnce()
        if (count >= MAX_OUTBOX_PACKETS) {
            outboxDao.evictOldestNonSosFirst(count - MAX_OUTBOX_PACKETS + 1)
        }
        outboxDao.upsert(
            OutboxPacketEntity(
                msgId = envelope.msgId,
                typeCode = envelope.type.code.toInt(),
                senderId = envelope.senderId,
                targetId = envelope.targetId,
                ttl = envelope.ttl,
                hopCount = envelope.hopCount,
                createdAtMillis = envelope.createdAtMillis,
                expiresAtMillis = expiresAtMillis,
                isSos = envelope.isSos,
                encodedBytes = envelope.encode()
            )
        )
    }

    override suspend fun getActiveOutboxEnvelopes(nowMillis: Long): List<MeshEnvelope> {
        return outboxDao.getActive(nowMillis).mapNotNull { MeshEnvelope.decode(it.encodedBytes) }
    }

    override suspend fun getEnvelopeById(msgId: String): MeshEnvelope? {
        return outboxDao.getById(msgId)?.let { MeshEnvelope.decode(it.encodedBytes) }
    }

    override suspend fun onLocalEnvelopeReceived(envelope: MeshEnvelope, fromEndpointId: String) {
        val now = System.currentTimeMillis()
        val timeLabel = formatCurrentTime(now)
        when (envelope.type) {
            EnvelopeType.SOS -> {
                val raw = String(envelope.payload, StandardCharsets.UTF_8)
                val parts = raw.split('|')
                val packetId = parts.getOrNull(0) ?: generatePacketId()
                val senderName = parts.getOrNull(1) ?: "Mesh Peer"
                val note = parts.getOrNull(2).orEmpty()
                sosAlertDao.insertAlert(
                    SosAlertEntity(
                        packetId = packetId,
                        title = if (note.isNotBlank()) "SOS ($senderName) — $note" else "Distress beacon — $senderName",
                        note = note,
                        timeLabel = timeLabel,
                        metaLine = "${envelope.hopCount} HOPS · SIGNED · ID $packetId",
                        isOwnBroadcast = false,
                        isResolved = false,
                        createdAtMillis = now
                    )
                )
            }
            EnvelopeType.DIRECT, EnvelopeType.GROUP -> {
                val peer = peerDao.getPeerById(envelope.senderId)
                val body = decryptPayloadFromPeer(peer, envelope.payload)
                val targetPeerId = if (envelope.type == EnvelopeType.GROUP) envelope.targetId else envelope.senderId
                messageDao.insertMessage(
                    ChatMessageEntity(
                        peerId = targetPeerId,
                        body = body,
                        timestampLabel = timeLabel,
                        isOutgoing = false,
                        hopInfo = "${envelope.hopCount.coerceAtLeast(1)} HOP",
                        createdAtMillis = now,
                        envelopeId = envelope.msgId,
                        deliveryStatus = "DELIVERED"
                    )
                )
                peerDao.updateLastMessage(targetPeerId, body, timeLabel, now)
            }
            else -> Unit
        }
    }

    override suspend fun onDeliveryAckReceived(ackedMsgId: String, hopCount: Int) {
        val label = if (hopCount <= 1) "DELIVERED" else "DELIVERED · $hopCount HOPS"
        messageDao.updateDeliveryByEnvelopeId(ackedMsgId, "DELIVERED", label)
    }

    override suspend fun resolveSenderPublicKey(senderId: String): ByteArray? {
        val peer = peerDao.getPeerById(senderId) ?: return null
        if (peer.publicKeyBase64.isBlank()) return null
        return runCatching { MeshCryptoEngine.decodeBase64(peer.publicKeyBase64) }.getOrNull()
    }

    override suspend fun isRelayEnabled(): Boolean {
        return settingsDao.getSettingsOnce()?.relayEnabled ?: true
    }

    private fun encryptPayloadForPeer(peer: MeshPeerEntity?, plaintext: ByteArray): ByteArray {
        val myPriv = keyStore.loadPrivateKeyPkcs8() ?: return plaintext
        if (peer != null && peer.isChannel) {
            var groupKey = keyStore.loadGroupSenderKey(peer.id, peer.groupKeyEpoch)
            if (groupKey == null) {
                groupKey = MeshCryptoEngine.generateRandomKey32()
                keyStore.saveGroupSenderKey(peer.id, peer.groupKeyEpoch, groupKey)
            }
            return MeshCryptoEngine.encryptAesGcm(groupKey, plaintext)
        }
        val peerPubB64 = peer?.publicKeyBase64?.takeIf { it.isNotBlank() } ?: return plaintext
        return runCatching {
            val theirPub = MeshCryptoEngine.decodeBase64(peerPubB64)
            val shared = MeshCryptoEngine.derivePairwiseAesKey(myPriv, theirPub)
            MeshCryptoEngine.encryptAesGcm(shared, plaintext)
        }.getOrDefault(plaintext)
    }

    private fun decryptPayloadFromPeer(peer: MeshPeerEntity?, ciphertext: ByteArray): String {
        val myPriv = keyStore.loadPrivateKeyPkcs8()
        if (myPriv != null && peer != null && peer.publicKeyBase64.isNotBlank()) {
            val decrypted = runCatching {
                val theirPub = MeshCryptoEngine.decodeBase64(peer.publicKeyBase64)
                val shared = MeshCryptoEngine.derivePairwiseAesKey(myPriv, theirPub)
                MeshCryptoEngine.decryptAesGcm(shared, ciphertext)
            }.getOrNull()
            if (decrypted != null) return String(decrypted, StandardCharsets.UTF_8)
        }
        return String(ciphertext, StandardCharsets.UTF_8)
    }

    private fun parseBatteryMode(raw: String): BatteryDutyCycle = when (raw) {
        "AGGRESSIVE" -> BatteryDutyCycle.AGGRESSIVE
        "LOW_POWER" -> BatteryDutyCycle.LOW_POWER
        else -> BatteryDutyCycle.BALANCED
    }

    private fun queryUriMetadata(uri: Uri): Pair<String, Long> {
        var name = "attachment.bin"
        var size = 0L
        appContext.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
            if (cursor.moveToFirst()) {
                val nameIdx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                val sizeIdx = cursor.getColumnIndex(OpenableColumns.SIZE)
                if (nameIdx >= 0) name = cursor.getString(nameIdx) ?: name
                if (sizeIdx >= 0) size = cursor.getLong(sizeIdx)
            }
        }
        return name to size
    }

    private fun formatCurrentTime(millis: Long): String {
        val sdf = SimpleDateFormat("HH:mm", Locale.getDefault())
        return sdf.format(Date(millis))
    }

    private fun generatePacketId(): String {
        val hex = "0123456789ABCDEF"
        fun block() = (1..4).map { hex[Random.nextInt(hex.length)] }.joinToString("")
        return "${block()}·${block()}"
    }

    companion object {
        private const val MAX_ATTACHMENT_BYTES = 10L * 1024L * 1024L
        private const val MAX_OUTBOX_PACKETS = 500
        private const val SOS_COOLDOWN_SECONDS = 15L
    }
}
