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
}
