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
