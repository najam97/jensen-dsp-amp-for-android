package com.bigrzz.xdadsp.dsp

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class EqResponseTest {
    @Test
    fun responsePointsMatchTheFiveBandsSentForTheSelectedOutputType() {
        val gains = listOf(6, 5, 3, 1, 0, -1, 0, 0, -1, -2)

        assertEquals(
            DspProtocol.hardwareEqFrequencies.toList().zip(
                DspProtocol.sampleEq(gains, DspProtocol.hardwareEqFrequencies),
            ) { frequency, gain -> EqResponsePoint(frequency, gain) },
            EqResponse.points(gains, isSub = false),
        )
        assertEquals(
            DspProtocol.subEqFrequencies.toList().zip(
                DspProtocol.sampleEq(gains, DspProtocol.subEqFrequencies),
            ) { frequency, gain -> EqResponsePoint(frequency, gain) },
            EqResponse.points(gains, isSub = true),
        )
    }

    @Test
    fun cutoffMarkerTracksOnlyEnabledAndEncodedCrossoverSettings() {
        assertNull(EqResponse.cutoffFrequency(GroupSettings("front", mode = "full", frequency = 280)))
        assertEquals(80, EqResponse.cutoffFrequency(GroupSettings("front", mode = "hpf", frequency = 80)))
        assertEquals(120, EqResponse.cutoffFrequency(GroupSettings("front", mode = "lpf", frequency = 120)))
        assertEquals(20, EqResponse.cutoffFrequency(GroupSettings("front", mode = "hpf", frequency = 0)))
    }
}
