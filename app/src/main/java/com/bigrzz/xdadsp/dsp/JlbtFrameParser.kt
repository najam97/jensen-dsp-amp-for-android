package com.bigrzz.xdadsp.dsp

data class JlbtFrame(
    val sequence: Long,
    val payload: ByteArray,
) {
    val opcode: Int?
        get() = payload.firstOrNull()?.toInt()?.and(0xFF)

    val payloadHex: String
        get() = DspProtocol.hex(payload)

    fun describe(): String =
        "seq=$sequence opcode=${opcode?.let { "0x%02X".format(it) } ?: "none"} payload=$payloadHex"
}

object JlbtFrameParser {
    private val signature = byteArrayOf(0x4A, 0x4C, 0x42, 0x54)
    private const val HEADER_SIZE = 15

    fun parseFrames(bytes: ByteArray): List<JlbtFrame>? {
        if (bytes.isEmpty()) return null

        val frames = mutableListOf<JlbtFrame>()
        var offset = 0
        while (offset < bytes.size) {
            if (bytes.size - offset < HEADER_SIZE) return null
            if (signature.indices.any { bytes[offset + it] != signature[it] }) return null
            if ((bytes[offset + 13].toInt() and 0xFF) != 1) return null

            var sequence = 0L
            for (index in 4..7) {
                sequence = (sequence shl 8) or (bytes[offset + index].toLong() and 0xFF)
            }
            val payloadSize = bytes[offset + 14].toInt() and 0xFF
            val frameSize = HEADER_SIZE + payloadSize
            if (bytes.size - offset < frameSize) return null

            frames += JlbtFrame(
                sequence = sequence,
                payload = bytes.copyOfRange(offset + HEADER_SIZE, offset + frameSize),
            )
            offset += frameSize
        }
        return frames
    }
}
