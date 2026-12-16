package com.bigrzz.xdadsp.dsp

import kotlin.math.atan2
import kotlin.math.hypot
import kotlin.math.roundToInt

object HueWheelMath {
    fun hueAt(
        x: Float,
        y: Float,
        centerX: Float,
        centerY: Float,
        innerRadius: Float = 0f,
        fallbackHue: Int = 0,
    ): Int {
        val dx = x - centerX
        val dy = y - centerY
        if (hypot(dx, dy) < innerRadius) return fallbackHue.coerceIn(0, 359)
        val angle = Math.toDegrees(atan2(dy.toDouble(), dx.toDouble())) + 90.0
        return (((angle % 360.0) + 360.0) % 360.0).roundToInt() % 360
    }
}
