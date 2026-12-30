package com.github.musicyou.ui.screens.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.github.musicyou.R
import kotlin.math.roundToInt

@Composable
fun PlaybackSpeedDialog(
    speed: Float,
    pitch: Float,
    onSpeedChange: (Float) -> Unit,
    onPitchChange: (Float) -> Unit,
    onReset: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(text = stringResource(id = R.string.playback_speed))
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(text = stringResource(id = R.string.done))
            }
        },
        dismissButton = {
            TextButton(onClick = {
                onReset()
                onDismiss()
            }) {
                Text(text = stringResource(id = R.string.reset))
            }
        },
        text = {
            Column(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = stringResource(id = R.string.speed_label),
                        style = MaterialTheme.typography.labelLarge
                    )
                    Text(
                        text = "%.2fx".format(speed),
                        style = MaterialTheme.typography.labelMedium
                    )
                }

                Slider(
                    value = speed,
                    onValueChange = { value ->
                        // Snap to 5% steps for a tactile feel.
                        onSpeedChange((value * 20f).roundToInt() / 20f)
                    },
                    valueRange = 0.5f..2.5f
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = stringResource(id = R.string.pitch_label),
                        style = MaterialTheme.typography.labelLarge
                    )
                    Text(
                        text = "%.2f".format(pitch),
                        style = MaterialTheme.typography.labelMedium
                    )
                }

                Slider(
                    value = pitch,
                    onValueChange = { value ->
                        // Snap to 5% steps so the default 1.0x pitch is reachable.
                        onPitchChange((value * 20f).roundToInt() / 20f)
                    },
                    valueRange = 0.75f..1.5f
                )
            }
        }
    )
}
