package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Replay
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.game.MazeDefinitions
import com.example.game.PersistentProgress
import com.example.ui.components.ArcadeButton
import com.example.ui.components.CrtScanlineOverlay
import com.example.ui.theme.AshText
import com.example.ui.theme.BrightGold
import com.example.ui.theme.CabinetBezel
import com.example.ui.theme.Crimson
import com.example.ui.theme.CrimsonDark
import com.example.ui.theme.CryptSlate
import com.example.ui.theme.DeepNavy
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.ElectricBlueDim
import com.example.ui.theme.MutedGold
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.VoidBlack
import com.example.ui.theme.WraithVioletBright
import com.example.ui.theme.WraithVioletDark

@Composable
fun MainMenuScreen(
    progress: PersistentProgress,
    onContinue: () -> Unit,
    onNewRun: () -> Unit,
    onBestiary: () -> Unit,
    onRelics: () -> Unit,
    onSettings: () -> Unit,
    onSecretDevToggle: () -> Unit
) {
    var titleTaps by remember { mutableIntStateOf(0) }
    val savedStageName = progress.savedRun?.let {
        "STAGE ${it.stageNumber} · ${MazeDefinitions.layoutForStage(it.stageNumber).name.uppercase()}"
    } ?: "START STAGE 1"

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(VoidBlack)
            .windowInsetsPadding(WindowInsets.safeDrawing)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 520.dp)
                .align(Alignment.Center)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Retro Arcade Marquee Banner
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(178.dp)
                    .clip(CutCornerShape(8.dp))
                    .border(2.dp, ElectricBlue, CutCornerShape(8.dp))
                    .clickable {
                        titleTaps++
                        if (titleTaps >= 5) {
                            titleTaps = 0
                            onSecretDevToggle()
                        }
                    }
                    .testTag("menu_marquee_banner")
            ) {
                Image(
                    painter = painterResource(id = R.drawable.img_menu_marquee),
                    contentDescription = stringResource(R.string.cd_marquee),
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
                // Dark vignette so title pops cleanly
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(
                                    VoidBlack.copy(alpha = 0.28f),
                                    VoidBlack.copy(alpha = 0.62f),
                                    VoidBlack.copy(alpha = 0.9f)
                                )
                            )
                        )
                )
                Column(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(14.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = "PAC SOULS",
                        style = MaterialTheme.typography.displayLarge,
                        color = BrightGold,
                        textAlign = TextAlign.Center
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = stringResource(R.string.subtitle_arcade),
                        style = MaterialTheme.typography.labelSmall,
                        color = NeonCyan,
                        textAlign = TextAlign.Center
                    )
                }
                if (progress.settings.devToolsEnabled) {
                    Surface(
                        color = CrimsonDark,
                        border = BorderStroke(1.dp, Crimson),
                        shape = CutCornerShape(2.dp),
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(8.dp)
                    ) {
                        Text(
                            text = "DEV",
                            style = MaterialTheme.typography.labelSmall,
                            color = BrightGold,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                }
            }

            // Stats Strip (Banked Souls + Best Stage)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                StatChip(
                    label = stringResource(R.string.label_banked_souls),
                    value = progress.bankedSouls.toString(),
                    accent = MutedGold,
                    modifier = Modifier.weight(1f)
                )
                StatChip(
                    label = stringResource(R.string.label_best_stage),
                    value = progress.bestStage.toString(),
                    accent = ElectricBlue,
                    modifier = Modifier.weight(1f)
                )
            }

            Spacer(modifier = Modifier.height(4.dp))

            // Primary Menu Actions — Every button fully wired!
            ArcadeButton(
                text = "${stringResource(R.string.menu_continue)} · $savedStageName",
                onClick = onContinue,
                accentColor = BrightGold,
                fillColor = Color(0xFF1F1B0D),
                textColor = BrightGold,
                modifier = Modifier.testTag("menu_continue_button"),
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Filled.PlayArrow,
                        contentDescription = null,
                        tint = BrightGold,
                        modifier = Modifier.size(22.dp)
                    )
                }
            )

            ArcadeButton(
                text = stringResource(R.string.menu_new_run),
                onClick = onNewRun,
                accentColor = ElectricBlue,
                fillColor = ElectricBlueDim.copy(alpha = 0.55f),
                textColor = NeonCyan,
                modifier = Modifier.testTag("menu_new_run_button"),
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Filled.Replay,
                        contentDescription = null,
                        tint = NeonCyan,
                        modifier = Modifier.size(20.dp)
                    )
                }
            )

            ArcadeButton(
                text = "${stringResource(R.string.menu_bestiary)} (${progress.discoveredEnemies.size}/6)",
                onClick = onBestiary,
                accentColor = Crimson,
                fillColor = CrimsonDark.copy(alpha = 0.45f),
                textColor = Color(0xFFFCA5A5),
                modifier = Modifier.testTag("menu_bestiary_button"),
                leadingIcon = {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.MenuBook,
                        contentDescription = null,
                        tint = Color(0xFFFCA5A5),
                        modifier = Modifier.size(20.dp)
                    )
                }
            )

            ArcadeButton(
                text = "${stringResource(R.string.menu_relics)} (${progress.ownedRelics.size}/6)",
                onClick = onRelics,
                accentColor = WraithVioletBright,
                fillColor = WraithVioletDark.copy(alpha = 0.55f),
                textColor = Color(0xFFE9D5FF),
                modifier = Modifier.testTag("menu_relics_button"),
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Filled.AutoAwesome,
                        contentDescription = null,
                        tint = Color(0xFFE9D5FF),
                        modifier = Modifier.size(20.dp)
                    )
                }
            )

            ArcadeButton(
                text = stringResource(R.string.menu_settings),
                onClick = onSettings,
                accentColor = CabinetBezel,
                fillColor = DeepNavy,
                textColor = AshText,
                modifier = Modifier.testTag("menu_settings_button"),
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Filled.Settings,
                        contentDescription = null,
                        tint = AshText,
                        modifier = Modifier.size(20.dp)
                    )
                }
            )

            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "KEYS: WASD/ARROWS • SPACE DODGE • SHIFT PARRY • E ESTUS",
                style = MaterialTheme.typography.labelSmall,
                color = AshText.copy(alpha = 0.7f),
                textAlign = TextAlign.Center
            )
            Text(
                text = "V1.0 · TAP MARQUEE 5× FOR DEV TOOLS",
                style = MaterialTheme.typography.labelSmall,
                color = AshText.copy(alpha = 0.4f),
                textAlign = TextAlign.Center
            )
        }

        CrtScanlineOverlay(enabled = progress.settings.crtEnabled)
    }
}

@Composable
private fun StatChip(
    label: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        color = CryptSlate,
        shape = CutCornerShape(4.dp),
        border = BorderStroke(1.5.dp, accent.copy(alpha = 0.75f))
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = AshText
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = value,
                style = MaterialTheme.typography.titleLarge,
                color = accent
            )
        }
    }
}
