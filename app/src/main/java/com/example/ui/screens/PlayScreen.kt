package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.LocalDrink
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.PointerId
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import com.example.game.JoystickInput
import com.example.game.JoystickOctant
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.game.Direction
import com.example.game.GamePhase
import com.example.game.GameSettings
import com.example.game.GameSimulation
import com.example.game.HudSnapshot
import com.example.ui.components.ArcadeButton
import com.example.ui.game.MazeCanvas
import com.example.ui.theme.AshText
import com.example.ui.theme.BrightGold
import com.example.ui.theme.CabinetBezel
import com.example.ui.theme.Crimson
import com.example.ui.theme.CrimsonBright
import com.example.ui.theme.CrimsonDark
import com.example.ui.theme.CryptSlate
import com.example.ui.theme.DeepNavy
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.ElectricBlueDim
import com.example.ui.theme.EmberAmber
import com.example.ui.theme.EstusGreen
import com.example.ui.theme.MutedGold
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.SteelBorder
import com.example.ui.theme.VoidBlack

@Composable
fun PlayScreen(
    simulation: GameSimulation,
    hud: HudSnapshot,
    settings: GameSettings,
    onStepFrame: (dt: Float, nowMs: Long) -> Unit,
    onDirectionDown: (Direction) -> Unit,
    onDirectionUp: (Direction) -> Unit,
    onClearDirections: () -> Unit,
    onDodge: () -> Unit,
    onParry: () -> Unit,
    onEstus: () -> Unit,
    onPauseToggle: () -> Unit,
    onProceedNextStage: () -> Unit,
    onSkipStageDev: () -> Unit,
    onRetryLevel: () -> Unit,
    onNewRun: () -> Unit,
    onExitToMenu: () -> Unit
) {
    // Handle Android back button cleanly
    BackHandler {
        when (hud.phase) {
            GamePhase.PLAYING -> onPauseToggle()
            GamePhase.PAUSED -> onPauseToggle()
            else -> onExitToMenu()
        }
    }

    // Controlled 60Hz game loop driving only Canvas redraws via frameTick lambda
    var frameTick by remember { mutableLongStateOf(0L) }
    LaunchedEffect(Unit) {
        var lastNanos = 0L
        while (true) {
            withFrameNanos { nanos ->
                if (lastNanos != 0L) {
                    val dt = ((nanos - lastNanos) / 1_000_000_000f).coerceIn(0f, 0.05f)
                    onStepFrame(dt, nanos / 1_000_000L)
                }
                lastNanos = nanos
                frameTick++
            }
        }
    }

    // Desktop / hardware keyboard focus
    val focusRequester = remember { FocusRequester() }
    LaunchedEffect(hud.phase) {
        try {
            focusRequester.requestFocus()
        } catch (_: Exception) {
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(VoidBlack)
            .focusRequester(focusRequester)
            .focusable()
            .onPreviewKeyEvent { event ->
                val isDown = event.type == KeyEventType.KeyDown
                val isUp = event.type == KeyEventType.KeyUp
                when (event.key) {
                    Key.DirectionUp, Key.W -> {
                        if (isDown) onDirectionDown(Direction.UP)
                        if (isUp) onDirectionUp(Direction.UP)
                        true
                    }
                    Key.DirectionDown, Key.S -> {
                        if (isDown) onDirectionDown(Direction.DOWN)
                        if (isUp) onDirectionUp(Direction.DOWN)
                        true
                    }
                    Key.DirectionLeft, Key.A -> {
                        if (isDown) onDirectionDown(Direction.LEFT)
                        if (isUp) onDirectionUp(Direction.LEFT)
                        true
                    }
                    Key.DirectionRight, Key.D -> {
                        if (isDown) onDirectionDown(Direction.RIGHT)
                        if (isUp) onDirectionUp(Direction.RIGHT)
                        true
                    }
                    Key.Spacebar -> {
                        if (isDown) onDodge()
                        true
                    }
                    Key.ShiftLeft, Key.ShiftRight -> {
                        if (isDown) onParry()
                        true
                    }
                    Key.E -> {
                        if (isDown) onEstus()
                        true
                    }
                    Key.Escape, Key.P -> {
                        if (isDown) onPauseToggle()
                        true
                    }
                    else -> false
                }
            }
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
        ) {
            // Top Arcade HUD
            GameHudBar(
                hud = hud,
                devToolsEnabled = settings.devToolsEnabled,
                onPauseToggle = onPauseToggle,
                onSkipStageDev = onSkipStageDev
            )

            // Playable Maze Canvas — isolated from HUD recompositions
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(horizontal = 6.dp, vertical = 4.dp)
            ) {
                MazeCanvas(
                    simulation = simulation,
                    frameTick = { frameTick },
                    crtEnabled = settings.crtEnabled,
                    modifier = Modifier
                        .fillMaxSize()
                        .border(1.5.dp, CabinetBezel)
                        .testTag("maze_canvas")
                )

                // Brief section entry / retry banner near top of viewport
                hud.sectionBannerText?.let { banner ->
                    Surface(
                        color = DeepNavy.copy(alpha = 0.88f),
                        border = BorderStroke(1.dp, BrightGold.copy(alpha = 0.85f)),
                        shape = CutCornerShape(4.dp),
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .padding(top = 12.dp)
                            .testTag("section_banner")
                    ) {
                        Text(
                            text = banner,
                            style = MaterialTheme.typography.labelMedium,
                            color = BrightGold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 5.dp)
                        )
                    }
                }

                // Short dark fade transition curtain on stage entry / level retry
                if (hud.transitionAlpha > 0.01f) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(VoidBlack.copy(alpha = (hud.transitionAlpha * 0.85f).coerceIn(0f, 0.85f)))
                    )
                }
            }

            // Bottom Portrait Touch Control Deck
            ControlDeck(
                simulation = simulation,
                hud = hud,
                swapControls = settings.swapControls,
                onDirectionDown = onDirectionDown,
                onDirectionUp = onDirectionUp,
                onClearDirections = onClearDirections,
                onDodge = onDodge,
                onParry = onParry,
                onEstus = onEstus
            )
        }

        // Overlay: Paused
        if (hud.phase == GamePhase.PAUSED) {
            OverlayModal(
                title = stringResource(R.string.paused),
                titleColor = ElectricBlue,
                borderColor = ElectricBlue
            ) {
                Text(
                    text = "STAGE ${hud.stageNumber} · ${hud.stageName.uppercase()}",
                    style = MaterialTheme.typography.labelMedium,
                    color = AshText,
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(14.dp))
                ArcadeButton(
                    text = stringResource(R.string.btn_resume),
                    onClick = onPauseToggle,
                    accentColor = BrightGold,
                    textColor = BrightGold,
                    modifier = Modifier.testTag("pause_resume_button")
                )
                if (settings.devToolsEnabled) {
                    Spacer(modifier = Modifier.height(10.dp))
                    ArcadeButton(
                        text = "${stringResource(R.string.btn_next_stage)} → ${hud.nextStageName.uppercase()}",
                        onClick = onSkipStageDev,
                        accentColor = Crimson,
                        fillColor = CrimsonDark.copy(alpha = 0.6f),
                        textColor = BrightGold,
                        modifier = Modifier.testTag("pause_dev_skip_button")
                    )
                }
                Spacer(modifier = Modifier.height(10.dp))
                ArcadeButton(
                    text = stringResource(R.string.btn_main_menu),
                    onClick = onExitToMenu,
                    accentColor = SteelBorder,
                    textColor = AshText,
                    modifier = Modifier.testTag("pause_menu_button")
                )
            }
        }

        // Overlay: Stage Cleared
        if (hud.phase == GamePhase.STAGE_CLEAR) {
            OverlayModal(
                title = stringResource(R.string.stage_clear),
                titleColor = BrightGold,
                borderColor = BrightGold
            ) {
                Text(
                    text = "${hud.stageName.uppercase()} PURGED",
                    style = MaterialTheme.typography.titleMedium,
                    color = NeonCyan,
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "NEXT: STAGE ${hud.stageNumber + 1}\n${hud.nextStageName.uppercase()}",
                    style = MaterialTheme.typography.labelLarge,
                    color = BrightGold,
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "SOULS: ${hud.carriedSouls}  •  +1 ESTUS",
                    style = MaterialTheme.typography.labelSmall,
                    color = EstusGreen
                )
                Spacer(modifier = Modifier.height(16.dp))
                ArcadeButton(
                    text = "ENTER ${hud.nextStageName.uppercase()}",
                    onClick = onProceedNextStage,
                    accentColor = BrightGold,
                    fillColor = Color(0xFF1F1B0D),
                    textColor = BrightGold,
                    modifier = Modifier.testTag("stage_clear_next_button")
                )
            }
        }

        // Overlay: You Died
        if (hud.phase == GamePhase.DEAD) {
            OverlayModal(
                title = stringResource(R.string.you_died),
                titleColor = CrimsonBright,
                borderColor = Crimson
            ) {
                Text(
                    text = "FELL IN STAGE ${hud.stageNumber} · ${hud.stageName.uppercase()}",
                    style = MaterialTheme.typography.labelMedium,
                    color = AshText,
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = "SOULS LOST: ${hud.lastDeathSoulsLost}",
                    style = MaterialTheme.typography.labelMedium,
                    color = CrimsonBright
                )
                if (hud.lastDeathSoulsSaved > 0) {
                    Text(
                        text = "RING SAVED: +${hud.lastDeathSoulsSaved} BANKED",
                        style = MaterialTheme.typography.labelMedium,
                        color = BrightGold
                    )
                }
                Text(
                    text = "SCORE: ${hud.score}",
                    style = MaterialTheme.typography.labelMedium,
                    color = ElectricBlue
                )
                Spacer(modifier = Modifier.height(16.dp))
                ArcadeButton(
                    text = stringResource(R.string.btn_retry_level),
                    onClick = onRetryLevel,
                    accentColor = BrightGold,
                    textColor = BrightGold,
                    modifier = Modifier.testTag("death_retry_button")
                )
                Spacer(modifier = Modifier.height(10.dp))
                ArcadeButton(
                    text = stringResource(R.string.btn_main_menu),
                    onClick = onExitToMenu,
                    accentColor = SteelBorder,
                    textColor = AshText,
                    modifier = Modifier.testTag("death_menu_button")
                )
            }
        }
    }
}

@Composable
private fun GameHudBar(
    hud: HudSnapshot,
    devToolsEnabled: Boolean,
    onPauseToggle: () -> Unit,
    onSkipStageDev: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(DeepNavy)
            .border(width = 1.dp, color = CabinetBezel)
            .padding(horizontal = 10.dp, vertical = 6.dp)
    ) {
        // Row 1: Stage title + Souls + Dots + Pause (+ optional Dev Skip)
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                val cycleSuffix = if (hud.cycleNumber > 1) " +${hud.cycleNumber - 1}" else ""
                Text(
                    text = "S${hud.stageNumber}$cycleSuffix · ${hud.stageName.uppercase()}",
                    style = MaterialTheme.typography.titleMedium,
                    color = BrightGold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${hud.sectionName.uppercase()}  •  SOULS ${hud.carriedSouls}  •  ORBS ${hud.dotsRemaining}/${hud.dotsTotal}",
                    style = MaterialTheme.typography.labelSmall,
                    color = NeonCyan,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            if (devToolsEnabled) {
                IconButton(
                    onClick = onSkipStageDev,
                    modifier = Modifier.testTag("hud_dev_skip_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.SkipNext,
                        contentDescription = stringResource(R.string.btn_next_stage),
                        tint = CrimsonBright,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }

            IconButton(
                onClick = onPauseToggle,
                modifier = Modifier.testTag("hud_pause_button")
            ) {
                Icon(
                    imageVector = Icons.Filled.Pause,
                    contentDescription = stringResource(R.string.cd_pause),
                    tint = ElectricBlue,
                    modifier = Modifier.size(24.dp)
                )
            }
        }

        Spacer(modifier = Modifier.height(4.dp))

        // Row 2: HP Hearts + Stamina Bar + Estus + Ember Timer
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // Hearts
            Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                for (i in 0 until hud.maxHp) {
                    Icon(
                        imageVector = if (i < hud.hp) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
                        contentDescription = null,
                        tint = if (i < hud.hp) CrimsonBright else SteelBorder,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }

            // Stamina Bar
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(10.dp)
                    .background(VoidBlack)
                    .border(1.dp, SteelBorder)
            ) {
                val frac = (hud.stamina / hud.maxStamina).coerceIn(0f, 1f)
                Box(
                    modifier = Modifier
                        .fillMaxHeight()
                        .fillMaxWidth(frac)
                        .background(ElectricBlue)
                )
            }

            // Estus badge
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.LocalDrink,
                    contentDescription = null,
                    tint = if (hud.estus > 0) EstusGreen else SteelBorder,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = "${hud.estus}",
                    style = MaterialTheme.typography.labelMedium,
                    color = if (hud.estus > 0) EstusGreen else AshText
                )
            }

            // Remaining Power Pellets badge (exact count 0..2)
            Surface(
                color = if (hud.powerPelletsRemaining > 0) EmberAmber.copy(alpha = 0.16f) else VoidBlack,
                border = BorderStroke(1.dp, if (hud.powerPelletsRemaining > 0) EmberAmber else SteelBorder),
                shape = CutCornerShape(3.dp),
                modifier = Modifier.testTag("hud_power_pellets")
            ) {
                Text(
                    text = "PWR ${hud.powerPelletsRemaining}/2",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (hud.powerPelletsRemaining > 0) BrightGold else AshText,
                    modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp)
                )
            }
        }

        // Dedicated Power Pellet duration progress bar when active
        if (hud.emberRemaining > 0f) {
            Spacer(modifier = Modifier.height(5.dp))
            val denom = hud.emberMaxDuration.coerceAtLeast(0.1f)
            val powerFrac = (hud.emberRemaining / denom).coerceIn(0f, 1f)
            val isWarning = hud.emberRemaining <= 2.2f
            val barColor = if (isWarning) CrimsonBright else BrightGold
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("hud_power_duration_bar"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "POWER ${"%.1f".format(hud.emberRemaining)}s",
                    style = MaterialTheme.typography.labelSmall,
                    color = barColor,
                    maxLines = 1
                )
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(7.dp)
                        .background(VoidBlack)
                        .border(1.dp, barColor.copy(alpha = 0.85f))
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxHeight()
                            .fillMaxWidth(powerFrac)
                            .background(barColor)
                    )
                }
            }
        }
    }
}

@Composable
private fun ControlDeck(
    simulation: GameSimulation,
    hud: HudSnapshot,
    swapControls: Boolean,
    onDirectionDown: (Direction) -> Unit,
    onDirectionUp: (Direction) -> Unit,
    onClearDirections: () -> Unit,
    onDodge: () -> Unit,
    onParry: () -> Unit,
    onEstus: () -> Unit
) {
    val isPlaying = hud.phase == GamePhase.PLAYING

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(DeepNavy)
            .border(width = 1.dp, color = CabinetBezel)
            .padding(horizontal = 18.dp, vertical = 14.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        val joystick = @Composable {
            VirtualJoystick(
                enabled = isPlaying,
                currentDirProvider = { simulation.player.dir },
                canMoveProvider = { dir -> simulation.canMoveFromPlayerTile(dir) },
                onDirectionDown = onDirectionDown,
                onDirectionUp = onDirectionUp,
                onClear = onClearDirections
            )
        }
        val actions = @Composable {
            ActionCluster(
                hud = hud,
                onDodge = onDodge,
                onParry = onParry,
                onEstus = onEstus
            )
        }

        if (swapControls) {
            actions()
            joystick()
        } else {
            joystick()
            actions()
        }
    }
}

/**
 * Retro dark-arcade virtual joystick with:
 * - Circular dark navy/black base, thin electric-blue border, subtle blue radial glow
 * - Smooth spring-return thumbstick with illuminated cyan core
 * - Dead zone, 8-direction octant detection, and smart diagonal-to-cardinal grid mapping
 * - Independent pointerId tracking for rock-solid multi-touch alongside action buttons
 */
@Composable
private fun VirtualJoystick(
    enabled: Boolean,
    currentDirProvider: () -> Direction,
    canMoveProvider: (Direction) -> Boolean,
    onDirectionDown: (Direction) -> Unit,
    onDirectionUp: (Direction) -> Unit,
    onClear: () -> Unit
) {
    var targetNormX by remember { mutableFloatStateOf(0f) }
    var targetNormY by remember { mutableFloatStateOf(0f) }
    var activeOctant by remember { mutableStateOf(JoystickOctant.NEUTRAL) }
    var isTouched by remember { mutableStateOf(false) }

    val thumbX by animateFloatAsState(
        targetValue = targetNormX,
        animationSpec = if (isTouched) {
            spring(dampingRatio = 1f, stiffness = 2400f)
        } else {
            spring(dampingRatio = 0.65f, stiffness = Spring.StiffnessMedium)
        },
        label = "joystick_thumb_x"
    )
    val thumbY by animateFloatAsState(
        targetValue = targetNormY,
        animationSpec = if (isTouched) {
            spring(dampingRatio = 1f, stiffness = 2400f)
        } else {
            spring(dampingRatio = 0.65f, stiffness = Spring.StiffnessMedium)
        },
        label = "joystick_thumb_y"
    )

    // Ensure thumbstick and direction state always return to neutral when paused/ended
    LaunchedEffect(enabled) {
        if (!enabled) {
            targetNormX = 0f
            targetNormY = 0f
            activeOctant = JoystickOctant.NEUTRAL
            isTouched = false
            onClear()
        }
    }

    Box(
        modifier = Modifier
            .size(148.dp)
            .pointerInput(enabled) {
                if (!enabled) return@pointerInput
                awaitPointerEventScope {
                    var trackedPointerId: PointerId? = null
                    var currentGridDir: Direction? = null

                    while (true) {
                        val event = awaitPointerEvent()
                        val changes = event.changes

                        if (trackedPointerId == null) {
                            val newDown = changes.firstOrNull { it.pressed && !it.previousPressed }
                            if (newDown != null) {
                                trackedPointerId = newDown.id
                                isTouched = true
                            }
                        }

                        val activeChange = trackedPointerId?.let { id ->
                            changes.firstOrNull { it.id == id }
                        }

                        if (activeChange == null || !activeChange.pressed) {
                            if (trackedPointerId != null) {
                                currentGridDir?.let { onDirectionUp(it) }
                                currentGridDir = null
                                trackedPointerId = null
                                targetNormX = 0f
                                targetNormY = 0f
                                activeOctant = JoystickOctant.NEUTRAL
                                isTouched = false
                                onClear()
                            }
                        } else {
                            activeChange.consume()
                            val cx = size.width / 2f
                            val cy = size.height / 2f
                            val maxTravel = minOf(size.width, size.height) * 0.33f
                            val dx = activeChange.position.x - cx
                            val dy = activeChange.position.y - cy

                            val reading = JoystickInput.resolve(
                                dx = dx,
                                dy = dy,
                                maxRadius = maxTravel,
                                deadZoneFraction = JoystickInput.DEFAULT_DEAD_ZONE,
                                currentDir = currentDirProvider(),
                                canMove = canMoveProvider
                            )

                            targetNormX = reading.normalizedX
                            targetNormY = reading.normalizedY
                            activeOctant = reading.octant

                            val nextDir = reading.gridDirection
                            if (nextDir != currentGridDir) {
                                currentGridDir?.let { onDirectionUp(it) }
                                if (nextDir != null) {
                                    onDirectionDown(nextDir)
                                } else {
                                    onClear()
                                }
                                currentGridDir = nextDir
                            }
                        }
                    }
                }
            }
            .testTag("virtual_joystick"),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val center = Offset(size.width / 2f, size.height / 2f)
            val baseRadius = size.minDimension * 0.46f
            val maxTravel = size.minDimension * 0.31f
            val knobRadius = size.minDimension * 0.19f

            // Subtle ambient electric-blue outer glow
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        ElectricBlue.copy(alpha = if (isTouched) 0.24f else 0.11f),
                        Color.Transparent
                    ),
                    center = center,
                    radius = size.minDimension * 0.52f
                ),
                radius = size.minDimension * 0.52f,
                center = center
            )

            // Dark navy/black circular joystick base
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        Color(0xFF0E1730),
                        Color(0xFF060A16)
                    ),
                    center = center,
                    radius = baseRadius
                ),
                radius = baseRadius,
                center = center
            )

            // Thin electric-blue border ring
            drawCircle(
                color = if (isTouched) NeonCyan else ElectricBlue.copy(alpha = 0.72f),
                radius = baseRadius,
                center = center,
                style = Stroke(width = if (isTouched) 2.5.dp.toPx() else 1.75.dp.toPx())
            )

            // Subtle dead-zone inner ring
            drawCircle(
                color = ElectricBlue.copy(alpha = 0.18f),
                radius = maxTravel * JoystickInput.DEFAULT_DEAD_ZONE * 1.45f,
                center = center,
                style = Stroke(width = 1.dp.toPx())
            )

            // Crisp 8-direction tick marks along inner bezel
            val tickAngles = listOf(0, 45, 90, 135, 180, 225, 270, 315)
            val tickOctants = listOf(
                JoystickOctant.E, JoystickOctant.SE, JoystickOctant.S, JoystickOctant.SW,
                JoystickOctant.W, JoystickOctant.NW, JoystickOctant.N, JoystickOctant.NE
            )
            tickAngles.forEachIndexed { idx, deg ->
                val rad = deg * PI / 180.0
                val isCardinal = deg % 90 == 0
                val inner = baseRadius - (if (isCardinal) 10.dp.toPx() else 6.dp.toPx())
                val outer = baseRadius - 2.5.dp.toPx()
                val lit = activeOctant == tickOctants[idx]
                drawLine(
                    color = when {
                        lit -> NeonCyan
                        isCardinal -> ElectricBlue.copy(alpha = 0.55f)
                        else -> ElectricBlue.copy(alpha = 0.25f)
                    },
                    start = Offset(
                        center.x + (cos(rad) * inner).toFloat(),
                        center.y + (sin(rad) * inner).toFloat()
                    ),
                    end = Offset(
                        center.x + (cos(rad) * outer).toFloat(),
                        center.y + (sin(rad) * outer).toFloat()
                    ),
                    strokeWidth = if (lit) 3.dp.toPx() else if (isCardinal) 2.dp.toPx() else 1.25.dp.toPx()
                )
            }

            // Small illuminated center marker underneath the stick
            drawCircle(
                color = NeonCyan.copy(alpha = 0.35f),
                radius = 4.dp.toPx(),
                center = center
            )

            // Circular thumbstick knob
            val knobCenter = Offset(
                center.x + thumbX * maxTravel,
                center.y + thumbY * maxTravel
            )

            // Knob drop glow
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        NeonCyan.copy(alpha = if (isTouched) 0.42f else 0.16f),
                        Color.Transparent
                    ),
                    center = knobCenter,
                    radius = knobRadius * 1.45f
                ),
                radius = knobRadius * 1.45f,
                center = knobCenter
            )

            // Knob dark metallic fill
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        Color(0xFF1D2D52),
                        Color(0xFF0A1022)
                    ),
                    center = Offset(knobCenter.x - knobRadius * 0.2f, knobCenter.y - knobRadius * 0.2f),
                    radius = knobRadius * 1.15f
                ),
                radius = knobRadius,
                center = knobCenter
            )

            // Knob electric-blue rim
            drawCircle(
                color = if (isTouched) NeonCyan else ElectricBlue.copy(alpha = 0.9f),
                radius = knobRadius,
                center = knobCenter,
                style = Stroke(width = 2.dp.toPx())
            )

            // Small illuminated cyan center dot on thumbstick
            drawCircle(
                color = if (isTouched) Color.White else NeonCyan,
                radius = knobRadius * 0.24f,
                center = knobCenter
            )
            drawCircle(
                color = ElectricBlue.copy(alpha = 0.4f),
                radius = knobRadius * 0.44f,
                center = knobCenter,
                style = Stroke(width = 1.dp.toPx())
            )
        }
    }
}

@Composable
private fun ActionCluster(
    hud: HudSnapshot,
    onDodge: () -> Unit,
    onParry: () -> Unit,
    onEstus: () -> Unit
) {
    val canEstus = hud.estus > 0 && hud.hp < hud.maxHp && hud.phase == GamePhase.PLAYING
    val isPlaying = hud.phase == GamePhase.PLAYING

    Column(
        verticalArrangement = Arrangement.spacedBy(10.dp),
        horizontalAlignment = Alignment.End
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            ArcadeActionPad(
                label = stringResource(R.string.btn_dodge),
                icon = Icons.Filled.Bolt,
                contentDescription = stringResource(R.string.cd_dodge),
                accent = ElectricBlue,
                fill = Color(0xFF0B1C34).copy(alpha = 0.88f),
                enabled = isPlaying && hud.canDodge,
                cooldownFrac = hud.dodgeCooldownFrac,
                widthDp = 78,
                heightDp = 76,
                onTrigger = onDodge,
                modifier = Modifier.testTag("btn_dodge")
            )
            ArcadeActionPad(
                label = stringResource(R.string.btn_parry),
                icon = Icons.Filled.Shield,
                contentDescription = stringResource(R.string.cd_parry),
                accent = BrightGold,
                fill = Color(0xFF241D0B).copy(alpha = 0.88f),
                enabled = isPlaying && hud.canParry,
                cooldownFrac = hud.parryCooldownFrac,
                widthDp = 78,
                heightDp = 76,
                onTrigger = onParry,
                modifier = Modifier.testTag("btn_parry")
            )
        }
        ArcadeActionPad(
            label = "${stringResource(R.string.btn_estus)} · ${hud.estus}",
            icon = Icons.Filled.LocalDrink,
            contentDescription = stringResource(R.string.cd_estus),
            accent = EstusGreen,
            fill = Color(0xFF0B241C).copy(alpha = 0.88f),
            enabled = canEstus,
            cooldownFrac = 0f,
            widthDp = 166,
            heightDp = 56,
            horizontalLayout = true,
            onTrigger = onEstus,
            modifier = Modifier.testTag("btn_estus")
        )
    }
}

/**
 * Polished rounded-square arcade controller button:
 * - Independent pointerId tracking (simultaneous multi-touch with joystick!)
 * - Fires strictly ONCE per press down (never repeats while held)
 * - Subtle outer glow on press + visual cooldown sweep + disabled state
 */
@Composable
private fun ArcadeActionPad(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    contentDescription: String,
    accent: Color,
    fill: Color,
    enabled: Boolean,
    cooldownFrac: Float,
    onTrigger: () -> Unit,
    modifier: Modifier = Modifier,
    widthDp: Int = 78,
    heightDp: Int = 76,
    horizontalLayout: Boolean = false
) {
    val shape = RoundedCornerShape(18.dp)
    var isPressed by remember { mutableStateOf(false) }

    val borderColor = when {
        !enabled -> SteelBorder.copy(alpha = 0.45f)
        isPressed -> Color.White
        else -> accent.copy(alpha = 0.9f)
    }
    val surfaceColor = when {
        !enabled -> DeepNavy.copy(alpha = 0.72f)
        isPressed -> accent.copy(alpha = 0.28f)
        else -> fill
    }
    val contentTint = when {
        !enabled -> SteelBorder
        isPressed -> Color.White
        else -> accent
    }

    Box(
        modifier = modifier
            .width(widthDp.dp)
            .height(heightDp.dp)
            .clip(shape)
            .background(
                brush = if (isPressed && enabled) {
                    Brush.radialGradient(
                        colors = listOf(accent.copy(alpha = 0.35f), surfaceColor)
                    )
                } else {
                    Brush.verticalGradient(
                        colors = listOf(surfaceColor, surfaceColor.copy(alpha = 0.92f))
                    )
                },
                shape = shape
            )
            .border(
                width = if (isPressed && enabled) 2.5.dp else 1.75.dp,
                color = borderColor,
                shape = shape
            )
            .pointerInput(enabled) {
                awaitPointerEventScope {
                    var activeId: PointerId? = null
                    while (true) {
                        val event = awaitPointerEvent()
                        if (activeId == null) {
                            val down = event.changes.firstOrNull { it.pressed && !it.previousPressed }
                            if (down != null) {
                                down.consume()
                                activeId = down.id
                                isPressed = true
                                if (enabled) {
                                    onTrigger()
                                }
                            }
                        } else {
                            val tracked = event.changes.firstOrNull { it.id == activeId }
                            if (tracked == null || !tracked.pressed) {
                                activeId = null
                                isPressed = false
                            } else {
                                tracked.consume()
                            }
                        }
                    }
                }
            },
        contentAlignment = Alignment.Center
    ) {
        // Vertical cooldown sweep overlay when cooling down
        if (cooldownFrac > 0.01f) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .fillMaxHeight(cooldownFrac.coerceIn(0f, 1f))
                    .align(Alignment.BottomCenter)
                    .background(VoidBlack.copy(alpha = 0.58f))
            )
        }

        if (horizontalLayout) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = contentDescription,
                    tint = contentTint,
                    modifier = Modifier.size(22.dp)
                )
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelMedium,
                    color = contentTint,
                    maxLines = 1
                )
            }
        } else {
            Column(
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = contentDescription,
                    tint = contentTint,
                    modifier = Modifier.size(26.dp)
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    color = contentTint,
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
private fun OverlayModal(
    title: String,
    titleColor: Color,
    borderColor: Color,
    content: @Composable () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(VoidBlack.copy(alpha = 0.80f)),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.86f),
            color = CryptSlate,
            shape = CutCornerShape(8.dp),
            border = BorderStroke(2.5.dp, borderColor)
        ) {
            Column(
                modifier = Modifier.padding(22.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.displayMedium,
                    color = titleColor,
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(14.dp))
                content()
            }
        }
    }
}
