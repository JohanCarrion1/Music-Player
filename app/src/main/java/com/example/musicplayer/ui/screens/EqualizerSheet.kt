package com.example.musicplayer.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Equalizer
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Speaker
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.musicplayer.audiofx.AudioFxManager
import com.example.musicplayer.audiofx.EqMode
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EqualizerSheet(onDismiss: () -> Unit) {
    val settings by AudioFxManager.settings.collectAsState()
    val bandCount by AudioFxManager.bandCount.collectAsState()
    val frequencies by AudioFxManager.bandFrequencies.collectAsState()
    val bandRange by AudioFxManager.bandRange.collectAsState()

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 32.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Rounded.Equalizer,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = "Ecualizador",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                )
            }
            Spacer(Modifier.height(16.dp))

            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                SegmentedButton(
                    selected = settings.eqMode == EqMode.OFF,
                    onClick = { AudioFxManager.setEqMode(EqMode.OFF) },
                    shape = SegmentedButtonDefaults.itemShape(0, 3),
                ) { Text("Apagado") }
                SegmentedButton(
                    selected = settings.eqMode == EqMode.PRESET,
                    onClick = { AudioFxManager.setEqMode(EqMode.PRESET) },
                    shape = SegmentedButtonDefaults.itemShape(1, 3),
                ) { Text("Preset") }
                SegmentedButton(
                    selected = settings.eqMode == EqMode.MANUAL,
                    onClick = { AudioFxManager.setEqMode(EqMode.MANUAL) },
                    shape = SegmentedButtonDefaults.itemShape(2, 3),
                ) { Text("Manual") }
            }

            Spacer(Modifier.height(16.dp))

            when (settings.eqMode) {
                EqMode.OFF -> Text(
                    text = "Audio sin procesar",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )

                EqMode.PRESET -> {
                    Text(
                        text = "Presets",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.height(8.dp))
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(AudioFxManager.PRESETS) { preset ->
                            FilterChip(
                                selected = settings.presetName == preset.name,
                                onClick = { AudioFxManager.setPreset(preset.name) },
                                label = { Text(preset.name, maxLines = 1) },
                            )
                        }
                    }
                }

                EqMode.MANUAL -> {
                    Text(
                        text = "Bandas",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.height(8.dp))
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        for (band in 0 until bandCount) {
                            val gain = settings.bandGains[band] ?: 0
                            val freq = frequencies.getOrElse(band) { 0 }
                            BandSlider(
                                label = formatFrequency(freq),
                                displayValue = gain,
                                bandRange = bandRange,
                                onValue = { AudioFxManager.setBandGain(band, it) },
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.height(20.dp))
            HorizontalDivider(Modifier.padding(vertical = 4.dp))
            Spacer(Modifier.height(8.dp))

            EffectSlider(
                icon = { Icon(Icons.Rounded.Speaker, contentDescription = null) },
                title = "Graves",
                percent = settings.bassStrength,
                onValue = AudioFxManager::setBassStrength,
            )
            EffectSlider(
                icon = { Icon(Icons.Rounded.GraphicEq, contentDescription = null) },
                title = "Espacial",
                percent = settings.virtualizerStrength,
                onValue = AudioFxManager::setVirtualizerStrength,
            )
            EffectSlider(
                icon = { Icon(Icons.Rounded.VolumeUp, contentDescription = null) },
                title = "Volumen",
                percent = ((settings.volumeBoost - 100) / 100f).coerceIn(0f, 1f),
                displayOverride = "${settings.volumeBoost}%",
                onValue = { AudioFxManager.setVolumeBoost((100 + (it * 100f)).toInt()) },
            )
        }
    }
}

@Composable
private fun BandSlider(
    label: String,
    displayValue: Int,
    bandRange: Int,
    onValue: (Int) -> Unit,
) {
    val raw = displayValue / bandRange.toFloat()
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.width(56.dp),
            maxLines = 1,
        )
        Slider(
            value = raw.coerceIn(-1f, 1f),
            onValueChange = { onValue((it * bandRange).toInt()) },
            modifier = Modifier.weight(1f),
            valueRange = -1f..1f,
        )
        Box(Modifier.width(44.dp), contentAlignment = Alignment.CenterEnd) {
            Text(
                text = String.format(Locale.getDefault(), "%+.1f", displayValue / 100f),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun EffectSlider(
    icon: @Composable () -> Unit,
    title: String,
    percent: Float,
    displayOverride: String? = null,
    onValue: (Float) -> Unit,
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        icon()
        Spacer(Modifier.width(8.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.width(72.dp),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Slider(
            value = percent.coerceIn(0f, 1f),
            onValueChange = onValue,
            modifier = Modifier.weight(1f),
        )
        Box(Modifier.width(44.dp), contentAlignment = Alignment.CenterEnd) {
            Text(
                text = displayOverride ?: "${(percent * 100).toInt()}%",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun HorizontalDivider(modifier: Modifier = Modifier) {
    androidx.compose.material3.HorizontalDivider(
        modifier = modifier,
        thickness = 1.dp,
        color = MaterialTheme.colorScheme.outlineVariant,
    )
}

private fun formatFrequency(hz: Int): String =
    if (hz >= 1000) {
        String.format(Locale.getDefault(), "%.1fk", hz / 1000f)
    } else {
        "$hz"
    }