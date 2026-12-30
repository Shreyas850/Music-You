package com.github.musicyou.audio

import android.content.Context
import android.content.SharedPreferences
import com.github.musicyou.enums.EqualizerPreset
import com.github.musicyou.utils.bassBoostKey
import com.github.musicyou.utils.crossfadeDurationKey
import com.github.musicyou.utils.equalizerBandsKey
import com.github.musicyou.utils.equalizerEnabledKey
import com.github.musicyou.utils.equalizerPresetKey
import com.github.musicyou.utils.getEnum
import com.github.musicyou.utils.playbackPitchKey
import com.github.musicyou.utils.playbackSpeedKey
import com.github.musicyou.utils.preampGainKey
import com.github.musicyou.utils.preferences
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Holds the live audio/playback tuning state shared between the UI and PlayerService.
 *
 * The UI observes the [StateFlow]s and every mutation is persisted to SharedPreferences so that
 * settings survive process death.
 */
object AudioEffectsStore {
    /** Crossfade duration choices in milliseconds. `0` disables crossfade. */
    val CROSSFADE_CHOICES_MS = longArrayOf(0L, 2000L, 4000L, 6000L, 8000L, 12000L)

    const val MIN_SPEED = 0.25f
    const val MAX_SPEED = 4f
    const val MIN_PITCH = 0.5f
    const val MAX_PITCH = 2f
    private const val MAX_CROSSFADE_MS = 30_000L

    data class EqualizerState(
        val enabled: Boolean = false,
        val preset: EqualizerPreset = EqualizerPreset.Flat,
        val bands: List<Float> = EqualizerPreset.Flat.gains.toList(),
        val bassBoostDb: Float = 0f,
        val preampDb: Float = 0f
    )

    data class PlaybackTuning(
        val speed: Float = 1f,
        val pitch: Float = 1f,
        val crossfadeMs: Long = 0L
    )

    private val _equalizer = MutableStateFlow(EqualizerState())
    val equalizer: StateFlow<EqualizerState> = _equalizer.asStateFlow()

    private val _tuning = MutableStateFlow(PlaybackTuning())
    val tuning: StateFlow<PlaybackTuning> = _tuning.asStateFlow()

    private var preferences: SharedPreferences? = null

    /** Loads persisted state. Safe to call multiple times. */
    fun attach(context: Context) {
        val prefs = context.applicationContext.preferences
        preferences = prefs

        val preset = prefs.getEnum(equalizerPresetKey, EqualizerPreset.Flat)
        if (preset != EqualizerPreset.Custom) {
            // A preset was stored; refresh its gains in case the preset table was updated.
            _equalizer.value = EqualizerState(
                enabled = prefs.getBoolean(equalizerEnabledKey, false),
                preset = preset,
                bands = preset.gains.toList(),
                bassBoostDb = prefs.getFloat(bassBoostKey, preset.bassBoostDb),
                preampDb = prefs.getFloat(preampGainKey, preset.preampDb)
            )
        } else {
            val savedBands = prefs.getString(equalizerBandsKey, null)
                ?.split(',')
                ?.mapNotNull { it.trim().toFloatOrNull() }
                ?.takeIf { it.size == AudioEffectsProcessor.BAND_COUNT }
                ?: AudioEffectsProcessor.BAND_COUNT.let { count -> List(count) { 0f } }

            _equalizer.value = EqualizerState(
                enabled = prefs.getBoolean(equalizerEnabledKey, false),
                preset = EqualizerPreset.Custom,
                bands = savedBands,
                bassBoostDb = prefs.getFloat(bassBoostKey, 0f),
                preampDb = prefs.getFloat(preampGainKey, 0f)
            )
        }

        _tuning.value = PlaybackTuning(
            // Clamp on load: a value written by an older build (or a corrupted preference) must
            // never reach PlaybackParameters or a Compose Slider out of its valid range.
            speed = prefs.getFloat(playbackSpeedKey, 1f).takeIf { it.isFinite() }
                ?.coerceIn(MIN_SPEED, MAX_SPEED) ?: 1f,
            pitch = prefs.getFloat(playbackPitchKey, 1f).takeIf { it.isFinite() }
                ?.coerceIn(MIN_PITCH, MAX_PITCH) ?: 1f,
            crossfadeMs = prefs.getLong(crossfadeDurationKey, 0L).coerceIn(0L, MAX_CROSSFADE_MS)
        )
    }

    fun setEqualizerEnabled(enabled: Boolean) = updateEqualizer { it.copy(enabled = enabled) }

    fun selectPreset(preset: EqualizerPreset) = updateEqualizer {
        it.copy(
            preset = preset,
            bands = preset.gains.toList(),
            bassBoostDb = preset.bassBoostDb,
            preampDb = preset.preampDb
        )
    }

    fun setBandGain(index: Int, gainDb: Float) = updateEqualizer { state ->
        if (index !in 0 until AudioEffectsProcessor.BAND_COUNT) return@updateEqualizer state
        val bands = state.bands.toMutableList().apply {
            this[index] = gainDb.coerceIn(
                -AudioEffectsProcessor.MAX_BAND_GAIN_DB,
                AudioEffectsProcessor.MAX_BAND_GAIN_DB
            )
        }
        state.copy(
            bands = bands,
            preset = EqualizerPreset.fromGains(bands, state.bassBoostDb)
        )
    }

    fun setBassBoost(db: Float) = updateEqualizer { state ->
        val clamped = db.coerceIn(0f, AudioEffectsProcessor.MAX_BASS_BOOST_DB)
        state.copy(
            bassBoostDb = clamped,
            preset = EqualizerPreset.fromGains(state.bands, clamped)
        )
    }

    fun setPreamp(db: Float) = updateEqualizer { state ->
        state.copy(
            preampDb = db.coerceIn(
                -AudioEffectsProcessor.MAX_PREAMP_DB,
                AudioEffectsProcessor.MAX_PREAMP_DB
            )
        )
    }

    fun resetEqualizer() = selectPreset(EqualizerPreset.Flat)

    fun setPlaybackSpeed(speed: Float) = updateTuning {
        it.copy(speed = speed.takeIf { value -> value.isFinite() }?.coerceIn(MIN_SPEED, MAX_SPEED) ?: it.speed)
    }

    fun setPitch(pitch: Float) = updateTuning {
        it.copy(pitch = pitch.takeIf { value -> value.isFinite() }?.coerceIn(MIN_PITCH, MAX_PITCH) ?: it.pitch)
    }

    fun resetPlaybackSpeed() = updateTuning { it.copy(speed = 1f, pitch = 1f) }

    fun setCrossfadeDuration(ms: Long) = updateTuning { it.copy(crossfadeMs = ms.coerceAtLeast(0L)) }

    private fun updateEqualizer(block: (EqualizerState) -> EqualizerState) {
        val next = block(_equalizer.value)
        if (next == _equalizer.value) return
        _equalizer.value = next
        persist()
    }

    private fun updateTuning(block: (PlaybackTuning) -> PlaybackTuning) {
        val next = block(_tuning.value)
        if (next == _tuning.value) return
        _tuning.value = next
        persist()
    }

    private fun persist() {
        val prefs = preferences ?: return
        val equalizer = _equalizer.value
        val tuning = _tuning.value

        prefs.edit()
            .putBoolean(equalizerEnabledKey, equalizer.enabled)
            .putString(equalizerPresetKey, equalizer.preset.name)
            .putString(equalizerBandsKey, equalizer.bands.joinToString(","))
            .putFloat(bassBoostKey, equalizer.bassBoostDb)
            .putFloat(preampGainKey, equalizer.preampDb)
            .putFloat(playbackSpeedKey, tuning.speed)
            .putFloat(playbackPitchKey, tuning.pitch)
            .putLong(crossfadeDurationKey, tuning.crossfadeMs)
            .apply()
    }
}
