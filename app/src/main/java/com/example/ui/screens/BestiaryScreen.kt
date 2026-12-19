package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.example.game.BestiaryDefinitions
import com.example.game.BestiaryEntry
import com.example.game.PersistentProgress
import com.example.ui.components.ArcadeScreenHeader
import com.example.ui.components.CrtScanlineOverlay
import com.example.ui.game.PixelSprites.drawEnemy
import com.example.ui.theme.AshText
import com.example.ui.theme.BrightGold
import com.example.ui.theme.CrimsonBright
import com.example.ui.theme.CryptSlate
import com.example.ui.theme.DeepNavy
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.SteelBorder
import com.example.ui.theme.VoidBlack

@Composable
fun BestiaryScreen(
    progress: PersistentProgress,
    onBack: () -> Unit
) {
    BackHandler { onBack() }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(VoidBlack)
            .windowInsetsPadding(WindowInsets.safeDrawing)
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            ArcadeScreenHeader(
                title = "BESTIARY",
                onBack = onBack,
                trailing = {
                    Text(
                        text = "${progress.discoveredEnemies.size}/6 SEEN",
                        style = MaterialTheme.typography.labelSmall,
                        color = NeonCyan,
                        modifier = Modifier.padding(end = 10.dp)
                    )
                }
            )

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(14.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(BestiaryDefinitions.entries, key = { it.type.id }) { entry ->
                    val discovered = entry.type.id in progress.discoveredEnemies
                    val encounters = progress.enemyEncounters[entry.type.id] ?: 0
                    val defeats = progress.enemyDefeats[entry.type.id] ?: 0
                    BestiaryCard(
                        entry = entry,
                        discovered = discovered,
                        encounters = encounters,
                        defeats = defeats
                    )
                }
            }
        }

        CrtScanlineOverlay(enabled = progress.settings.crtEnabled)
    }
}

@Composable
private fun BestiaryCard(
    entry: BestiaryEntry,
    discovered: Boolean,
    encounters: Int,
    defeats: Int
) {
    val accent = if (discovered) Color(entry.accentColorHex) else SteelBorder
    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = CryptSlate,
        shape = CutCornerShape(6.dp),
        border = BorderStroke(1.5.dp, accent.copy(alpha = if (discovered) 0.85f else 0.5f))
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                // Pixel-art Enemy Portrait
                Box(
                    modifier = Modifier
                        .size(72.dp)
                        .background(DeepNavy, CutCornerShape(4.dp))
                        .border(1.5.dp, accent.copy(alpha = 0.6f), CutCornerShape(4.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    Canvas(modifier = Modifier.size(56.dp)) {
                        drawEnemy(
                            type = entry.type,
                            cx = size.width / 2f,
                            cy = size.height / 2f,
                            cellSize = size.minDimension,
                            animPhase = 0.4f,
                            isTelegraphing = false,
                            isStunned = false,
                            isVulnerable = false,
                            isSilhouette = !discovered
                        )
                    }
                }
                Spacer(modifier = Modifier.width(14.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = if (discovered) entry.type.displayName else "???",
                            style = MaterialTheme.typography.titleLarge,
                            color = if (discovered) Color(entry.primaryColorHex) else AshText
                        )
                        Surface(
                            color = if (discovered) Color(entry.primaryColorHex).copy(alpha = 0.2f) else VoidBlack,
                            border = BorderStroke(1.dp, accent),
                            shape = CutCornerShape(2.dp)
                        ) {
                            Text(
                                text = if (discovered) "${entry.type.soulReward} SOULS" else "LOCKED",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (discovered) BrightGold else AshText,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(3.dp))
                    Text(
                        text = if (discovered) entry.type.subtitle else "Encounter in the dungeon to record",
                        style = MaterialTheme.typography.labelSmall,
                        color = AshText
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = if (discovered) "SEEN $encounters  •  BANISHED $defeats" else "UNDISCOVERED FIEND",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (discovered) ElectricBlue else SteelBorder
                    )
                }
            }

            if (discovered) {
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = entry.lore,
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color(0xFFE2E8F0)
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "TELEGRAPH: ${entry.attackWarning}",
                    style = MaterialTheme.typography.labelSmall,
                    color = CrimsonBright
                )
                Spacer(modifier = Modifier.height(3.dp))
                Text(
                    text = "COUNTER: ${entry.counterTip}",
                    style = MaterialTheme.typography.labelSmall,
                    color = BrightGold
                )
            }
        }
    }
}
