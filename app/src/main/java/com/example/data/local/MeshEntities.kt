package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "local_profile")
data class LocalProfileEntity(
    @PrimaryKey val id: Int = 1,
    val displayName: String,
    val deviceId: String,
    val onboardingCompleted: Boolean,
    val publicKeyBase64: String = ""
)

@Entity(tableName = "mesh_peers")
data class MeshPeerEntity(
    @PrimaryKey val id: String,
    val name: String,
    val initials: String,
    val hops: Int,
    val isChannel: Boolean,
    val rssiDbm: Int,
    val signalBars: Int,
    val connectionState: String, // CONNECTED, REQUESTING, DISCOVERED
    val keyFingerprint: String,
    val isVerified: Boolean,
    val unreadCount: Int,
    val lastMessageText: String,
    val lastMessageTime: String,
    val lastSortOrder: Long,
    val radarXRatio: Float,
    val radarYRatio: Float,
    val publicKeyBase64: String = "",
    val keyChangedWarning: Boolean = false,
    val groupKeyEpoch: Int = 1
)

@Entity(tableName = "chat_messages")
data class ChatMessageEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val peerId: String,
    val senderLabel: String? = null,
    val body: String,
    val timestampLabel: String,
    val isOutgoing: Boolean,
    val hopInfo: String,
    val createdAtMillis: Long,
    val envelopeId: String = "",
    val deliveryStatus: String = "DELIVERED", // QUEUED, SENT, RELAYED, DELIVERED, FAILED
    val attachmentId: String? = null
)

@Entity(tableName = "sos_alerts")
data class SosAlertEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val packetId: String,
    val title: String,
    val note: String,
    val timeLabel: String,
    val metaLine: String,
    val isOwnBroadcast: Boolean,
    val isResolved: Boolean,
    val createdAtMillis: Long
)

@Entity(tableName = "outbox_packets")
data class OutboxPacketEntity(
    @PrimaryKey val msgId: String,
    val typeCode: Int,
    val senderId: String,
    val targetId: String,
    val ttl: Int,
    val hopCount: Int,
    val createdAtMillis: Long,
    val expiresAtMillis: Long,
    val isSos: Boolean,
    val encodedBytes: ByteArray
) {
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is OutboxPacketEntity) return false
        return msgId == other.msgId && encodedBytes.contentEquals(other.encodedBytes)
    }

    override fun hashCode(): Int = 31 * msgId.hashCode() + encodedBytes.contentHashCode()
}

@Entity(tableName = "seen_packets")
data class SeenPacketEntity(
    @PrimaryKey val msgId: String,
    val seenAtMillis: Long,
    val expiresAtMillis: Long
)

@Entity(
    tableName = "group_members",
    primaryKeys = ["groupId", "peerId"]
)
data class GroupMemberEntity(
    val groupId: String,
    val peerId: String,
    val displayName: String,
    val addedAtMillis: Long
)

@Entity(tableName = "mesh_attachments")
data class MeshAttachmentEntity(
    @PrimaryKey val id: String,
    val peerId: String,
    val fileName: String,
    val mimeType: String,
    val byteSize: Long,
    val sha256Hex: String,
    val localPath: String,
    val transferStatus: String, // TRANSFERRING, VERIFIED, FAILED
    val progress: Float
)

@Entity(tableName = "mesh_settings")
data class MeshSettingsEntity(
    @PrimaryKey val id: Int = 1,
    val themeMode: String = "SYSTEM", // SYSTEM, LIGHT, DARK
    val relayEnabled: Boolean = true,
    val batteryMode: String = "BALANCED", // AGGRESSIVE, BALANCED, LOW_POWER
    val lastSosBroadcastMillis: Long = 0L
)
