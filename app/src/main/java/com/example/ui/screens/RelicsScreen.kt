package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.heightIn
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.game.PersistentProgress
import com.example.game.RelicId
import com.example.ui.components.ArcadeScreenHeader
import com.example.ui.components.CrtScanlineOverlay
import com.example.ui.game.PixelSprites.drawRelicIcon
import com.example.ui.theme.AshText
import com.example.ui.theme.BrightGold
import com.example.ui.theme.CryptSlate
import com.example.ui.theme.DeepNavy
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.EstusGreen
import com.example.ui.theme.MutedGold
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.SteelBorder
import com.example.ui.theme.VoidBlack
import com.example.ui.theme.WraithVioletBright

@Composable
fun RelicsScreen(
    progress: PersistentProgress,
    onBuyRelic: (RelicId) -> Unit,
    onEquipSlot: (RelicId, Int) -> Unit,
    onUnequipSlot: (Int) -> Unit,
    onBack: () -> Unit
) {
    BackHandler { onBack() }

    val slot1Relic = progress.equippedRelicSlot1?.let { RelicId.fromKey(it) }
    val slot2Relic = progress.equippedRelicSlot2?.let { RelicId.fromKey(it) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(VoidBlack)
            .windowInsetsPadding(WindowInsets.safeDrawing)
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            ArcadeScreenHeader(
                title = "RELICS",
                onBack = onBack,
                trailing = {
                    Surface(
                        color = Color(0xFF1F1B0D),
                        border = BorderStroke(1.5.dp, MutedGold),
                        shape = CutCornerShape(4.dp),
                        modifier = Modifier.padding(end = 10.dp)
                    ) {
                        Text(
                            text = "${progress.bankedSouls} SOULS",
                            style = MaterialTheme.typography.labelSmall,
                            color = BrightGold,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                }
            )

            // Two Equipment Slots Bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(DeepNavy)
                    .padding(14.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                EquipmentSlotCard(
                    slotTitle = "SLOT I",
                    relic = slot1Relic,
                    onClick = { if (slot1Relic != null) onUnequipSlot(0) },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("relic_slot_1")
                )
                EquipmentSlotCard(
                    slotTitle = "SLOT II",
                    relic = slot2Relic,
                    onClick = { if (slot2Relic != null) onUnequipSlot(1) },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("relic_slot_2")
                )
            }

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(14.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(RelicId.entries, key = { it.key }) { relic ->
                    val owned = relic.key in progress.ownedRelics
                    val inSlot1 = progress.equippedRelicSlot1 == relic.key
                    val inSlot2 = progress.equippedRelicSlot2 == relic.key
                    val canAfford = progress.bankedSouls >= relic.cost
                    RelicListCard(
                        relic = relic,
                        owned = owned,
                        inSlot1 = inSlot1,
                        inSlot2 = inSlot2,
                        canAfford = canAfford,
                        onBuy = { onBuyRelic(relic) },
                        onToggleSlot1 = { onEquipSlot(relic, 0) },
                        onToggleSlot2 = { onEquipSlot(relic, 1) }
                    )
                }
            }
        }

        CrtScanlineOverlay(enabled = progress.settings.crtEnabled)
    }
}

@Composable
private fun EquipmentSlotCard(
    slotTitle: String,
    relic: RelicId?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val border = if (relic != null) BrightGold else SteelBorder
    Surface(
        modifier = modifier
            .heightIn(min = 76.dp)
            .clickable(enabled = relic != null, onClick = onClick),
        color = CryptSlate,
        shape = CutCornerShape(6.dp),
        border = BorderStroke(1.5.dp, border)
    ) {
        Row(
            modifier = Modifier.padding(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .background(VoidBlack, CutCornerShape(4.dp))
                    .border(1.dp, border.copy(alpha = 0.6f), CutCornerShape(4.dp)),
                contentAlignment = Alignment.Center
            ) {
                if (relic != null) {
                    Canvas(modifier = Modifier.size(32.dp)) {
                        drawRelicIcon(relic, size.minDimension)
                    }
                } else {
                    Text("+", style = MaterialTheme.typography.titleLarge, color = SteelBorder)
                }
            }
            Spacer(modifier = Modifier.width(8.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(slotTitle, style = MaterialTheme.typography.labelSmall, color = AshText)
                Text(
                    text = relic?.displayName ?: "EMPTY",
                    style = MaterialTheme.typography.labelMedium,
                    color = if (relic != null) BrightGold else SteelBorder,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                if (relic != null) {
                    Text("TAP TO UNEQUIP", style = MaterialTheme.typography.labelSmall, color = AshText.copy(alpha = 0.7f))
                }
            }
        }
    }
}

@Composable
private fun RelicListCard(
    relic: RelicId,
    owned: Boolean,
    inSlot1: Boolean,
    inSlot2: Boolean,
    canAfford: Boolean,
    onBuy: () -> Unit,
    onToggleSlot1: () -> Unit,
    onToggleSlot2: () -> Unit
) {
    val equipped = inSlot1 || inSlot2
    val accent = when {
        equipped -> BrightGold
        owned -> ElectricBlue
        else -> WraithVioletBright.copy(alpha = 0.6f)
    }

    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = CryptSlate,
        shape = CutCornerShape(6.dp),
        border = BorderStroke(1.5.dp, accent)
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(54.dp)
                        .background(DeepNavy, CutCornerShape(4.dp))
                        .border(1.5.dp, accent.copy(alpha = 0.7f), CutCornerShape(4.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    Canvas(modifier = Modifier.size(38.dp)) {
                        drawRelicIcon(relic, size.minDimension)
                    }
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = relic.displayName.uppercase(),
                        style = MaterialTheme.typography.titleMedium,
                        color = if (owned) BrightGold else Color(0xFFE9D5FF)
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = relic.shortEffect,
                        style = MaterialTheme.typography.labelSmall,
                        color = EstusGreen
                    )
                }
            }
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = relic.description,
                style = MaterialTheme.typography.bodyMedium,
                color = AshText
            )
            Spacer(modifier = Modifier.height(10.dp))

            if (!owned) {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .clickable(enabled = canAfford, onClick = onBuy)
                        .testTag("buy_relic_${relic.key}"),
                    color = if (canAfford) Color(0xFF1F1B0D) else DeepNavy,
                    shape = CutCornerShape(4.dp),
                    border = BorderStroke(1.5.dp, if (canAfford) BrightGold else SteelBorder)
                ) {
                    Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(10.dp)) {
                        Text(
                            text = if (canAfford) "FORGE · ${relic.cost} SOULS" else "NEED ${relic.cost} SOULS",
                            style = MaterialTheme.typography.labelMedium,
                            color = if (canAfford) BrightGold else AshText.copy(alpha = 0.5f)
                        )
                    }
                }
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    SlotToggleButton(
                        text = if (inSlot1) "SLOT I ✓" else "EQUIP SLOT I",
                        active = inSlot1,
                        onClick = onToggleSlot1,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("equip_slot1_${relic.key}")
                    )
                    SlotToggleButton(
                        text = if (inSlot2) "SLOT II ✓" else "EQUIP SLOT II",
                        active = inSlot2,
                        onClick = onToggleSlot2,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("equip_slot2_${relic.key}")
                    )
                }
            }
        }
    }
}

@Composable
private fun SlotToggleButton(
    text: String,
    active: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .heightIn(min = 48.dp)
            .clickable(onClick = onClick),
        color = if (active) Color(0xFF1F1B0D) else DeepNavy,
        shape = CutCornerShape(4.dp),
        border = BorderStroke(1.5.dp, if (active) BrightGold else ElectricBlue.copy(alpha = 0.7f))
    ) {
        Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 8.dp)) {
            Text(
                text = text,
                style = MaterialTheme.typography.labelSmall,
                color = if (active) BrightGold else NeonCyan
            )
        }
    }
}
