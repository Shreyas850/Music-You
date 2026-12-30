package com.github.musicyou.ui.screens.settings

import android.content.ActivityNotFoundException
import android.content.Intent
import android.media.audiofx.AudioEffect
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.OptIn
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.QueueMusic
import androidx.compose.material.icons.automirrored.outlined.VolumeUp
import androidx.compose.material.icons.outlined.Equalizer
import androidx.compose.material.icons.outlined.FastForward
import androidx.compose.material.icons.outlined.Replay
import androidx.compose.material.icons.outlined.Speed
import androidx.compose.material.icons.outlined.SwapHoriz
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.media3.common.util.UnstableApi
import com.github.musicyou.LocalPlayerPadding
import com.github.musicyou.LocalPlayerServiceBinder
import com.github.musicyou.R
import com.github.musicyou.audio.AudioEffectsStore
import com.github.musicyou.ui.screens.player.EqualizerSheet
import com.github.musicyou.ui.styling.Dimensions
import com.github.musicyou.utils.persistentQueueKey
import com.github.musicyou.utils.rememberPreference
import com.github.musicyou.utils.resumePlaybackWhenDeviceConnectedKey
import com.github.musicyou.utils.skipSilenceKey
import com.github.musicyou.utils.toast
import com.github.musicyou.utils.volumeNormalizationKey

@OptIn(UnstableApi::class)
@Composable
fun PlayerSettings() {
    val context = LocalContext.current
    val binder = LocalPlayerServiceBinder.current
    val playerPadding = LocalPlayerPadding.current

    var persistentQueue by rememberPreference(persistentQueueKey, false)
    var resumePlaybackWhenDeviceConnected by rememberPreference(
        resumePlaybackWhenDeviceConnectedKey,
        false
    )
    var skipSilence by rememberPreference(skipSilenceKey, false)
    var volumeNormalization by rememberPreference(volumeNormalizationKey, false)

    val equalizerState by AudioEffectsStore.equalizer.collectAsState()
    val tuning by AudioEffectsStore.tuning.collectAsState()

    var isShowingEqualizer by remember { mutableStateOf(false) }
    var isShowingSpeedDialog by remember { mutableStateOf(false) }

    val activityResultLauncher =
        rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { }

    if (isShowingEqualizer) {
        EqualizerSheet(onDismiss = { isShowingEqualizer = false })
    }

    if (isShowingSpeedDialog) {
        PlaybackSpeedDialog(
            speed = tuning.speed,
            pitch = tuning.pitch,
            onSpeedChange = { AudioEffectsStore.setPlaybackSpeed(it) },
            onPitchChange = { AudioEffectsStore.setPitch(it) },
            onReset = { AudioEffectsStore.resetPlaybackSpeed() },
            onDismiss = { isShowingSpeedDialog = false }
        )
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(bottom = 16.dp + playerPadding)
    ) {
        SwitchSettingEntry(
            title = stringResource(id = R.string.persistent_queue),
            text = stringResource(id = R.string.persistent_queue_description),
            icon = Icons.AutoMirrored.Outlined.QueueMusic,
            isChecked = persistentQueue,
            onCheckedChange = {
                persistentQueue = it
            }
        )

        SwitchSettingEntry(
            title = stringResource(id = R.string.resume_playback),
            text = stringResource(id = R.string.resume_playback_description),
            icon = Icons.Outlined.Replay,
            isChecked = resumePlaybackWhenDeviceConnected,
            onCheckedChange = {
                resumePlaybackWhenDeviceConnected = it
            }
        )

        SwitchSettingEntry(
            title = stringResource(id = R.string.skip_silence),
            text = stringResource(id = R.string.skip_silence_description),
            icon = Icons.Outlined.FastForward,
            isChecked = skipSilence,
            onCheckedChange = {
                skipSilence = it
            }
        )

        SwitchSettingEntry(
            title = stringResource(id = R.string.loudness_normalization),
            text = stringResource(id = R.string.loudness_normalization_description),
            icon = Icons.AutoMirrored.Outlined.VolumeUp,
            isChecked = volumeNormalization,
            onCheckedChange = {
                volumeNormalization = it
            }
        )

        SpacerText(text = stringResource(id = R.string.audio_section))

        SettingsEntry(
            title = stringResource(id = R.string.equalizer),
            text = if (equalizerState.enabled) {
                "${equalizerState.preset.name} · ${equalizerState.bands.joinToString(" ") { "${it.toInt()}" }} dB"
            } else {
                stringResource(id = R.string.built_in_equalizer_description)
            },
            icon = Icons.Outlined.Equalizer,
            onClick = { isShowingEqualizer = true }
        )

        SettingsEntry(
            title = stringResource(id = R.string.system_equalizer),
            text = stringResource(id = R.string.equalizer_description),
            icon = Icons.Outlined.Equalizer,
            onClick = {
                val intent = Intent(AudioEffect.ACTION_DISPLAY_AUDIO_EFFECT_CONTROL_PANEL).apply {
                    putExtra(AudioEffect.EXTRA_AUDIO_SESSION, binder?.player?.audioSessionId)
                    putExtra(AudioEffect.EXTRA_PACKAGE_NAME, context.packageName)
                    putExtra(AudioEffect.EXTRA_CONTENT_TYPE, AudioEffect.CONTENT_TYPE_MUSIC)
                }

                try {
                    activityResultLauncher.launch(intent)
                } catch (_: ActivityNotFoundException) {
                    context.toast("Couldn't find an application to equalize audio")
                }
            }
        )

        SpacerText(text = stringResource(id = R.string.playback_section))

        ValueSelectorSettingsEntry(
            title = stringResource(id = R.string.crossfade),
            selectedValue = tuning.crossfadeMs,
            values = AudioEffectsStore.CROSSFADE_CHOICES_MS.toList(),
            onValueSelected = { AudioEffectsStore.setCrossfadeDuration(it) },
            icon = Icons.Outlined.SwapHoriz,
            valueText = { crossfadeLabel(it) }
        )

        SettingsEntry(
            title = stringResource(id = R.string.playback_speed),
            text = if (tuning.speed == 1f && tuning.pitch == 1f) {
                stringResource(id = R.string.playback_speed_default)
            } else {
                stringResource(id = R.string.playback_speed_value, tuning.speed, tuning.pitch)
            },
            icon = Icons.Outlined.Speed,
            onClick = { isShowingSpeedDialog = true }
        )
    }
}

@Composable
private fun SpacerText(text: String) {
    Text(
        text = text,
        modifier = Modifier
            .padding(horizontal = 16.dp)
            .padding(top = Dimensions.spacer, bottom = 4.dp),
        color = MaterialTheme.colorScheme.primary,
        style = MaterialTheme.typography.labelLarge
    )
}

@Composable
private fun crossfadeLabel(millis: Long): String = if (millis <= 0L) {
    stringResource(id = R.string.off)
} else {
    stringResource(id = R.string.crossfade_seconds, (millis / 1000L).toInt())
}
