package com.github.musicyou.enums

import androidx.annotation.StringRes
import com.github.musicyou.R

/**
 * Graphic equalizer presets, expressed in decibels for the 10 ISO bands
 * (31Hz, 62Hz, 125Hz, 250Hz, 500Hz, 1kHz, 2kHz, 4kHz, 8kHz, 16kHz).
 */
enum class EqualizerPreset(
    @StringRes val resourceId: Int,
    val gains: FloatArray,
    val bassBoostDb: Float = 0f,
    val preampDb: Float = 0f
) {
    Custom(R.string.equalizer_preset_custom, floatArrayOf(0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f)),

    // Note: `Custom` is a placeholder entry; the real user-defined gains are stored in
    // AudioEffectsStore and persisted in SharedPreferences.

    Flat(
        R.string.equalizer_preset_flat,
        floatArrayOf(0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f)
    ),

    BassBoost(
        R.string.equalizer_preset_bass_boost,
        floatArrayOf(8f, 7f, 5f, 2f, 0f, 0f, 0f, 0f, 0f, 0f),
        bassBoostDb = 4f
    ),

    BassReducer(
        R.string.equalizer_preset_bass_reducer,
        floatArrayOf(-7f, -6f, -4f, -2f, 0f, 0f, 0f, 0f, 0f, 0f)
    ),

    TrebleBoost(
        R.string.equalizer_preset_treble_boost,
        floatArrayOf(0f, 0f, 0f, 0f, 0f, 2f, 4f, 6f, 8f, 8f)
    ),

    TrebleReducer(
        R.string.equalizer_preset_treble_reducer,
        floatArrayOf(0f, 0f, 0f, 0f, 0f, -2f, -4f, -6f, -7f, -8f)
    ),

    VocalBoost(
        R.string.equalizer_preset_vocal_boost,
        floatArrayOf(-1f, -2f, -1f, 2f, 4f, 5f, 4f, 2f, 0f, -1f)
    ),

    Podcast(
        R.string.equalizer_preset_podcast,
        floatArrayOf(-4f, -3f, -1f, 2f, 4f, 5f, 4f, 2f, 0f, -2f)
    ),

    Rock(
        R.string.equalizer_preset_rock,
        floatArrayOf(5f, 4f, 2f, 0f, -1f, 0f, 2f, 4f, 5f, 5f)
    ),

    Pop(
        R.string.equalizer_preset_pop,
        floatArrayOf(-1f, 1f, 3f, 4f, 4f, 3f, 1f, -1f, -1f, -2f)
    ),

    Jazz(
        R.string.equalizer_preset_jazz,
        floatArrayOf(3f, 2f, 1f, 2f, -1f, -1f, 0f, 1f, 2f, 3f)
    ),

    Classical(
        R.string.equalizer_preset_classical,
        floatArrayOf(4f, 3f, 2f, 0f, -1f, -1f, 0f, 1f, 2f, 3f)
    ),

    Electronic(
        R.string.equalizer_preset_electronic,
        floatArrayOf(5f, 4f, 2f, 0f, -2f, 0f, 2f, 4f, 4f, 5f)
    ),

    HipHop(
        R.string.equalizer_preset_hip_hop,
        floatArrayOf(6f, 5f, 3f, 1f, 1f, 0f, 0f, 1f, 2f, 3f),
        bassBoostDb = 3f
    ),

    Night(
        R.string.equalizer_preset_night,
        floatArrayOf(-6f, -5f, -4f, -2f, 0f, 1f, 2f, 2f, 1f, 0f),
        preampDb = 2f
    ),

    Loudness(
        R.string.equalizer_preset_loudness,
        floatArrayOf(7f, 5f, 0f, -2f, -3f, -1f, 4f, 6f, 8f, 9f)
    ),

    Warm(
        R.string.equalizer_preset_warm,
        floatArrayOf(4f, 3f, 2f, 1f, 0f, -1f, -1f, 0f, 1f, 1f),
        bassBoostDb = 2f
    );

    companion object {
        /** Finds the preset matching the given band gains, or `Custom`. */
        fun fromGains(gains: List<Float>, bassBoostDb: Float = 0f): EqualizerPreset {
            return entries.firstOrNull { preset ->
                preset != Custom &&
                        preset.gains.contentEquals(gains.toFloatArray()) &&
                        preset.bassBoostDb == bassBoostDb
            } ?: Custom
        }
    }
}
