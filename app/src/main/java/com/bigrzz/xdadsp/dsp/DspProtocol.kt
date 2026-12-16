package com.bigrzz.xdadsp.dsp

import kotlin.math.abs
import kotlin.math.ln
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

object DspProtocol {
    private const val OP_VERSION = 0x80
    private const val OP_VOLUME = 0x83
    private const val OP_EQ = 0x88
    private const val OP_RGB = 0x89
    private const val OP_FILTER = 0x8B
    private const val OP_CHANNEL = 0x8C
    private const val OP_FIRMWARE = 0x90
    private const val OP_MODE_COUNT = 0x85
    private const val EQ_SET_GAIN = 1
    private const val EQ_BASS_BOOST = 4
    private const val PRESET_CUSTOM = 32

    val graphicFrequencies = intArrayOf(31, 62, 125, 250, 500, 1000, 2000, 4000, 8000, 16000)
    val hardwareEqFrequencies = intArrayOf(63, 240, 1000, 6500, 12000)
    val subEqFrequencies = intArrayOf(45, 63, 100, 200, 320)

    private val presetMasks = mapOf(
        "pop" to 1,
        "rock" to 2,
        "vocal" to 4,
        "jazz" to 8,
        "classic" to 16,
    )

    private var sequence = 1L

    @Synchronized
    fun resetSequence() {
        sequence = 1L
    }

    @Synchronized
    fun frame(payload: IntArray): ByteArray {
        require(payload.size <= 255) { "JLBT payload must fit in one byte of length." }
        val result = ByteArray(15 + payload.size)
        result[0] = 0x4A
        result[1] = 0x4C
        result[2] = 0x42
        result[3] = 0x54
        val seq = sequence++
        result[4] = (seq ushr 24).toByte()
        result[5] = (seq ushr 16).toByte()
        result[6] = (seq ushr 8).toByte()
        result[7] = seq.toByte()
        result[13] = 1
        result[14] = payload.size.toByte()
        payload.forEachIndexed { index, value -> result[15 + index] = value.toByte() }
        return result
    }

    fun hello(): List<ByteArray> = listOf(
        frame(intArrayOf(OP_VERSION)),
        frame(intArrayOf(OP_FIRMWARE)),
        frame(intArrayOf(OP_MODE_COUNT)),
    )

    fun master(value: Int, muted: Boolean, channels: Int): ByteArray =
        master(value, muted, channels, null)

    private fun master(
        value: Int,
        muted: Boolean,
        channels: Int,
        outputLevels: List<Int>?,
    ): ByteArray {
        val packed = (value.coerceIn(0, MASTER_VOLUME_MAX) and 0x7F) or (if (muted) 0x80 else 0)
        val payload = IntArray(8)
        payload[0] = OP_VOLUME
        payload[1] = packed
        val outputCount = min(channels, payload.size - 2)
        require(outputLevels == null || outputLevels.size == outputCount) {
            "The output-level vector must include every encoded channel."
        }
        for (index in 0 until outputCount) {
            val output = outputLevels?.get(index)?.coerceIn(0, 10) ?: value.coerceIn(0, MASTER_VOLUME_MAX)
            payload[index + 2] = (output and 0x7F) or (if (muted) 0x80 else 0)
        }
        return frame(payload)
    }

    fun outputLevels(settings: AppSettings, profile: AmpProfile): List<Int>? {
        val levelsByChannel = MutableList<Int?>(profile.channelCount) { null }
        profile.groups.forEach { channelGroup ->
            val level = settings.group(channelGroup.id)?.outputLevel ?: return@forEach
            channelGroup.outputChannels.forEach { channel ->
                val index = channel - 1
                if (index !in levelsByChannel.indices || levelsByChannel[index] != null) return null
                levelsByChannel[index] = level.coerceIn(0, 10)
            }
        }
        if (levelsByChannel.any { it == null }) return null
        return levelsByChannel.map { it ?: return null }
    }

    fun outputLevelsFrame(settings: AppSettings, profile: AmpProfile): ByteArray? {
        val levels = outputLevels(settings, profile) ?: return null
        return master(settings.master, settings.muted, profile.channelCount, levels)
    }

    fun graphic(eqGains: List<Int>, presetId: String, profile: AmpProfile): List<ByteArray> {
        val frames = mutableListOf<ByteArray>()
        presetMasks[presetId]?.let { frames.add(0, frame(intArrayOf(OP_EQ, 0, it))) }
        val speakerGains = sampleEq(eqGains, hardwareEqFrequencies)
        frames += frame(packEqGains(hardwareEqFrequencies, speakerGains, profile.channelCount))
        if (profile.groups.any { it.isSub }) {
            frames += frame(intArrayOf(OP_CHANNEL, 5))
            frames += frame(
                packEqGains(
                    subEqFrequencies,
                    sampleEq(eqGains, subEqFrequencies),
                    profile.channelCount,
                ),
            )
        }
        return frames
    }

    fun group(group: GroupSettings, profile: AmpProfile): List<ByteArray> {
        val channel = profile.group(group.id)?.protocolChannel
            ?: throw IllegalArgumentException("Group ${group.id} is not present in ${profile.id}.")
        val filterType = filterType(group.mode, group.slope)
        val frequency = if (filterType == 0) 20 else group.frequency.coerceIn(20, 20000)
        return listOf(
            frame(intArrayOf(OP_CHANNEL, channel)),
            frame(intArrayOf(OP_FILTER, filterType, (frequency ushr 8) and 0xFF, frequency and 0xFF)),
            frame(intArrayOf(OP_EQ, EQ_BASS_BOOST, if (group.bassBoost) 1 else 0)),
        )
    }

    fun crossover(group: GroupSettings, profile: AmpProfile): List<ByteArray> {
        val channel = profile.group(group.id)?.protocolChannel
            ?: throw IllegalArgumentException("Group ${group.id} is not present in ${profile.id}.")
        val filterType = filterType(group.mode, group.slope)
        val frequency = if (filterType == 0) 20 else group.frequency.coerceIn(20, 20000)
        return listOf(
            frame(intArrayOf(OP_CHANNEL, channel)),
            frame(intArrayOf(OP_FILTER, filterType, (frequency ushr 8) and 0xFF, frequency and 0xFF)),
        )
    }

    fun bassBoost(group: GroupSettings, profile: AmpProfile): List<ByteArray> {
        val channel = profile.group(group.id)?.protocolChannel
            ?: throw IllegalArgumentException("Group ${group.id} is not present in ${profile.id}.")
        return listOf(
            frame(intArrayOf(OP_CHANNEL, channel)),
            frame(intArrayOf(OP_EQ, EQ_BASS_BOOST, if (group.bassBoost) 1 else 0)),
        )
    }

    fun crossovers(settings: AppSettings, profile: AmpProfile): List<ByteArray> =
        profile.groups.flatMap { profileGroup ->
            group(
                settings.group(profileGroup.id)
                    ?: throw IllegalArgumentException("Settings are missing ${profileGroup.id}."),
                profile,
            )
        }

    fun rgb(rgb: RgbSettings): ByteArray {
        val mode = rgb.mode
        var flags = if (mode == "off") 0 else 1
        if (mode == "cycle") flags = flags or 4
        if (mode == "breathe") flags = flags or 128
        val (red, green, blue) = rgbComponents(rgb)
        return frame(
            intArrayOf(
                OP_RGB,
                flags,
                red,
                green,
                blue,
            ),
        )
    }

    fun rgbComponents(rgb: RgbSettings): Triple<Int, Int, Int> {
        val (red, green, blue) = hslToRgb(rgb.hue, rgb.saturation)
        val brightness = rgb.brightness.coerceIn(0, 100) / 100.0
        return Triple(
            (red * brightness).roundToInt(),
            (green * brightness).roundToInt(),
            (blue * brightness).roundToInt(),
        )
    }

    fun applySettings(settings: AppSettings, profile: AmpProfile): List<ByteArray> =
        buildList {
            add(master(settings.master, settings.muted, profile.channelCount))
            addAll(graphic(settings.eqGains, settings.eqPreset, profile))
            addAll(crossovers(settings, profile))
            add(rgb(settings.rgb))
        }

    fun filterType(mode: String, slope: Int): Int = when (mode) {
        "full" -> 0
        "hpf" -> when (slope) {
            18 -> 1
            12 -> 2
            6 -> 3
            else -> throw IllegalArgumentException("Unsupported crossover slope: $slope.")
        }
        "lpf" -> when (slope) {
            18 -> 4
            12 -> 5
            6 -> 6
            else -> throw IllegalArgumentException("Unsupported crossover slope: $slope.")
        }
        else -> throw IllegalArgumentException("Unsupported crossover mode: $mode.")
    }

    fun sampleEq(gains: List<Int>, targets: IntArray): List<Int> = targets.map { frequency ->
        var low = 0
        while (low < graphicFrequencies.lastIndex && graphicFrequencies[low + 1] < frequency) low++
        val high = min(low + 1, graphicFrequencies.lastIndex)
        val firstFrequency = graphicFrequencies[low]
        val secondFrequency = graphicFrequencies[high]
        val firstGain = gains.getOrElse(low) { 0 }
        val secondGain = gains.getOrElse(high) { firstGain }
        if (firstFrequency == secondFrequency) {
            firstGain.coerceIn(-9, 9)
        } else {
            val amount = (ln(frequency.toDouble()) - ln(firstFrequency.toDouble())) /
                (ln(secondFrequency.toDouble()) - ln(firstFrequency.toDouble()))
            (firstGain + (secondGain - firstGain) * amount).roundToInt().coerceIn(-9, 9)
        }
    }

    fun packEqGains(frequencies: IntArray, gains: List<Int>, channelCount: Int): IntArray {
        require(frequencies.size >= 5) { "The DSP EQ packet requires five frequencies." }
        val payload = IntArray(15)
        payload[0] = OP_EQ
        payload[1] = EQ_SET_GAIN
        payload[2] = PRESET_CUSTOM or (if (channelCount >= 2) 128 else 0)
        for (index in 0..2) {
            val gain = gains.getOrElse(index) { 0 }.coerceIn(-9, 9)
            val encoded = abs(gain) or (if (gain < 0) 16 else 0)
            payload[3 + index * 2] = ((encoded shl 3) and 0xFF) or ((frequencies[index] ushr 8) and 0xFF)
            payload[4 + index * 2] = frequencies[index] and 0xFF
        }
        for (index in 3..4) {
            val gain = gains.getOrElse(index) { 0 }.coerceIn(-9, 9)
            val offset = if (index == 3) 9 else 12
            payload[offset] = if (gain >= 0) gain else ((abs(gain) and 0x7F) or 0x80)
            payload[offset + 1] = (frequencies[index] ushr 8) and 0xFF
            payload[offset + 2] = frequencies[index] and 0xFF
        }
        return payload
    }

    fun hex(bytes: ByteArray): String = bytes.joinToString("") { "%02X".format(it.toInt() and 0xFF) }

    private fun hslToRgb(hue: Int, saturation: Int): Triple<Int, Int, Int> {
        val h = ((hue % 360) + 360) % 360
        val sat = saturation.coerceIn(0, 100) / 100.0
        val light = 0.5
        val a = sat * min(light, 1 - light)
        fun component(n: Int): Int {
            val k = (n + h / 30.0) % 12
            val value = light - a * max(min(min(k - 3, 9 - k), 1.0), -1.0)
            return (value * 255).roundToInt().coerceIn(0, 255)
        }
        return Triple(component(0), component(8), component(4))
    }
}
