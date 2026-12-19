package com.example

import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ui.AppScreen
import com.example.ui.PacSoulsViewModel
import com.example.ui.screens.BestiaryScreen
import com.example.ui.screens.MainMenuScreen
import com.example.ui.screens.PlayScreen
import com.example.ui.screens.RelicsScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.theme.PacSoulsTheme

class MainActivity : ComponentActivity() {
    private val viewModel: PacSoulsViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        setContent {
            PacSoulsTheme {
                val screen by viewModel.screen.collectAsStateWithLifecycle()
                val progress by viewModel.progress.collectAsStateWithLifecycle()
                val hud by viewModel.hud.collectAsStateWithLifecycle()

                when (screen) {
                    AppScreen.MAIN_MENU -> MainMenuScreen(
                        progress = progress,
                        onContinue = viewModel::continueRun,
                        onNewRun = viewModel::startNewRun,
                        onBestiary = viewModel::openBestiary,
                        onRelics = viewModel::openRelics,
                        onSettings = viewModel::openSettings,
                        onSecretDevToggle = {
                            val enabled = viewModel.toggleDevModeFromTitleTap()
                            val msg = if (enabled) "DEV STAGE SKIP ENABLED" else "DEV STAGE SKIP HIDDEN"
                            Toast.makeText(this, msg, Toast.LENGTH_SHORT).show()
                        }
                    )

                    AppScreen.PLAY -> PlayScreen(
                        simulation = viewModel.simulation,
                        hud = hud,
                        settings = progress.settings,
                        onStepFrame = viewModel::stepSimulation,
                        onDirectionDown = viewModel::onDirectionDown,
                        onDirectionUp = viewModel::onDirectionUp,
                        onClearDirections = viewModel::clearDirections,
                        onDodge = viewModel::onDodge,
                        onParry = viewModel::onParry,
                        onEstus = viewModel::onEstus,
                        onPauseToggle = viewModel::togglePause,
                        onProceedNextStage = viewModel::proceedToNextStage,
                        onSkipStageDev = viewModel::skipStageForDev,
                        onRetryLevel = viewModel::retryCurrentLevel,
                        onNewRun = viewModel::startNewRun,
                        onExitToMenu = viewModel::openMainMenu
                    )

                    AppScreen.BESTIARY -> BestiaryScreen(
                        progress = progress,
                        onBack = viewModel::openMainMenu
                    )

                    AppScreen.RELICS -> RelicsScreen(
                        progress = progress,
                        onBuyRelic = viewModel::buyRelic,
                        onEquipSlot = viewModel::equipRelicInSlot,
                        onUnequipSlot = viewModel::unequipSlot,
                        onBack = viewModel::openMainMenu
                    )

                    AppScreen.SETTINGS -> SettingsScreen(
                        progress = progress,
                        onUpdateSettings = viewModel::updateSettings,
                        onResetProgress = viewModel::resetAllProgress,
                        onBack = viewModel::openMainMenu
                    )
                }
            }
        }
    }

    override fun onPause() {
        super.onPause()
        viewModel.pauseIfPlaying()
    }
}
