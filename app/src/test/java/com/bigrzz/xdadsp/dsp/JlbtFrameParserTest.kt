package com.bigrzz.xdadsp.dsp

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class JlbtFrameParserTest {
    @Test
    fun parsesSequenceOpcodeAndPayloadFromFrame() {
        DspProtocol.resetSequence()
        val frames = JlbtFrameParser.parseFrames(
            DspProtocol.frame(intArrayOf(0x83, 0x28)),
        )

        requireNotNull(frames)
        assertEquals(1, frames.size)
        assertEquals(1L, frames.single().sequence)
        assertEquals(0x83, frames.single().opcode)
        assertEquals("8328", frames.single().payloadHex)
    }

    @Test
    fun parsesConcatenatedFrames() {
        DspProtocol.resetSequence()
        val bytes = DspProtocol.hello().reduce(ByteArray::plus)

        val frames = requireNotNull(JlbtFrameParser.parseFrames(bytes))

        assertEquals(listOf(1L, 2L, 3L), frames.map { it.sequence })
        assertEquals(listOf(0x80, 0x90, 0x85), frames.map { it.opcode })
    }

    @Test
    fun rejectsMalformedAndIncompleteData() {
        val valid = DspProtocol.frame(intArrayOf(0x80))
        val incomplete = valid.copyOf(valid.lastIndex)
        val malformed = valid.copyOf().also { it[0] = 0x00 }

        assertNull(JlbtFrameParser.parseFrames(incomplete))
        assertNull(JlbtFrameParser.parseFrames(malformed))
        assertNull(JlbtFrameParser.parseFrames(byteArrayOf()))
    }
}
