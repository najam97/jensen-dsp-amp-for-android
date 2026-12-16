package com.bigrzz.xdadsp.dsp

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AppSettingsTest {
    @Test
    fun settingsSavedBeforeAppearanceOptionsDecodeWithDefaults() {
        val saved = Json.encodeToString(AppSettings.serializer(), AppSettings())
        val legacyObject = Json.parseToJsonElement(saved).jsonObject.toMutableMap().apply {
            remove("darkTheme")
            remove("accentTheme")
            remove("eqMode")
        }

        val restored = Json.decodeFromJsonElement(
            AppSettings.serializer(),
            JsonObject(legacyObject),
        )

        assertTrue(restored.darkTheme)
        assertEquals("orange", restored.accentTheme)
        assertEquals("graphic", restored.eqMode)
    }
}
