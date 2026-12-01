package com.bachtiyar.tunertone

import androidx.compose.ui.graphics.Color
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ThemeCustomizationTest {

    @Test
    fun testAllPresetsValid() {
        assertTrue(ThemePresets.all.isNotEmpty())
        for (preset in ThemePresets.all) {
            assertTrue(preset.name.isNotBlank())
            assertTrue(preset.accentHex.matches(Regex("^#[0-9A-Fa-f]{6,8}$")))
            assertTrue(preset.secondaryHex.matches(Regex("^#[0-9A-Fa-f]{6,8}$")))
            assertTrue(preset.surfaceHex.matches(Regex("^#[0-9A-Fa-f]{6,8}$")))
            assertTrue(preset.onSurfaceHex.matches(Regex("^#[0-9A-Fa-f]{6,8}$")))
            assertTrue(preset.backgroundTopHex.matches(Regex("^#[0-9A-Fa-f]{6,8}$")))
            assertTrue(preset.backgroundMiddleHex.matches(Regex("^#[0-9A-Fa-f]{6,8}$")))
            assertTrue(preset.backgroundBottomHex.matches(Regex("^#[0-9A-Fa-f]{6,8}$")))
            assertNotNull(preset.fontFamily)
            assertNotNull(preset.fontWeight)
            assertNotNull(preset.shadowDirection)
            assertTrue(preset.buttonCornerRadiusDp in 0f..50f)
            assertTrue(preset.cardCornerRadiusDp in 4f..36f)
            assertTrue(preset.shadowStrength in 0.1f..2.0f)
            assertTrue(preset.typographyScale in 0.85f..1.25f)
            assertTrue(preset.shapeScale in 0.5f..1.5f)
        }
    }

    @Test
    fun testToComposeColorOr() {
        val fallback = Color.Red
        val validColor = "#43D9FF".toComposeColorOr(fallback)
        val validColorWithAlpha = "#FF43D9FF".toComposeColorOr(fallback)
        val invalidColor = "not_a_hex".toComposeColorOr(fallback)

        assertEquals(Color(0xFF43D9FF), validColor)
        assertEquals(Color(0xFF43D9FF), validColorWithAlpha)
        assertEquals(fallback, invalidColor)
    }

    @Test
    fun testPalettesNotEmpty() {
        assertTrue(ThemeColorPalettes.ACCENTS.isNotEmpty())
        assertTrue(ThemeColorPalettes.SECONDARIES.isNotEmpty())
        assertTrue(ThemeColorPalettes.SURFACES.isNotEmpty())
        assertTrue(ThemeColorPalettes.ON_SURFACES.isNotEmpty())
        assertTrue(ThemeColorPalettes.GRADIENTS.isNotEmpty())
    }
}
