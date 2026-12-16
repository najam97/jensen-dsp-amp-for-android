package com.bigrzz.xdadsp.dsp

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class HueWheelMathTest {
    @Test
    fun hueWheelMapsCardinalDirections() {
        assertEquals(0, HueWheelMath.hueAt(50f, 0f, 50f, 50f))
        assertEquals(90, HueWheelMath.hueAt(100f, 50f, 50f, 50f))
        assertEquals(180, HueWheelMath.hueAt(50f, 100f, 50f, 50f))
        assertEquals(270, HueWheelMath.hueAt(0f, 50f, 50f, 50f))
    }

    @Test
    fun hueWheelAlwaysWrapsIntoTheSupportedRange() {
        for (x in 0..100 step 10) {
            for (y in 0..100 step 10) {
                val hue = HueWheelMath.hueAt(x.toFloat(), y.toFloat(), 50f, 50f)
                assertTrue(hue in 0..359)
            }
        }
    }

    @Test
    fun hueWheelCenterRetainsTheCurrentSelection() {
        assertEquals(214, HueWheelMath.hueAt(50f, 50f, 50f, 50f, 12f, 214))
    }
}
