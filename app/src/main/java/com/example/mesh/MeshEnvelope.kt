package com.example.mesh

import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.DataInputStream
import java.io.DataOutputStream
import java.nio.charset.StandardCharsets

enum class EnvelopeType(val code: Byte) {
    DIRECT(1),
    GROUP(2),
    SOS(3),
    ACK(4),
    SUMMARY(5),
    REQUEST(6),
    FILE_META(7),
    KEY_EXCHANGE(8);

    companion object {
        fun fromCode(code: Byte): EnvelopeType? = entries.firstOrNull { it.code == code }
    }
}

/**
 * Compact binary mesh protocol frame.
 *
 * [ttl] and [hopCount] are excluded from [signableBytes] so intermediate relays
 * can verify the origin signature before incrementing hop count and forwarding.
 */
data class MeshEnvelope(
    val version: Byte = PROTOCOL_VERSION,
    val msgId: String,
    val type: EnvelopeType,
    val senderId: String,
    val targetId: String,
    val ttl: Int,
    val hopCount: Int,
    val createdAtMillis: Long,
    val payload: ByteArray,
    val signature: ByteArray = ByteArray(0)
) {
    val isSos: Boolean get() = type == EnvelopeType.SOS

    fun signableBytes(): ByteArray {
        val baos = ByteArrayOutputStream()
        DataOutputStream(baos).use { out ->
            out.writeByte(version.toInt())
            writeUtf8(out, msgId)
            out.writeByte(type.code.toInt())
            writeUtf8(out, senderId)
            writeUtf8(out, targetId)
            out.writeLong(createdAtMillis)
            out.writeInt(payload.size)
            out.write(payload)
        }
        return baos.toByteArray()
    }

    fun encode(): ByteArray {
        val baos = ByteArrayOutputStream()
        DataOutputStream(baos).use { out ->
            out.writeInt(MAGIC_HEADER)
            out.writeByte(version.toInt())
            writeUtf8(out, msgId)
            out.writeByte(type.code.toInt())
            writeUtf8(out, senderId)
            writeUtf8(out, targetId)
            out.writeInt(ttl)
            out.writeInt(hopCount)
            out.writeLong(createdAtMillis)
            out.writeInt(payload.size)
            out.write(payload)
            out.writeInt(signature.size)
            out.write(signature)
        }
        return baos.toByteArray()
    }

    fun advanceHop(): MeshEnvelope = copy(
        ttl = (ttl - 1).coerceAtLeast(0),
        hopCount = hopCount + 1
    )

    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is MeshEnvelope) return false
        return version == other.version &&
            msgId == other.msgId &&
            type == other.type &&
            senderId == other.senderId &&
            targetId == other.targetId &&
            ttl == other.ttl &&
            hopCount == other.hopCount &&
            createdAtMillis == other.createdAtMillis &&
            payload.contentEquals(other.payload) &&
            signature.contentEquals(other.signature)
    }

    override fun hashCode(): Int {
        var result = msgId.hashCode()
        result = 31 * result + type.hashCode()
        result = 31 * result + senderId.hashCode()
        result = 31 * result + targetId.hashCode()
        result = 31 * result + payload.contentHashCode()
        return result
    }

    companion object {
        const val PROTOCOL_VERSION: Byte = 1
        const val MAGIC_HEADER: Int = 0x4D455348 // "MESH"
        const val MAX_FRAME_BYTES: Int = 512 * 1024
        const val DEFAULT_TTL: Int = 6
        const val SOS_TTL: Int = 10

        fun decode(raw: ByteArray): MeshEnvelope? {
            if (raw.isEmpty() || raw.size > MAX_FRAME_BYTES) return null
            return runCatching {
                DataInputStream(ByteArrayInputStream(raw)).use { input ->
                    val magic = input.readInt()
                    if (magic != MAGIC_HEADER) return null
                    val version = input.readByte()
                    if (version != PROTOCOL_VERSION) return null
                    val msgId = readUtf8(input)
                    val type = EnvelopeType.fromCode(input.readByte()) ?: return null
                    val senderId = readUtf8(input)
                    val targetId = readUtf8(input)
                    val ttl = input.readInt()
                    val hopCount = input.readInt()
                    val createdAt = input.readLong()
                    val payloadLen = input.readInt()
                    if (payloadLen < 0 || payloadLen > MAX_FRAME_BYTES) return null
                    val payload = ByteArray(payloadLen)
                    input.readFully(payload)
                    val sigLen = input.readInt()
                    if (sigLen < 0 || sigLen > 4096) return null
                    val signature = ByteArray(sigLen)
                    input.readFully(signature)

                    MeshEnvelope(
                        version = version,
                        msgId = msgId,
                        type = type,
                        senderId = senderId,
                        targetId = targetId,
                        ttl = ttl,
                        hopCount = hopCount,
                        createdAtMillis = createdAt,
                        payload = payload,
                        signature = signature
                    )
                }
            }.getOrNull()
        }

        private fun writeUtf8(out: DataOutputStream, value: String) {
            val bytes = value.toByteArray(StandardCharsets.UTF_8)
            out.writeShort(bytes.size)
            out.write(bytes)
        }

        private fun readUtf8(input: DataInputStream): String {
            val len = input.readUnsignedShort()
            if (len > 16384) throw IllegalArgumentException("String field exceeds limit")
            val bytes = ByteArray(len)
            input.readFully(bytes)
            return String(bytes, StandardCharsets.UTF_8)
        }
    }
}
