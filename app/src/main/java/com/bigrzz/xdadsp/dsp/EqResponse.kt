package com.bigrzz.xdadsp.dsp

data class EqResponsePoint(
    val frequencyHz: Int,
    val gainDb: Int,
)

object EqResponse {
    fun points(eqGains: List<Int>, isSub: Boolean): List<EqResponsePoint> {
        val frequencies = if (isSub) DspProtocol.subEqFrequencies else DspProtocol.hardwareEqFrequencies
        return frequencies.zip(DspProtocol.sampleEq(eqGains, frequencies)) { frequency, gain ->
            EqResponsePoint(frequency, gain)
        }
    }

    fun cutoffFrequency(group: GroupSettings): Int? = when (group.mode) {
        "full" -> null
        "hpf", "lpf" -> group.frequency.coerceIn(20, 20000)
        else -> throw IllegalArgumentException("Unsupported crossover mode: ${group.mode}.")
    }
}
