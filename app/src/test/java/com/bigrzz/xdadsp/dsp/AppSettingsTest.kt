package com.bigrzz.xdadsp.dsp

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AppSettingsTest {
    @Test
    fun oldLocalPeqDataIsIgnoredAndAppearanceDefaultsArePreserved() {
        val saved = Json.encodeToString(AppSettings.serializer(), AppSettings())
        val legacyObject = Json.parseToJsonElement(saved).jsonObject.toMutableMap().apply {
            remove("darkTheme")
            remove("accentTheme")
            put("eqMode", JsonPrimitive("parametric"))
            put("peqBands", JsonArray(emptyList()))
        }

        val compatibilityJson = Json { ignoreUnknownKeys = true }
        val restored = compatibilityJson.decodeFromJsonElement(
            AppSettings.serializer(), JsonObject(legacyObject),
        )

        assertTrue(restored.darkTheme)
        assertEquals("orange", restored.accentTheme)
        assertFalse(saved.contains("\"peqBands\""))
        assertFalse(saved.contains("\"eqMode\""))
    }

    @Test
    fun legacyPairSettingsRemainUninitializedAndSnapshotsKeepEditedLevels() {
        val saved = Json { encodeDefaults = true }
            .encodeToString(AppSettings.serializer(), AppSettings())
        val legacyObject = Json.parseToJsonElement(saved).jsonObject.toMutableMap().apply {
            val groups = getValue("groups") as JsonArray
            put(
                "groups",
                JsonArray(
                    groups.map { group ->
                        JsonObject(group.jsonObject.toMutableMap().apply { remove("outputLevel") })
                    },
                ),
            )
        }
        val restored = Json { ignoreUnknownKeys = true }.decodeFromJsonElement(
            AppSettings.serializer(),
            JsonObject(legacyObject),
        )
        assertEquals(null, restored.group("front")?.outputLevel)

        val edited = restored.copy(
            groups = restored.groups.map {
                if (it.id == "front") it.copy(outputLevel = 6) else it
            },
        )
        val snapshot = edited.snapshot("preset", "Preset", 1)
        assertEquals(6, snapshot.groups.first { it.id == "front" }.outputLevel)
        assertEquals(6, edited.withSnapshot(snapshot).group("front")?.outputLevel)
        val legacySnapshot = snapshot.copy(
            groups = snapshot.groups.map { it.copy(outputLevel = null) },
        )
        assertEquals(6, edited.withSnapshot(legacySnapshot).group("front")?.outputLevel)
    }

    @Test
    fun masterSettingsAndPresetsAreClampedToTheOemRange() {
        val profile = AmpProfiles.byId("XDA94RB")
        val normalized = AppSettings(master = 40).forProfile(profile)
        assertEquals(MASTER_VOLUME_MAX, normalized.master)
        assertEquals(0, AppSettings(master = -1).forProfile(profile).master)

        val oversizedPreset = normalized.snapshot("preset", "Preset", 1).copy(master = 40)
        assertEquals(MASTER_VOLUME_MAX, normalized.withSnapshot(oversizedPreset).master)
    }
}
