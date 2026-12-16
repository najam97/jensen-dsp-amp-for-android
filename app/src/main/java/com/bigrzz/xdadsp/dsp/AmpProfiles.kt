package com.bigrzz.xdadsp.dsp

data class ChannelGroupProfile(
    val id: String,
    val label: String,
    val channels: String,
    val isSub: Boolean = false,
    val protocolChannel: Int,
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
    private fun speaker(id: String, label: String, channels: String, protocolChannel: Int) =
        ChannelGroupProfile(id, label, channels, protocolChannel = protocolChannel)

    private fun sub(id: String, label: String, channels: String, protocolChannel: Int) =
        ChannelGroupProfile(id, label, channels, isSub = true, protocolChannel = protocolChannel)

    val all = listOf(
        AmpProfile("XDA91RB", listOf(sub("sub", "Sub", "CH1", 1)), 1, true),
        AmpProfile("XDA92RB", listOf(speaker("front", "Front", "CH1/2", 1)), 2, false),
        AmpProfile(
            "XDA94RB",
            listOf(
                speaker("front", "Front", "CH1/2", 1),
                speaker("rear", "Rear", "CH3/4", 3),
            ),
            4,
            false,
        ),
        AmpProfile(
            "XDA95RB",
            listOf(
                speaker("front", "Front", "CH1/2", 1),
                speaker("rear", "Rear", "CH3/4", 3),
                sub("sub", "Sub", "CH5", 5),
            ),
            5,
            true,
        ),
        AmpProfile("JA1B", listOf(sub("sub", "Sub", "CH1", 1)), 1, true),
        AmpProfile("JA2B", listOf(speaker("front", "Front", "CH1/2", 1)), 2, false),
        AmpProfile(
            "JA4B",
            listOf(
                speaker("front", "Front", "CH1/2", 1),
                speaker("rear", "Rear", "CH3/4", 3),
            ),
            4,
            false,
        ),
        AmpProfile(
            "JA5B",
            listOf(
                speaker("front", "Front", "CH1/2", 1),
                speaker("rear", "Rear", "CH3/4", 3),
                sub("sub", "Sub", "CH5", 5),
            ),
            5,
            true,
        ),
        AmpProfile(
            "BOAUNO",
            listOf(
                speaker("front", "Front", "CH1/2", 1),
                speaker("rear", "Rear", "CH3/4", 3),
            ),
            4,
            false,
        ),
    )

    fun byId(id: String): AmpProfile = all.firstOrNull { it.id == id } ?: all[2]

    fun detect(name: String): AmpProfile? =
        all.firstOrNull { name.contains(it.id, ignoreCase = true) }
}

object HardwareCapabilities {
    const val hasProtocolReadback = false
    const val hasParametricEqTransfer = false
    const val hasIndependentChannelEqTransfer = false
    const val hasIndependentAmplifierGain = false
    const val hasRemoteBassLevelTransfer = false
    const val hasRgbSpeedTransfer = false
}
