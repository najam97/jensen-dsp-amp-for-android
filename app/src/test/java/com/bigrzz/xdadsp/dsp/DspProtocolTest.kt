package com.bigrzz.xdadsp.dsp

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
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
            "4A4C425400000001000000000001088314141414140000",
            DspProtocol.hex(DspProtocol.master(20, false, 4)),
        )
    }

    @Test
    fun masterPacketClampsVolumeToOemZeroThroughTwentyRange() {
        DspProtocol.resetSequence()
        assertEquals(
            "4A4C425400000001000000000001088314141400000000",
            DspProtocol.hex(DspProtocol.master(40, false, 2)),
        )
        DspProtocol.resetSequence()
        assertEquals(
            "4A4C425400000001000000000001088300000000000000",
            DspProtocol.hex(DspProtocol.master(-1, false, 2)),
        )
    }

    @Test
    fun pairOutputLevelsWriteTheSameOemStepToBothChannelsWithoutChangingMaster() {
        val profile = AmpProfiles.byId("XDA94RB")
        val settings = AppSettings(
            master = 24,
            groups = listOf(
                GroupSettings("front", outputLevel = 6),
                GroupSettings("rear", outputLevel = 4),
            ),
        ).forProfile(profile)

        val levels = requireNotNull(DspProtocol.outputLevels(settings, profile))
        assertEquals(listOf(6, 6, 4, 4), levels)

        val expected = "4A4C425400000001000000000001088314060604040000"
        DspProtocol.resetSequence()
        assertEquals(expected, DspProtocol.hex(requireNotNull(DspProtocol.outputLevelsFrame(settings, profile))))
        DspProtocol.resetSequence()
        assertNull(DspProtocol.outputLevelsFrame(settings.copy(groups = settings.groups.map {
            if (it.id == "rear") it.copy(outputLevel = null) else it
        }), profile))
        assertEquals(
            "4A4C425400000001000000000001088314141414140000",
            DspProtocol.hex(DspProtocol.applySettings(settings, profile).first()),
        )
        assertTrue(HardwareCapabilities.hasPairOutputLevelCommand)
    }

    @Test
    fun allOutputLevelsAreClampedAndIncludeSingleChannelOutputs() {
        val profile = AmpProfiles.byId("XDA95RB")
        val settings = AppSettings(
            modelId = "XDA95RB",
            master = 24,
            groups = listOf(
                GroupSettings("front", outputLevel = 12),
                GroupSettings("rear", outputLevel = -1),
                GroupSettings("sub", outputLevel = 8),
            ),
        ).forProfile(profile)

        DspProtocol.resetSequence()
        assertEquals(
            "4A4C4254000000010000000000010883140A0A00000800",
            DspProtocol.hex(requireNotNull(DspProtocol.outputLevelsFrame(settings, profile))),
        )
    }

    @Test
    fun outputVectorIsUnavailableUntilEveryChannelHasAnExplicitLevel() {
        val profile = AmpProfiles.byId("XDA95RB")
        val settings = AppSettings(
            groups = listOf(
                GroupSettings("front", outputLevel = 6),
                GroupSettings("rear", outputLevel = 4),
                GroupSettings("sub"),
            ),
        ).forProfile(profile)

        assertNull(DspProtocol.outputLevels(settings, profile))
        assertNull(DspProtocol.outputLevelsFrame(settings, profile))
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
    fun crossoverTransitionsEncodeHpfLpfAndFullRangeWithoutBassBoostWrites() {
        val profile = AmpProfiles.byId("XDA94RB")
        val hpf = GroupSettings("front", mode = "hpf", frequency = 80, slope = 12)
        val lpf = hpf.copy(mode = "lpf", frequency = 120, slope = 18)
        val full = lpf.copy(mode = "full", frequency = 280)

        assertEquals(
            listOf("8C01", "8B020050"),
            DspProtocol.crossover(hpf, profile).map { DspProtocol.hex(it.copyOfRange(15, it.size)) },
        )
        assertEquals(
            listOf("8C01", "8B040078"),
            DspProtocol.crossover(lpf, profile).map { DspProtocol.hex(it.copyOfRange(15, it.size)) },
        )
        assertEquals(
            listOf("8C01", "8B000014"),
            DspProtocol.crossover(full, profile).map { DspProtocol.hex(it.copyOfRange(15, it.size)) },
        )
    }

    @Test
    fun crossoverRejectsUnsupportedModeOrSlopeInsteadOfSilentlySelectingFullRange() {
        val profile = AmpProfiles.byId("XDA94RB")
        assertThrows(IllegalArgumentException::class.java) {
            DspProtocol.crossover(GroupSettings("front", mode = "invalid"), profile)
        }
        assertThrows(IllegalArgumentException::class.java) {
            DspProtocol.crossover(GroupSettings("front", mode = "hpf", slope = 9), profile)
        }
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
