package com.nova.q20iglass.data

/**
 * Local DSP equalizer profiles and their eight-band curves (60, 120, 250, 500,
 * 1k, 2k, 4k, 8k Hz, in dB).
 *
 * These are Q20i Glass's own preview curves. They are NOT factory Soundcore
 * preset bytes and are never written to the headset automatically.
 */
object PresetRepository {
    data class EqPreset(
        val name: String,
        val subtitle: String,
        val bandsDb: List<Float>
    )

    const val CUSTOM_NAME = "Custom EQ"
    const val DEFAULT_PRESET_NAME = "Anker Signature"

    val bandLabels: List<String> = listOf("60", "120", "250", "500", "1k", "2k", "4k", "8k")

    val presets: List<EqPreset> = listOf(
        EqPreset("Anker Signature", "Balanced house curve", listOf(2.5f, 2.0f, 0.5f, -0.5f, 0.5f, 1.5f, 2.0f, 1.5f)),
        EqPreset("Acoustic", "Warm strings & wood", listOf(1.5f, 1.0f, 0.5f, 0.0f, 0.5f, 1.0f, 1.5f, 1.0f)),
        EqPreset("Bass Booster", "Low-end lift", listOf(6.0f, 5.0f, 3.0f, 1.0f, 0.0f, 0.0f, 0.0f, 0.0f)),
        EqPreset("Bass Reducer", "Tames heavy lows", listOf(-5.0f, -4.0f, -2.0f, -0.5f, 0.0f, 0.0f, 0.0f, 0.0f)),
        EqPreset("Classical", "Open concert hall", listOf(2.0f, 1.0f, 0.0f, -0.5f, 0.0f, 0.5f, 1.5f, 2.0f)),
        EqPreset("Podcast", "Forward voices", listOf(-3.0f, -2.0f, 0.0f, 2.0f, 3.0f, 2.5f, 1.5f, 1.0f)),
        EqPreset("Dance", "Punchy and bright", listOf(4.0f, 3.0f, 1.0f, 0.0f, 0.5f, 2.0f, 3.0f, 2.5f)),
        EqPreset("Deep", "Sub-bass focus", listOf(5.0f, 4.0f, 2.0f, 0.5f, -0.5f, -0.5f, 0.0f, 0.0f)),
        EqPreset("Electronic", "Crisp synth detail", listOf(3.0f, 2.0f, 0.0f, -0.5f, 1.0f, 2.0f, 3.0f, 2.0f)),
        EqPreset("Flat", "No coloration", listOf(0.0f, 0.0f, 0.0f, 0.0f, 0.0f, 0.0f, 0.0f, 0.0f)),
        EqPreset("Hip-Hop", "Thump with clarity", listOf(4.5f, 3.5f, 1.5f, 0.0f, 0.0f, 1.0f, 1.5f, 1.0f)),
        EqPreset("Jazz", "Smooth and detailed", listOf(2.0f, 1.0f, 0.0f, 0.5f, 1.0f, 1.5f, 1.5f, 1.0f)),
        EqPreset("Latin", "Lively percussion", listOf(2.5f, 2.0f, 0.5f, 0.0f, 1.0f, 2.0f, 2.5f, 2.0f)),
        EqPreset("Pop", "Vocal polish", listOf(1.5f, 1.0f, 0.0f, 0.5f, 1.0f, 2.0f, 2.5f, 1.5f)),
        EqPreset("R&B", "Silky low mids", listOf(3.5f, 2.5f, 1.0f, 0.0f, 0.0f, 1.0f, 1.5f, 1.0f)),
        EqPreset("Rock", "Guitar drive", listOf(3.0f, 2.0f, 1.0f, 0.0f, 0.5f, 2.0f, 3.0f, 2.5f)),
        EqPreset("Small Speakers", "Adds body to tiny drivers", listOf(-2.0f, -1.0f, 0.0f, 1.0f, 2.0f, 3.0f, 4.0f, 3.0f)),
        EqPreset("Spoken Word", "Clear narration", listOf(-3.0f, -2.0f, 0.0f, 2.0f, 3.0f, 2.5f, 1.0f, 0.0f)),
        EqPreset("Treble Booster", "Air and sparkle", listOf(0.0f, 0.0f, 0.0f, 0.0f, 0.0f, 2.0f, 4.0f, 5.0f)),
        EqPreset("Treble Reducer", "Softens harsh highs", listOf(0.0f, 0.0f, 0.0f, 0.0f, 0.0f, -2.0f, -4.0f, -5.0f))
    )

    private val byName: Map<String, EqPreset> = presets.associateBy { it.name }

    fun find(name: String): EqPreset? = byName[name]

    fun isKnown(name: String): Boolean = name == CUSTOM_NAME || byName.containsKey(name)

    fun bandsFor(name: String, customBands: List<Float> = emptyList()): FloatArray {
        val source = if (name == CUSTOM_NAME) customBands else byName[name]?.bandsDb ?: presets.first().bandsDb
        return FloatArray(8) { i ->
            val value = source.getOrNull(i) ?: 0f
            (if (value.isFinite()) value else 0f).coerceIn(-12f, 12f)
        }
    }
}
