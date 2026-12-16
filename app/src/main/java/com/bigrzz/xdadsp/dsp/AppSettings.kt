package com.bigrzz.xdadsp.dsp

import kotlinx.serialization.Serializable

@Serializable
data class GroupSettings(
    val id: String,
    val mode: String = "full",
    val frequency: Int = 80,
    val slope: Int = 12,
    val bassBoost: Boolean = false,
)

@Serializable
data class PeqBandSettings(
    val enabled: Boolean,
    val type: String,
    val frequency: Int,
    val gain: Float,
    val q: Float,
)

@Serializable
data class RgbSettings(
    val mode: String = "solid",
    val hue: Int = 8,
    val saturation: Int = 86,
    val brightness: Int = 80,
)

@Serializable
data class PresetSnapshot(
    val id: String,
    val name: String,
    val modelId: String,
    val master: Int,
    val muted: Boolean,
    val eqGains: List<Int>,
    val eqPreset: String,
    val groups: List<GroupSettings>,
    val peqBands: List<PeqBandSettings>,
    val rgb: RgbSettings,
    val createdAt: Long,
)

@Serializable
data class AppSettings(
    val modelId: String = "XDA94RB",
    val profileConfirmed: Boolean = false,
    val darkTheme: Boolean = true,
    val accentTheme: String = "orange",
    val eqMode: String = "graphic",
    val master: Int = 24,
    val muted: Boolean = false,
    val eqGains: List<Int> = List(10) { 0 },
    val eqPreset: String = "flat",
    val groups: List<GroupSettings> = listOf(
        GroupSettings("front", "full"),
        GroupSettings("rear", "full"),
    ),
    val activeGroupId: String = "front",
    val peqBands: List<PeqBandSettings> = defaultPeqBands(),
    val rgb: RgbSettings = RgbSettings(),
    val presets: List<PresetSnapshot> = emptyList(),
) {
    fun group(id: String): GroupSettings? = groups.firstOrNull { it.id == id }

    fun snapshot(id: String, name: String, now: Long) = PresetSnapshot(
        id = id,
        name = name,
        modelId = modelId,
        master = master,
        muted = muted,
        eqGains = eqGains,
        eqPreset = eqPreset,
        groups = groups,
        peqBands = peqBands,
        rgb = rgb,
        createdAt = now,
    )

    fun withSnapshot(snapshot: PresetSnapshot) = copy(
        modelId = snapshot.modelId,
        master = snapshot.master,
        muted = snapshot.muted,
        eqGains = snapshot.eqGains,
        eqPreset = snapshot.eqPreset,
        groups = snapshot.groups,
        activeGroupId = snapshot.groups.firstOrNull()?.id ?: "front",
        peqBands = snapshot.peqBands,
        rgb = snapshot.rgb,
    )

    fun forProfile(profile: AmpProfile): AppSettings {
        val groupsById = groups.associateBy { it.id }
        val nextGroups = profile.groups.map { group ->
            groupsById[group.id] ?: GroupSettings(
                id = group.id,
                mode = if (group.isSub) "lpf" else "full",
            )
        }
        return copy(
            modelId = profile.id,
            profileConfirmed = true,
            groups = nextGroups,
            activeGroupId = nextGroups.firstOrNull { it.id == activeGroupId }?.id
                ?: nextGroups.first().id,
        )
    }

    companion object {
        fun defaultPeqBands() = listOf(
            PeqBandSettings(true, "hpf", 25, 0f, 0.7f),
            PeqBandSettings(true, "peak", 80, 0f, 1.1f),
            PeqBandSettings(true, "peak", 250, 0f, 1f),
            PeqBandSettings(true, "peak", 1000, 0f, 1f),
            PeqBandSettings(true, "peak", 4000, 0f, 1.2f),
            PeqBandSettings(true, "hshelf", 10000, 0f, 0.7f),
        )
    }
}

object EqPresets {
    val values = linkedMapOf(
        "Flat" to listOf(0, 0, 0, 0, 0, 0, 0, 0, 0, 0),
        "Classic" to listOf(2, 3, 2, 1, 0, 0, 1, 1, 2, 2),
        "Pop" to listOf(4, 4, 2, 1, -1, -1, 1, 2, 3, 4),
        "Rock" to listOf(5, 5, 3, 2, -2, -1, 1, 3, 3, 3),
        "Jazz" to listOf(2, 2, 1, 0, 1, 2, 1, 1, 0, -1),
        "Bass" to listOf(6, 5, 3, 1, 0, -1, 0, 0, -1, -2),
        "Vocal" to listOf(0, -1, -1, 1, 2, 3, 2, 1, 0, 0),
    )

    fun idFor(name: String): String = name.lowercase()
}
