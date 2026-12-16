package com.bigrzz.xdadsp.dsp

data class ChannelGroupProfile(
    val id: String,
    val label: String,
    val channels: String,
    val isSub: Boolean = false,
    val protocolChannel: Int,
    val outputChannels: List<Int> = emptyList(),
)

data class AmpProfile(
    val id: String,
    val groups: List<ChannelGroupProfile>,
    val channelCount: Int,
    val remoteBass: Boolean,
) {
    fun group(id: String): ChannelGroupProfile? = groups.find { it.id == id }
}

object AmpProfiles {
    private fun speaker(
        id: String,
        label: String,
        channels: String,
        protocolChannel: Int,
        outputChannels: List<Int>,
    ) = ChannelGroupProfile(
        id,
        label,
        channels,
        protocolChannel = protocolChannel,
        outputChannels = outputChannels,
    )

    private fun sub(id: String, label: String, channels: String, protocolChannel: Int) =
        ChannelGroupProfile(
            id,
            label,
            channels,
            isSub = true,
            protocolChannel = protocolChannel,
            outputChannels = listOf(protocolChannel),
        )

    val all = listOf(
        AmpProfile("XDA91RB", listOf(sub("sub", "Sub", "CH1", 1)), 1, true),
        AmpProfile("XDA92RB", listOf(speaker("front", "Front", "CH1/2", 1, listOf(1, 2))), 2, false),
        AmpProfile(
            "XDA94RB",
            listOf(
                speaker("front", "Front", "CH1/2", 1, listOf(1, 2)),
                speaker("rear", "Rear", "CH3/4", 3, listOf(3, 4)),
            ),
            4,
            false,
        ),
        AmpProfile(
            "XDA95RB",
            listOf(
                speaker("front", "Front", "CH1/2", 1, listOf(1, 2)),
                speaker("rear", "Rear", "CH3/4", 3, listOf(3, 4)),
                sub("sub", "Sub", "CH5", 5),
            ),
            5,
            true,
        ),
    )
    val supportedIds = all.map { it.id }.toSet()

    fun byId(id: String): AmpProfile = all.firstOrNull { it.id == id }
        ?: all.first { it.id == "XDA94RB" }

    fun detect(name: String): AmpProfile? =
        all.firstOrNull { name.contains(it.id, ignoreCase = true) }
}

object HardwareCapabilities {
    const val hasProtocolReadback = false
    const val hasParametricEqTransfer = false
    const val hasIndependentChannelEqTransfer = false
    const val hasIndependentAmplifierGain = false
    const val hasPairOutputLevelCommand = true
    const val hasBassBoostToggle = true
    const val hasBassBoostLevelTransfer = false
    const val hasRemoteBassLevelTransfer = false
    const val hasRgbSpeedTransfer = false
}
