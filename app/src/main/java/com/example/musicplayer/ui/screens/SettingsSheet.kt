package com.example.musicplayer.ui.screens

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.example.musicplayer.ui.theme.AccentGreen
import com.example.musicplayer.ui.theme.AccentName
import com.example.musicplayer.ui.theme.AccentOrange
import com.example.musicplayer.ui.theme.AccentPink
import com.example.musicplayer.ui.theme.AccentPurple
import com.example.musicplayer.ui.theme.AccentCyan
import com.example.musicplayer.ui.theme.PaletteOne
import com.example.musicplayer.ui.theme.PaletteTwo

private val AccentColors = listOf(AccentPurple, AccentPink, AccentCyan, AccentGreen, AccentOrange)

private const val DYNAMIC_INDEX = 5

private fun paletteOfColors() = listOf(Color(0xFFFF5FA2), Color(0xFF7C6BFF), Color(0xFF4DD8FF))

@Composable
fun SettingsSheet(
    darkSetting: Boolean?,
    accentIndex: Int,
    onSetDark: (Boolean?) -> Unit,
    onSetAccent: (Int) -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Apariencia") },
        text = {
            Column(modifier = Modifier.fillMaxWidth()) {
                Text("Tema", style = MaterialTheme.typography.titleSmall)
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(
                        "Claro" to false,
                        "Oscuro" to true,
                        "Auto" to null,
                    ).forEach { (label, value) ->
                        val selected = darkSetting == value
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .background(
                                    color = if (selected) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        MaterialTheme.colorScheme.surfaceVariant
                                    },
                                    shape = RoundedCornerShape(12.dp),
                                )
                                .clickable { onSetDark(value) }
                                .padding(vertical = 10.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelLarge,
                                color = if (selected) {
                                    MaterialTheme.colorScheme.onPrimary
                                } else {
                                    MaterialTheme.colorScheme.onSurface
                                },
                            )
                        }
                    }
                }
                Spacer(Modifier.height(20.dp))
                Text("Color de acento", style = MaterialTheme.typography.titleSmall)
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    AccentColors.forEachIndexed { index, color ->
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .background(color, RoundedCornerShape(12.dp))
                                .clickable { onSetAccent(index) },
                            contentAlignment = Alignment.Center,
                        ) {
                            if (index == accentIndex) {
                                Text("✓", color = Color.White, style = MaterialTheme.typography.titleSmall)
                            }
                        }
                    }
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .background(
                                Brush.linearGradient(paletteOfColors()),
                                RoundedCornerShape(12.dp),
                            )
                            .clickable { onSetAccent(DYNAMIC_INDEX) },
                        contentAlignment = Alignment.Center,
                    ) {
                        if (DYNAMIC_INDEX == accentIndex) {
                            Text("✓", color = Color.White, style = MaterialTheme.typography.titleSmall)
                        }
                    }
                }
                Spacer(Modifier.height(12.dp))
                Text(
                    text = AccentName.getOrElse(accentIndex) { "" },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Listo")
            }
        },
        shape = RoundedCornerShape(24.dp),
    )
}