package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.game.GameSettings
import com.example.game.PersistentProgress
import com.example.ui.components.ArcadeButton
import com.example.ui.components.ArcadeScreenHeader
import com.example.ui.components.CrtScanlineOverlay
import com.example.ui.theme.AshText
import com.example.ui.theme.BrightGold
import com.example.ui.theme.Crimson
import com.example.ui.theme.CrimsonBright
import com.example.ui.theme.CrimsonDark
import com.example.ui.theme.CryptSlate
import com.example.ui.theme.DeepNavy
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.SteelBorder
import com.example.ui.theme.VoidBlack

@Composable
fun SettingsScreen(
    progress: PersistentProgress,
    onUpdateSettings: ((GameSettings) -> GameSettings) -> Unit,
    onResetProgress: () -> Unit,
    onBack: () -> Unit
) {
    BackHandler { onBack() }
    var showResetDialog by remember { mutableStateOf(false) }
    val s = progress.settings

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(VoidBlack)
            .windowInsetsPadding(WindowInsets.safeDrawing)
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            ArcadeScreenHeader(
                title = "SETTINGS",
                onBack = onBack
            )

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                SettingToggleRow(
                    title = stringResource(R.string.settings_sound),
                    subtitle = "Master mute toggle for music & SFX",
                    checked = s.soundEnabled,
                    onCheckedChange = { checked -> onUpdateSettings { it.copy(soundEnabled = checked) } },
                    testTag = "toggle_sound"
                )

                // Independent Audio Mixer Sliders
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    color = CryptSlate,
                    shape = CutCornerShape(6.dp),
                    border = BorderStroke(1.5.dp, if (s.soundEnabled) ElectricBlue else SteelBorder)
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "AUDIO MIXER",
                            style = MaterialTheme.typography.titleMedium,
                            color = BrightGold
                        )
                        VolumeSliderRow(
                            label = "MASTER VOLUME",
                            value = s.masterVolume,
                            enabled = s.soundEnabled,
                            onValueChange = { v -> onUpdateSettings { it.copy(masterVolume = v) } },
                            testTag = "slider_master_volume"
                        )
                        VolumeSliderRow(
                            label = "BACKGROUND MUSIC",
                            value = s.musicVolume,
                            enabled = s.soundEnabled,
                            onValueChange = { v -> onUpdateSettings { it.copy(musicVolume = v) } },
                            testTag = "slider_music_volume"
                        )
                        VolumeSliderRow(
                            label = "SOUND EFFECTS",
                            value = s.sfxVolume,
                            enabled = s.soundEnabled,
                            onValueChange = { v -> onUpdateSettings { it.copy(sfxVolume = v) } },
                            testTag = "slider_sfx_volume"
                        )
                        VolumeSliderRow(
                            label = "COLLECTIBLE SOUND",
                            value = s.collectibleVolume,
                            enabled = s.soundEnabled,
                            onValueChange = { v -> onUpdateSettings { it.copy(collectibleVolume = v) } },
                            testTag = "slider_collectible_volume"
                        )
                    }
                }

                SettingToggleRow(
                    title = stringResource(R.string.settings_crt),
                    subtitle = "Subtle 1980s monitor scanlines",
                    checked = s.crtEnabled,
                    onCheckedChange = { checked -> onUpdateSettings { it.copy(crtEnabled = checked) } },
                    testTag = "toggle_crt"
                )

                SettingToggleRow(
                    title = stringResource(R.string.settings_haptics),
                    subtitle = "Tactile parry, dodge & hit vibration",
                    checked = s.hapticsEnabled,
                    onCheckedChange = { checked -> onUpdateSettings { it.copy(hapticsEnabled = checked) } },
                    testTag = "toggle_haptics"
                )

                SettingToggleRow(
                    title = stringResource(R.string.settings_swap_controls),
                    subtitle = "Move D-Pad to right, combat to left",
                    checked = s.swapControls,
                    onCheckedChange = { checked -> onUpdateSettings { it.copy(swapControls = checked) } },
                    testTag = "toggle_swap_controls"
                )

                SettingToggleRow(
                    title = stringResource(R.string.settings_dev_mode),
                    subtitle = "Show stage-skip button to inspect all 6 mazes",
                    checked = s.devToolsEnabled,
                    onCheckedChange = { checked -> onUpdateSettings { it.copy(devToolsEnabled = checked) } },
                    testTag = "toggle_dev_mode"
                )

                Spacer(modifier = Modifier.height(10.dp))

                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    color = DeepNavy,
                    shape = CutCornerShape(6.dp),
                    border = BorderStroke(1.dp, SteelBorder)
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Text("CONTROLS GUIDE", style = MaterialTheme.typography.titleMedium, color = ElectricBlue)
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "Touch: Slide the virtual joystick to move; tap Dodge, Parry, or Estus.\nKeyboard: WASD / Arrows to move, Space = Dodge, Shift = Parry, E = Estus, P/Esc = Pause.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = AshText
                        )
                    }
                }

                Spacer(modifier = Modifier.height(6.dp))

                ArcadeButton(
                    text = stringResource(R.string.settings_reset),
                    onClick = { showResetDialog = true },
                    accentColor = Crimson,
                    fillColor = CrimsonDark.copy(alpha = 0.5f),
                    textColor = CrimsonBright,
                    modifier = Modifier.testTag("settings_reset_button")
                )
            }
        }

        if (showResetDialog) {
            AlertDialog(
                onDismissRequest = { showResetDialog = false },
                containerColor = CryptSlate,
                title = {
                    Text(
                        text = stringResource(R.string.settings_reset_confirm_title),
                        style = MaterialTheme.typography.titleLarge,
                        color = CrimsonBright
                    )
                },
                text = {
                    Text(
                        text = stringResource(R.string.settings_reset_confirm_body),
                        style = MaterialTheme.typography.bodyMedium,
                        color = AshText
                    )
                },
                confirmButton = {
                    TextButton(
                        onClick = {
                            onResetProgress()
                            showResetDialog = false
                        }
                    ) {
                        Text("ERASE", color = CrimsonBright, style = MaterialTheme.typography.labelLarge)
                    }
                },
                dismissButton = {
                    TextButton(onClick = { showResetDialog = false }) {
                        Text("CANCEL", color = BrightGold, style = MaterialTheme.typography.labelLarge)
                    }
                }
            )
        }

        CrtScanlineOverlay(enabled = s.crtEnabled)
    }
}

@Composable
private fun SettingToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    testTag: String
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = CryptSlate,
        shape = CutCornerShape(6.dp),
        border = BorderStroke(1.5.dp, if (checked) ElectricBlue else SteelBorder)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    color = if (checked) BrightGold else AshText
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = AshText
                )
            }
            Switch(
                checked = checked,
                onCheckedChange = onCheckedChange,
                modifier = Modifier.testTag(testTag),
                colors = SwitchDefaults.colors(
                    checkedThumbColor = VoidBlack,
                    checkedTrackColor = NeonCyan,
                    uncheckedThumbColor = AshText,
                    uncheckedTrackColor = DeepNavy
                )
            )
        }
    }
}

@Composable
private fun VolumeSliderRow(
    label: String,
    value: Float,
    enabled: Boolean,
    onValueChange: (Float) -> Unit,
    testTag: String
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = if (enabled) NeonCyan else AshText.copy(alpha = 0.5f)
            )
            Text(
                text = "${(value * 100).toInt()}%",
                style = MaterialTheme.typography.labelMedium,
                color = if (enabled) BrightGold else AshText.copy(alpha = 0.5f)
            )
        }
        Slider(
            value = value,
            onValueChange = onValueChange,
            enabled = enabled,
            valueRange = 0f..1f,
            modifier = Modifier.testTag(testTag),
            colors = SliderDefaults.colors(
                thumbColor = BrightGold,
                activeTrackColor = ElectricBlue,
                inactiveTrackColor = DeepNavy,
                disabledThumbColor = SteelBorder,
                disabledActiveTrackColor = SteelBorder
            )
        )
    }
}
