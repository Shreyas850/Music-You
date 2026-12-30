package com.github.musicyou.ui.screens.player

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.github.musicyou.R
import com.github.musicyou.audio.AudioEffectsProcessor
import com.github.musicyou.audio.AudioEffectsStore
import com.github.musicyou.enums.EqualizerPreset
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun EqualizerSheet(onDismiss: () -> Unit) {
    val state by AudioEffectsStore.equalizer.collectAsState()
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = stringResource(id = R.string.equalizer),
                    style = MaterialTheme.typography.titleLarge,
                    modifier = Modifier.weight(1f)
                )

                IconButton(onClick = { AudioEffectsStore.resetEqualizer() }) {
                    Icon(
                        imageVector = Icons.Outlined.Refresh,
                        contentDescription = stringResource(id = R.string.equalizer_reset)
                    )
                }

                Switch(
                    checked = state.enabled,
                    onCheckedChange = { AudioEffectsStore.setEqualizerEnabled(it) }
                )
            }

            Text(
                text = stringResource(id = R.string.equalizer_preset),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary
            )

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                EqualizerPreset.entries.forEach { preset ->
                    FilterChip(
                        selected = state.preset == preset,
                        onClick = { AudioEffectsStore.selectPreset(preset) },
                        label = { Text(text = stringResource(id = preset.resourceId)) }
                    )
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalAlignment = Alignment.Bottom
                ) {
                    AudioEffectsProcessor.BAND_FREQUENCIES_HZ.forEachIndexed { index, frequency ->
                        BandSlider(
                            gainDb = state.bands.getOrElse(index) { 0f },
                            enabled = state.enabled,
                            onGainChange = { AudioEffectsStore.setBandGain(index, it) },
                            frequencyLabel = formatFrequency(frequency)
                        )
                    }
                }
            }

            LabeledSlider(
                title = stringResource(id = R.string.bass_boost),
                valueText = "${state.bassBoostDb.roundToInt()} dB",
                value = state.bassBoostDb,
                valueRange = 0f..AudioEffectsProcessor.MAX_BASS_BOOST_DB,
                enabled = state.enabled,
                onValueChange = { AudioEffectsStore.setBassBoost(it) }
            )

            LabeledSlider(
                title = stringResource(id = R.string.preamp),
                valueText = "${state.preampDb.roundToInt()} dB",
                value = state.preampDb,
                valueRange = -AudioEffectsProcessor.MAX_PREAMP_DB..AudioEffectsProcessor.MAX_PREAMP_DB,
                enabled = state.enabled,
                onValueChange = { AudioEffectsStore.setPreamp(it) }
            )
        }
    }
}

@Composable
private fun BandSlider(
    gainDb: Float,
    enabled: Boolean,
    onGainChange: (Float) -> Unit,
    frequencyLabel: String
) {
    val max = AudioEffectsProcessor.MAX_BAND_GAIN_DB
    val activeColor = MaterialTheme.colorScheme.primary
    val inactiveColor = MaterialTheme.colorScheme.surfaceVariant

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier.width(36.dp)
    ) {
        Text(
            text = "${gainDb.roundToInt()}",
            style = MaterialTheme.typography.labelSmall,
            fontSize = 10.sp
        )

        Spacer(modifier = Modifier.height(4.dp))

        var barHeight = 0f

        Box(
            modifier = Modifier
                .height(140.dp)
                .fillMaxWidth()
        ) {
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(140.dp)
                    .pointerInput(enabled, max) {
                        if (!enabled) return@pointerInput

                        fun update(y: Float) {
                            val ratio = (1f - (y / size.height).coerceIn(0f, 1f)) * 2f - 1f
                            onGainChange((ratio * max).coerceIn(-max, max))
                        }

                        detectTapGestures(onTap = { update(it.y) })
                    }
                    .pointerInput(enabled, max) {
                        if (!enabled) return@pointerInput

                        detectVerticalDragGestures(
                            onVerticalDrag = { change, _ ->
                                val ratio = (1f - (change.position.y / size.height).coerceIn(0f, 1f)) * 2f - 1f
                                onGainChange((ratio * max).coerceIn(-max, max))
                            }
                        )
                    }
            ) {
                barHeight = size.height
                val centerY = size.height / 2f
                val maxOffset = size.height / 2f - 6.dp.toPx()
                val offset = -(gainDb / max).coerceIn(-1f, 1f) * maxOffset

                drawRoundRect(
                    color = inactiveColor,
                    topLeft = Offset(size.width / 2f - 3.dp.toPx(), 0f),
                    size = Size(6.dp.toPx(), size.height),
                    cornerRadius = CornerRadius(6.dp.toPx())
                )

                drawRoundRect(
                    color = activeColor,
                    topLeft = Offset(size.width / 2f - 3.dp.toPx(), minOf(centerY, centerY + offset)),
                    size = Size(6.dp.toPx(), kotlin.math.abs(offset).coerceAtLeast(2.dp.toPx())),
                    cornerRadius = CornerRadius(6.dp.toPx())
                )

                drawCircle(
                    color = activeColor,
                    radius = 7.dp.toPx(),
                    center = Offset(size.width / 2f, centerY + offset)
                )
            }
        }

        Spacer(modifier = Modifier.height(4.dp))

        Text(
            text = frequencyLabel,
            style = MaterialTheme.typography.labelSmall,
            fontSize = 10.sp,
            textAlign = TextAlign.Center
        )
    }
}

@Composable
private fun LabeledSlider(
    title: String,
    valueText: String,
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    enabled: Boolean,
    onValueChange: (Float) -> Unit
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(text = title, style = MaterialTheme.typography.labelLarge)
            Text(text = valueText, style = MaterialTheme.typography.labelMedium)
        }

        Slider(
            value = value,
            onValueChange = onValueChange,
            valueRange = valueRange,
            enabled = enabled
        )
    }
}

private fun formatFrequency(frequency: Int): String = when {
    frequency >= 1000 -> "${frequency / 1000}k"
    else -> frequency.toString()
}
