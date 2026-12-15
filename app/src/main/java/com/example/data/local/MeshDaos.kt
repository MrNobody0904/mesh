package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface LocalProfileDao {
    @Query("SELECT * FROM local_profile WHERE id = 1")
    fun observeProfile(): Flow<LocalProfileEntity?>

    @Query("SELECT * FROM local_profile WHERE id = 1")
    suspend fun getProfileOnce(): LocalProfileEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertProfile(profile: LocalProfileEntity)

    @Query("DELETE FROM local_profile")
    suspend fun deleteAll()
}

@Dao
interface MeshPeerDao {
    @Query("SELECT * FROM mesh_peers ORDER BY signalBars DESC, hops ASC, name ASC")
    fun observeAllPeers(): Flow<List<MeshPeerEntity>>

    @Query("SELECT * FROM mesh_peers WHERE lastMessageText != '' ORDER BY lastSortOrder DESC")
    fun observeConversations(): Flow<List<MeshPeerEntity>>

    @Query("SELECT * FROM mesh_peers WHERE id = :peerId LIMIT 1")
    fun observePeerById(peerId: String): Flow<MeshPeerEntity?>

    @Query("SELECT * FROM mesh_peers WHERE id = :peerId LIMIT 1")
    suspend fun getPeerById(peerId: String): MeshPeerEntity?

    @Query("SELECT * FROM mesh_peers WHERE publicKeyBase64 = :publicKey LIMIT 1")
    suspend fun getPeerByPublicKey(publicKey: String): MeshPeerEntity?

    @Query("SELECT COALESCE(SUM(unreadCount), 0) FROM mesh_peers")
    fun observeTotalUnreadCount(): Flow<Int>

    @Query("SELECT COUNT(*) FROM mesh_peers")
    fun observePeerCount(): Flow<Int>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPeers(peers: List<MeshPeerEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertPeer(peer: MeshPeerEntity)

    @Query("UPDATE mesh_peers SET connectionState = :state WHERE id = :peerId")
    suspend fun updateConnectionState(peerId: String, state: String)

    @Query("UPDATE mesh_peers SET isVerified = :verified, keyChangedWarning = 0 WHERE id = :peerId")
    suspend fun updateKeyVerified(peerId: String, verified: Boolean)

    @Query("UPDATE mesh_peers SET publicKeyBase64 = :publicKey, keyFingerprint = :fingerprint, isVerified = :verified, keyChangedWarning = :warning WHERE id = :peerId")
    suspend fun updatePeerIdentity(
        peerId: String,
        publicKey: String,
        fingerprint: String,
        verified: Boolean,
        warning: Boolean
    )

    @Query("UPDATE mesh_peers SET keyChangedWarning = 0 WHERE id = :peerId")
    suspend fun clearKeyChangedWarning(peerId: String)

    @Query("UPDATE mesh_peers SET groupKeyEpoch = :epoch WHERE id = :peerId")
    suspend fun updateGroupKeyEpoch(peerId: String, epoch: Int)

    @Query("UPDATE mesh_peers SET unreadCount = 0 WHERE id = :peerId")
    suspend fun clearUnreadCount(peerId: String)

    @Query("UPDATE mesh_peers SET lastMessageText = :text, lastMessageTime = :time, lastSortOrder = :sortOrder WHERE id = :peerId")
    suspend fun updateLastMessage(peerId: String, text: String, time: String, sortOrder: Long)

    @Query("DELETE FROM mesh_peers")
    suspend fun deleteAll()
}

@Dao
interface ChatMessageDao {
    @Query("SELECT * FROM chat_messages WHERE peerId = :peerId ORDER BY createdAtMillis ASC, id ASC")
    fun observeMessagesForPeer(peerId: String): Flow<List<ChatMessageEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMessages(messages: List<ChatMessageEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMessage(message: ChatMessageEntity)

    @Query("UPDATE chat_messages SET deliveryStatus = :status, hopInfo = :hopInfo WHERE envelopeId = :envelopeId")
    suspend fun updateDeliveryByEnvelopeId(envelopeId: String, status: String, hopInfo: String)

    @Query("DELETE FROM chat_messages")
    suspend fun deleteAll()
}

@Dao
interface SosAlertDao {
    @Query("SELECT * FROM sos_alerts ORDER BY createdAtMillis DESC, id DESC")
    fun observeAlerts(): Flow<List<SosAlertEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAlerts(alerts: List<SosAlertEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAlert(alert: SosAlertEntity)

    @Query("UPDATE sos_alerts SET isResolved = 1, title = :resolvedTitle, metaLine = :resolvedMeta WHERE id = :alertId")
    suspend fun markAlertResolved(alertId: Long, resolvedTitle: String, resolvedMeta: String)

    @Query("DELETE FROM sos_alerts")
    suspend fun deleteAll()
}

@Dao
interface OutboxPacketDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(packet: OutboxPacketEntity)

    @Query("SELECT * FROM outbox_packets WHERE expiresAtMillis > :nowMillis ORDER BY isSos DESC, createdAtMillis DESC")
    suspend fun getActive(nowMillis: Long): List<OutboxPacketEntity>

    @Query("SELECT * FROM outbox_packets WHERE msgId = :msgId LIMIT 1")
    suspend fun getById(msgId: String): OutboxPacketEntity?

    @Query("SELECT COUNT(*) FROM outbox_packets")
    fun observeCount(): Flow<Int>

    @Query("SELECT COUNT(*) FROM outbox_packets")
    suspend fun countOnce(): Int

    @Query("DELETE FROM outbox_packets WHERE expiresAtMillis <= :nowMillis")
    suspend fun deleteExpired(nowMillis: Long)

    @Query("DELETE FROM outbox_packets WHERE msgId IN (SELECT msgId FROM outbox_packets ORDER BY isSos ASC, createdAtMillis ASC LIMIT :limit)")
    suspend fun evictOldestNonSosFirst(limit: Int)

    @Query("DELETE FROM outbox_packets")
    suspend fun deleteAll()
}

@Dao
interface SeenPacketDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(seen: SeenPacketEntity)

    @Query("SELECT EXISTS(SELECT 1 FROM seen_packets WHERE msgId = :msgId)")
    suspend fun exists(msgId: String): Boolean

    @Query("SELECT COUNT(*) FROM seen_packets")
    fun observeCount(): Flow<Int>

    @Query("DELETE FROM seen_packets WHERE expiresAtMillis <= :nowMillis")
    suspend fun deleteExpired(nowMillis: Long)

    @Query("DELETE FROM seen_packets")
    suspend fun deleteAll()
}

@Dao
interface GroupMemberDao {
    @Query("SELECT * FROM group_members WHERE groupId = :groupId ORDER BY addedAtMillis ASC")
    fun observeMembers(groupId: String): Flow<List<GroupMemberEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertMembers(members: List<GroupMemberEntity>)

    @Query("DELETE FROM group_members WHERE groupId = :groupId AND peerId = :peerId")
    suspend fun removeMember(groupId: String, peerId: String)

    @Query("DELETE FROM group_members")
    suspend fun deleteAll()
}

@Dao
interface MeshAttachmentDao {
    @Query("SELECT * FROM mesh_attachments WHERE peerId = :peerId")
    fun observeForPeer(peerId: String): Flow<List<MeshAttachmentEntity>>

    @Query("SELECT COALESCE(SUM(byteSize), 0) FROM mesh_attachments")
    fun observeTotalBytes(): Flow<Long>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(attachment: MeshAttachmentEntity)

    @Query("UPDATE mesh_attachments SET transferStatus = :status, progress = :progress WHERE id = :id")
    suspend fun updateProgress(id: String, status: String, progress: Float)

    @Query("DELETE FROM mesh_attachments")
    suspend fun deleteAll()
}

@Dao
interface MeshSettingsDao {
    @Query("SELECT * FROM mesh_settings WHERE id = 1")
    fun observeSettings(): Flow<MeshSettingsEntity?>

    @Query("SELECT * FROM mesh_settings WHERE id = 1")
    suspend fun getSettingsOnce(): MeshSettingsEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(settings: MeshSettingsEntity)

    @Query("DELETE FROM mesh_settings")
    suspend fun deleteAll()
}
