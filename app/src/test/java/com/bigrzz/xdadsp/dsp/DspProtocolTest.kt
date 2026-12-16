package com.bigrzz.xdadsp.dsp

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class DspProtocolTest {
    @Test
    fun versionQueryMatchesTheExistingJlbtGoldenFrame() {
        DspProtocol.resetSequence()
        assertEquals(
            "4A4C4254000000010000000000010180",
            DspProtocol.hex(DspProtocol.hello().first()),
        )
    }

    @Test
    fun masterPacketUsesTheExistingEightBytePayloadAndFourOutputValues() {
        DspProtocol.resetSequence()
        assertEquals(
            "4A4C425400000001000000000001088318181818180000",
            DspProtocol.hex(DspProtocol.master(24, false, 4)),
        )
    }

    @Test
    fun fiveBandEqPacketMatchesTheExistingEncoderGoldenCase() {
        DspProtocol.resetSequence()
        val packet = DspProtocol.frame(
            DspProtocol.packEqGains(
                DspProtocol.hardwareEqFrequencies,
                listOf(3, -2, 0, 4, -1),
                2,
            ),
        )
        assertEquals(
            "4A4C4254000000010000000000010F8801A0183F90F003E8041964812EE0",
            DspProtocol.hex(packet),
        )
    }

    @Test
    fun tenBandEqSamplesOntoTheExistingFiveHardwareCenters() {
        assertEquals(
            listOf(5, 1, -1, -1, -2),
            DspProtocol.sampleEq(listOf(6, 5, 3, 1, 0, -1, 0, 0, -1, -2), DspProtocol.hardwareEqFrequencies),
        )
    }

    @Test
    fun rgbPacketUsesTheExistingCommandAndColorEncoding() {
        DspProtocol.resetSequence()
        val settings = RgbSettings("solid", 0, 100, 100)
        assertEquals(
            "4A4C425400000001000000000001058901FF0000",
            DspProtocol.hex(DspProtocol.rgb(settings)),
        )
        val encoded = DspProtocol.rgb(settings)
        assertEquals(
            DspProtocol.rgbComponents(settings),
            Triple(
                encoded[17].toInt() and 0xFF,
                encoded[18].toInt() and 0xFF,
                encoded[19].toInt() and 0xFF,
            ),
        )
    }

    @Test
    fun xda94FrontAndRearCrossoverPacketsSelectDistinctChannelPairs() {
        val profile = AmpProfiles.byId("XDA94RB")
        DspProtocol.resetSequence()
        val front = DspProtocol.group(GroupSettings("front", "hpf", 80, 12), profile)
        val rear = DspProtocol.group(GroupSettings("rear", "lpf", 120, 18), profile)
        assertEquals("8C01", DspProtocol.hex(front[0].copyOfRange(15, 17)))
        assertEquals("8C03", DspProtocol.hex(rear[0].copyOfRange(15, 17)))
        assertEquals("8B020050", DspProtocol.hex(front[1].copyOfRange(15, 19)))
        assertEquals("8B040078", DspProtocol.hex(rear[1].copyOfRange(15, 19)))
    }

    @Test
    fun xdaCrossoverSyncDoesNotEncodeInputGain() {
        val profile = AmpProfiles.byId("XDA94RB")
        DspProtocol.resetSequence()
        val packets = DspProtocol.group(GroupSettings("front", "hpf", 80, 12), profile)

        assertEquals(
            listOf("8C01", "8B020050", "880400"),
            packets.map { DspProtocol.hex(it.copyOfRange(15, it.size)) },
        )
        assertFalse(HardwareCapabilities.hasIndependentAmplifierGain)
    }

    @Test
    fun crossoverEncoderRejectsGroupsAbsentFromTheSelectedProfile() {
        assertThrows(IllegalArgumentException::class.java) {
            DspProtocol.group(GroupSettings("sub"), AmpProfiles.byId("XDA94RB"))
        }
    }

    @Test
    fun bassBoostEncoderSendsOnlyTheVerifiedOnOffCommand() {
        val profile = AmpProfiles.byId("XDA94RB")
        DspProtocol.resetSequence()
        val off = DspProtocol.group(GroupSettings("front", bassBoost = false), profile)
        assertEquals("4A4C42540000000300000000000103880400", DspProtocol.hex(off.last()))

        DspProtocol.resetSequence()
        val on = DspProtocol.group(GroupSettings("front", bassBoost = true), profile)
        assertEquals("4A4C42540000000300000000000103880401", DspProtocol.hex(on.last()))
        assertTrue(HardwareCapabilities.hasBassBoostToggle)
        assertFalse(HardwareCapabilities.hasBassBoostLevelTransfer)
    }

    @Test
    fun unverifiedFeaturesAreExplicitlyUnsupportedByTheHardwareEncoder() {
        assertFalse(HardwareCapabilities.hasIndependentAmplifierGain)
        assertFalse(HardwareCapabilities.hasIndependentChannelEqTransfer)
        assertFalse(HardwareCapabilities.hasParametricEqTransfer)
        assertFalse(HardwareCapabilities.hasBassBoostLevelTransfer)
        assertFalse(HardwareCapabilities.hasRemoteBassLevelTransfer)
        assertFalse(HardwareCapabilities.hasRgbSpeedTransfer)
        assertFalse(HardwareCapabilities.hasProtocolReadback)
    }
}
