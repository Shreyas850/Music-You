package com.github.musicyou.ui.screens.player

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Equalizer
import androidx.compose.material.icons.outlined.Speed
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.github.musicyou.audio.AudioEffectsStore

/** Small indicator that tells the user at a glance whether the EQ or speed are non-default. */
@Composable
fun AudioTuningChip(modifier: Modifier = Modifier) {
    val equalizer by AudioEffectsStore.equalizer.collectAsState()
    val tuning by AudioEffectsStore.tuning.collectAsState()

    val speedActive = tuning.speed != 1f || tuning.pitch != 1f
    if (!equalizer.enabled && !speedActive) return

    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        modifier = modifier.padding(end = 4.dp)
    ) {
        if (equalizer.enabled) {
            AssistChip(
                onClick = {},
                label = {
                    Text(
                        text = equalizer.preset.name,
                        style = MaterialTheme.typography.labelSmall
                    )
                },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Outlined.Equalizer,
                        contentDescription = null,
                        modifier = Modifier.padding(0.dp)
                    )
                }
            )
        }

        if (speedActive) {
            AssistChip(
                onClick = {},
                label = {
                    Text(
                        text = "%.2fx".format(tuning.speed),
                        style = MaterialTheme.typography.labelSmall
                    )
                },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Outlined.Speed,
                        contentDescription = null,
                        modifier = Modifier.padding(0.dp)
                    )
                }
            )
        }
    }
}
