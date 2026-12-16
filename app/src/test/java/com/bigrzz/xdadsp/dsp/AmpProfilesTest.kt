package com.bigrzz.xdadsp.dsp

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class AmpProfilesTest {
    @Test
    fun onlyXdaModelsAreSelectableAndDetectable() {
        assertEquals(
            listOf("XDA91RB", "XDA92RB", "XDA94RB", "XDA95RB"),
            AmpProfiles.all.map { it.id },
        )
        assertNull(AmpProfiles.detect("Jensen JA4B"))
        assertNull(AmpProfiles.detect("Jensen BOAUNO"))
    }

    @Test
    fun profilesMapSpeakerPairsAndSingleChannelOutputsForFullVectors() {
        assertEquals(listOf(1, 2), AmpProfiles.byId("XDA92RB").group("front")?.outputChannels)
        val xda94 = AmpProfiles.byId("XDA94RB")
        assertEquals(listOf(1, 2), xda94.group("front")?.outputChannels)
        assertEquals(listOf(3, 4), xda94.group("rear")?.outputChannels)
        val xda95 = AmpProfiles.byId("XDA95RB")
        assertEquals(listOf(3, 4), xda95.group("rear")?.outputChannels)
        assertEquals(listOf(1), AmpProfiles.byId("XDA91RB").group("sub")?.outputChannels)
        assertEquals(listOf(5), xda95.group("sub")?.outputChannels)
    }

    @Test
    fun outputLevelsAreRetainedOnlyForTheSameProfile() {
        val configured = AppSettings(
            modelId = "XDA94RB",
            groups = listOf(
                GroupSettings("front", outputLevel = 6),
                GroupSettings("rear", outputLevel = 4),
            ),
        ).forProfile(AmpProfiles.byId("XDA94RB"))

        assertEquals(6, configured.forProfile(AmpProfiles.byId("XDA94RB")).group("front")?.outputLevel)
        val switched = configured.forProfile(AmpProfiles.byId("XDA95RB"))
        assertNull(switched.group("front")?.outputLevel)
        assertNull(switched.group("rear")?.outputLevel)
        assertNull(switched.group("sub")?.outputLevel)
    }

    @Test
    fun removedModelIdsFallBackToUnconfirmedXdaProfileOnMigration() {
        val oldSettings = AppSettings(
            modelId = "JA4B",
            profileConfirmed = true,
            presets = listOf(
                PresetSnapshot(
                    id = "old-ja",
                    name = "Old JA preset",
                    modelId = "JA4B",
                    master = 24,
                    muted = false,
                    eqGains = List(10) { 0 },
                    eqPreset = "flat",
                    groups = emptyList(),
                    rgb = RgbSettings(),
                    createdAt = 0,
                ),
                AppSettings().snapshot("xda-preset", "XDA preset", 1),
            ),
        )

        val migrated = oldSettings.forProfile(
            AmpProfiles.byId(oldSettings.modelId),
            confirmProfile = oldSettings.profileConfirmed &&
                oldSettings.modelId in AmpProfiles.supportedIds,
        )

        assertEquals("XDA94RB", migrated.modelId)
        assertEquals(false, migrated.profileConfirmed)
        assertEquals(listOf("XDA94RB"), migrated.presets.map { it.modelId })
    }
}
