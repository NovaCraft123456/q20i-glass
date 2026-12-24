package com.nova.q20iglass.data

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PresetRepositoryTest {
    @Test
    fun `repository contains exactly twenty finite eight band local presets`() {
        val presets = PresetRepository.presets
        assertEquals(20, presets.size)
        assertEquals(20, presets.map { it.name }.toSet().size)
        assertEquals(8, PresetRepository.bandLabels.size)
        presets.forEach { preset ->
            assertTrue(preset.name.isNotBlank())
            assertTrue(preset.subtitle.isNotBlank())
            assertEquals("Band count for ${preset.name}", 8, preset.bandsDb.size)
            assertTrue(preset.bandsDb.all { it.isFinite() && it in -12f..12f })
        }
    }

    @Test
    fun `preset names are discoverable and default exists`() {
        assertTrue(PresetRepository.isKnown(PresetRepository.DEFAULT_PRESET_NAME))
        assertTrue(PresetRepository.isKnown(PresetRepository.CUSTOM_NAME))
        assertFalse(PresetRepository.isKnown("Not A Preset"))
        assertNotNull(PresetRepository.find("Rock"))
        PresetRepository.presets.forEach { assertTrue(PresetRepository.isKnown(it.name)) }
    }

    @Test
    fun `bandsFor resolves presets custom and unknown fallback`() {
        val rock = PresetRepository.find("Rock")!!
        assertArrayEquals(rock.bandsDb.toFloatArray(), PresetRepository.bandsFor("Rock"), 0.0001f)

        val custom = listOf(1f, -1f, 2f, -2f, 3f, -3f, 4f, -4f)
        assertArrayEquals(custom.toFloatArray(), PresetRepository.bandsFor(PresetRepository.CUSTOM_NAME, custom), 0.0001f)

        val fallback = PresetRepository.presets.first().bandsDb.toFloatArray()
        assertArrayEquals(fallback, PresetRepository.bandsFor("Unknown"), 0.0001f)
    }

    @Test
    fun `bandsFor always returns eight clamped bands`() {
        val result = PresetRepository.bandsFor(PresetRepository.CUSTOM_NAME, listOf(50f, -50f, Float.NaN))
        assertEquals(8, result.size)
        assertEquals(12f, result[0], 0.0001f)
        assertEquals(-12f, result[1], 0.0001f)
        assertEquals(0f, result[2], 0.0001f)
        assertTrue(result.all { it.isFinite() })
    }
}
