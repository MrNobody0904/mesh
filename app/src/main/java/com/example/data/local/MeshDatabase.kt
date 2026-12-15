package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

@Database(
    entities = [
        LocalProfileEntity::class,
        MeshPeerEntity::class,
        ChatMessageEntity::class,
        SosAlertEntity::class,
        OutboxPacketEntity::class,
        SeenPacketEntity::class,
        GroupMemberEntity::class,
        MeshAttachmentEntity::class,
        MeshSettingsEntity::class
    ],
    version = 2,
    exportSchema = false
)
abstract class MeshDatabase : RoomDatabase() {
    abstract fun localProfileDao(): LocalProfileDao
    abstract fun meshPeerDao(): MeshPeerDao
    abstract fun chatMessageDao(): ChatMessageDao
    abstract fun sosAlertDao(): SosAlertDao
    abstract fun outboxPacketDao(): OutboxPacketDao
    abstract fun seenPacketDao(): SeenPacketDao
    abstract fun groupMemberDao(): GroupMemberDao
    abstract fun meshAttachmentDao(): MeshAttachmentDao
    abstract fun meshSettingsDao(): MeshSettingsDao

    companion object {
        @Volatile
        private var INSTANCE: MeshDatabase? = null

        val MIGRATION_1_2: Migration = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE local_profile ADD COLUMN publicKeyBase64 TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE mesh_peers ADD COLUMN publicKeyBase64 TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE mesh_peers ADD COLUMN keyChangedWarning INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE mesh_peers ADD COLUMN groupKeyEpoch INTEGER NOT NULL DEFAULT 1")
                db.execSQL("ALTER TABLE chat_messages ADD COLUMN envelopeId TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE chat_messages ADD COLUMN deliveryStatus TEXT NOT NULL DEFAULT 'DELIVERED'")
                db.execSQL("ALTER TABLE chat_messages ADD COLUMN attachmentId TEXT")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS outbox_packets (
                        msgId TEXT NOT NULL PRIMARY KEY,
                        typeCode INTEGER NOT NULL,
                        senderId TEXT NOT NULL,
                        targetId TEXT NOT NULL,
                        ttl INTEGER NOT NULL,
                        hopCount INTEGER NOT NULL,
                        createdAtMillis INTEGER NOT NULL,
                        expiresAtMillis INTEGER NOT NULL,
                        isSos INTEGER NOT NULL,
                        encodedBytes BLOB NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS seen_packets (
                        msgId TEXT NOT NULL PRIMARY KEY,
                        seenAtMillis INTEGER NOT NULL,
                        expiresAtMillis INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS group_members (
                        groupId TEXT NOT NULL,
                        peerId TEXT NOT NULL,
                        displayName TEXT NOT NULL,
                        addedAtMillis INTEGER NOT NULL,
                        PRIMARY KEY(groupId, peerId)
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS mesh_attachments (
                        id TEXT NOT NULL PRIMARY KEY,
                        peerId TEXT NOT NULL,
                        fileName TEXT NOT NULL,
                        mimeType TEXT NOT NULL,
                        byteSize INTEGER NOT NULL,
                        sha256Hex TEXT NOT NULL,
                        localPath TEXT NOT NULL,
                        transferStatus TEXT NOT NULL,
                        progress REAL NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS mesh_settings (
                        id INTEGER NOT NULL PRIMARY KEY,
                        themeMode TEXT NOT NULL,
                        relayEnabled INTEGER NOT NULL,
                        batteryMode TEXT NOT NULL,
                        lastSosBroadcastMillis INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
            }
        }

        fun getInstance(context: Context): MeshDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: buildDatabase(context.applicationContext).also { INSTANCE = it }
            }
        }

        private fun buildDatabase(appContext: Context): MeshDatabase {
            lateinit var db: MeshDatabase
            db = Room.databaseBuilder(
                appContext,
                MeshDatabase::class.java,
                "meshconnect_local.db"
            )
                .addMigrations(MIGRATION_1_2)
                .addCallback(object : Callback() {
                    override fun onCreate(database: SupportSQLiteDatabase) {
                        super.onCreate(database)
                        CoroutineScope(Dispatchers.IO).launch {
                            seedInitialData(db)
                        }
                    }
                })
                .build()
            return db
        }

        suspend fun seedInitialData(db: MeshDatabase) {
            if (db.meshSettingsDao().getSettingsOnce() == null) {
                db.meshSettingsDao().upsert(MeshSettingsEntity())
            }
            if (db.localProfileDao().getProfileOnce() != null) return

            db.localProfileDao().upsertProfile(
                LocalProfileEntity(
                    id = 1,
                    displayName = "Clara Lindqvist",
                    deviceId = "7F3A 91C2 E04B 58D6",
                    onboardingCompleted = false
                )
            )

            val peers = listOf(
                MeshPeerEntity(
                    id = "7F3A·9C12",
                    name = "Elena Rostova",
                    initials = "ER",
                    hops = 1,
                    isChannel = false,
                    rssiDbm = -58,
                    signalBars = 4,
                    connectionState = "CONNECTED",
                    keyFingerprint = "A49E·81C0·2F11·901B",
                    isVerified = true,
                    unreadCount = 2,
                    lastMessageText = "Water cache at Mile 14 is full. Heading down the switchbacks now.",
                    lastMessageTime = "14:22",
                    lastSortOrder = 5000L,
                    radarXRatio = 136f / 320f,
                    radarYRatio = 54f / 160f
                ),
                MeshPeerEntity(
                    id = "MV01·4B88",
                    name = "Marcus Vance",
                    initials = "MV",
                    hops = 1,
                    isChannel = false,
                    rssiDbm = -62,
                    signalBars = 4,
                    connectionState = "CONNECTED",
                    keyFingerprint = "C812·4D09·7E34·11A0",
                    isVerified = true,
                    unreadCount = 0,
                    lastMessageText = "Copy that, keeping BLE relay active on channel 4.",
                    lastMessageTime = "11:04",
                    lastSortOrder = 2000L,
                    radarXRatio = 196f / 320f,
                    radarYRatio = 58f / 160f
                ),
                MeshPeerEntity(
                    id = "NO82·1A40",
                    name = "Nadia Okafor",
                    initials = "NO",
                    hops = 1,
                    isChannel = false,
                    rssiDbm = -68,
                    signalBars = 3,
                    connectionState = "REQUESTING",
                    keyFingerprint = "5B27·F901·88C3·44E9",
                    isVerified = false,
                    unreadCount = 0,
                    lastMessageText = "",
                    lastMessageTime = "",
                    lastSortOrder = 0L,
                    radarXRatio = 122f / 320f,
                    radarYRatio = 98f / 160f
                ),
                MeshPeerEntity(
                    id = "BR10·00F4",
                    name = "Basecamp Relay",
                    initials = "BR",
                    hops = 1,
                    isChannel = true,
                    rssiDbm = -71,
                    signalBars = 3,
                    connectionState = "DISCOVERED",
                    keyFingerprint = "1A90·4F22·0E6B·7712",
                    isVerified = true,
                    unreadCount = 1,
                    lastMessageText = "Generator fuel check complete. Radio watch shifts at 18:00.",
                    lastMessageTime = "13:48",
                    lastSortOrder = 4000L,
                    radarXRatio = 204f / 320f,
                    radarYRatio = 108f / 160f,
                    groupKeyEpoch = 1
                ),
                MeshPeerEntity(
                    id = "ST44·8D29",
                    name = "Sora Takahashi",
                    initials = "ST",
                    hops = 2,
                    isChannel = false,
                    rssiDbm = -78,
                    signalBars = 2,
                    connectionState = "CONNECTED",
                    keyFingerprint = "9E3F·22A7·61D8·5531",
                    isVerified = true,
                    unreadCount = 0,
                    lastMessageText = "Relayed via Elena: fog rolling in on the north ridge, visibility 40m.",
                    lastMessageTime = "12:15",
                    lastSortOrder = 3000L,
                    radarXRatio = 94f / 320f,
                    radarYRatio = 50f / 160f
                ),
                MeshPeerEntity(
                    id = "TK77·3C19",
                    name = "Tomasz Kowalski",
                    initials = "TK",
                    hops = 2,
                    isChannel = false,
                    rssiDbm = -84,
                    signalBars = 1,
                    connectionState = "DISCOVERED",
                    keyFingerprint = "D410·77B5·39A2·08FE",
                    isVerified = false,
                    unreadCount = 0,
                    lastMessageText = "Reached the lower meadow. Battery at 62%.",
                    lastMessageTime = "09:30",
                    lastSortOrder = 1000L,
                    radarXRatio = 228f / 320f,
                    radarYRatio = 64f / 160f
                )
            )
            db.meshPeerDao().insertPeers(peers)

            db.groupMemberDao().upsertMembers(
                listOf(
                    GroupMemberEntity("BR10·00F4", "7F3A·9C12", "Elena Rostova", 1000L),
                    GroupMemberEntity("BR10·00F4", "MV01·4B88", "Marcus Vance", 1000L),
                    GroupMemberEntity("BR10·00F4", "ST44·8D29", "Sora Takahashi", 1000L)
                )
            )

            val initialMessages = listOf(
                ChatMessageEntity(
                    peerId = "7F3A·9C12",
                    body = "Reached the east fork. Trail markers are clear past the creek.",
                    timestampLabel = "14:10",
                    isOutgoing = false,
                    hopInfo = "1 HOP",
                    createdAtMillis = 1000L,
                    deliveryStatus = "DELIVERED"
                ),
                ChatMessageEntity(
                    peerId = "7F3A·9C12",
                    body = "Copy. Did you spot Sora's relay on the ridge?",
                    timestampLabel = "14:12",
                    isOutgoing = true,
                    hopInfo = "DELIVERED",
                    createdAtMillis = 2000L,
                    deliveryStatus = "DELIVERED"
                ),
                ChatMessageEntity(
                    peerId = "7F3A·9C12",
                    body = "Yes, my phone is relaying her packets now. Signal is steady.",
                    timestampLabel = "14:18",
                    isOutgoing = false,
                    hopInfo = "1 HOP",
                    createdAtMillis = 3000L,
                    deliveryStatus = "DELIVERED"
                ),
                ChatMessageEntity(
                    peerId = "7F3A·9C12",
                    body = "Water cache at Mile 14 is full. Heading down the switchbacks now.",
                    timestampLabel = "14:22",
                    isOutgoing = false,
                    hopInfo = "1 HOP · BLE+WIFI",
                    createdAtMillis = 4000L,
                    deliveryStatus = "DELIVERED"
                ),
                ChatMessageEntity(
                    peerId = "BR10·00F4",
                    senderLabel = "Marcus Vance",
                    body = "Morning mesh check-in complete across 6 active nodes.",
                    timestampLabel = "13:15",
                    isOutgoing = false,
                    hopInfo = "1 HOP · GROUP EPOCH 1",
                    createdAtMillis = 1100L,
                    deliveryStatus = "DELIVERED"
                ),
                ChatMessageEntity(
                    peerId = "BR10·00F4",
                    senderLabel = "Elena Rostova",
                    body = "Generator fuel check complete. Radio watch shifts at 18:00.",
                    timestampLabel = "13:48",
                    isOutgoing = false,
                    hopInfo = "1 HOP · GROUP EPOCH 1",
                    createdAtMillis = 2100L,
                    deliveryStatus = "DELIVERED"
                ),
                ChatMessageEntity(
                    peerId = "ST44·8D29",
                    body = "Relayed via Elena: fog rolling in on the north ridge, visibility 40m.",
                    timestampLabel = "12:15",
                    isOutgoing = false,
                    hopInfo = "2 HOPS · VIA ELENA",
                    createdAtMillis = 1200L,
                    deliveryStatus = "DELIVERED"
                ),
                ChatMessageEntity(
                    peerId = "MV01·4B88",
                    body = "Setting up Wi-Fi Aware relay on channel 4 near the saddle.",
                    timestampLabel = "10:58",
                    isOutgoing = true,
                    hopInfo = "DELIVERED",
                    createdAtMillis = 1300L,
                    deliveryStatus = "DELIVERED"
                ),
                ChatMessageEntity(
                    peerId = "MV01·4B88",
                    body = "Copy that, keeping BLE relay active on channel 4.",
                    timestampLabel = "11:04",
                    isOutgoing = false,
                    hopInfo = "1 HOP",
                    createdAtMillis = 2300L,
                    deliveryStatus = "DELIVERED"
                ),
                ChatMessageEntity(
                    peerId = "TK77·3C19",
                    body = "Reached the lower meadow. Battery at 62%.",
                    timestampLabel = "09:30",
                    isOutgoing = false,
                    hopInfo = "2 HOPS",
                    createdAtMillis = 1400L,
                    deliveryStatus = "DELIVERED"
                )
            )
            db.chatMessageDao().insertMessages(initialMessages)

            val alerts = listOf(
                SosAlertEntity(
                    packetId = "1A90·4F22",
                    title = "All clear — Basecamp Relay",
                    note = "Trail crew back at main camp.",
                    timeLabel = "11:40",
                    metaLine = "1 HOP · RESOLVED · ID 1A90·4F22",
                    isOwnBroadcast = false,
                    isResolved = true,
                    createdAtMillis = 2000L
                ),
                SosAlertEntity(
                    packetId = "9C04·3A71",
                    title = "Weather advisory — Ridge Group",
                    note = "High winds above 2,400m.",
                    timeLabel = "08:15",
                    metaLine = "3 HOPS · RELAYED VIA MARCUS · ID 9C04·3A71",
                    isOwnBroadcast = false,
                    isResolved = false,
                    createdAtMillis = 1000L
                )
            )
            db.sosAlertDao().insertAlerts(alerts)
        }
    }
}
