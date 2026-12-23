package com.silentbreath.app

import androidx.compose.runtime.Composable
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.runtime.rememberNavBackStack
import androidx.navigation3.ui.NavDisplay
import com.silentbreath.app.ui.SilentBreathViewModel
import com.silentbreath.app.ui.screens.BuilderScreen
import com.silentbreath.app.ui.screens.CompleteScreen
import com.silentbreath.app.ui.screens.LibraryScreen
import com.silentbreath.app.ui.screens.PlayerScreen
import com.silentbreath.app.ui.screens.PracticeEditorScreen
import com.silentbreath.app.ui.screens.RoutinesScreen
import com.silentbreath.app.ui.screens.SoundMixerScreen
import com.silentbreath.app.ui.screens.VisualSettingsScreen

@Composable
fun MainNavigation() {
    val backStack = rememberNavBackStack(LibraryNavKey)
    val viewModel: SilentBreathViewModel = viewModel()

    NavDisplay(
        backStack = backStack,
        onBack = {
            if (backStack.size > 1) {
                if (backStack.lastOrNull() is PlayerNavKey) {
                    viewModel.stopSessionOnExit()
                }
                backStack.removeLastOrNull()
            }
        },
        entryProvider = entryProvider {
            entry<LibraryNavKey> {
                LibraryScreen(
                    viewModel = viewModel,
                    onNavigateToBuilder = { backStack.add(BuilderNavKey) },
                    onNavigateToRoutines = { backStack.add(RoutinesNavKey) },
                    onNavigateToStats = { backStack.add(CompleteNavKey) },
                    onNavigateToSoundMixer = { backStack.add(SoundMixerNavKey) },
                    onNavigateToVisuals = { backStack.add(VisualSettingsNavKey) },
                    onNavigateToCreatePractice = { backStack.add(PracticeEditorNavKey()) },
                    onNavigateToEditPractice = { id ->
                        backStack.add(PracticeEditorNavKey(practiceId = id))
                    },
                    onNavigateToDuplicatePractice = { id ->
                        backStack.add(PracticeEditorNavKey(duplicateFromId = id))
                    }
                )
            }
            entry<BuilderNavKey> {
                BuilderScreen(
                    viewModel = viewModel,
                    onNavigateBack = { backStack.removeLastOrNull() },
                    onStartSession = { backStack.add(PlayerNavKey) },
                    onNavigateToSoundMixer = { backStack.add(SoundMixerNavKey) }
                )
            }
            entry<PlayerNavKey> {
                PlayerScreen(
                    viewModel = viewModel,
                    onNavigateBack = {
                        viewModel.stopSessionOnExit()
                        backStack.removeLastOrNull()
                    },
                    onSessionComplete = {
                        backStack.removeLastOrNull()
                        backStack.add(CompleteNavKey)
                    },
                    onNavigateToSoundMixer = { backStack.add(SoundMixerNavKey) }
                )
            }
            entry<RoutinesNavKey> {
                RoutinesScreen(
                    viewModel = viewModel,
                    onNavigateToLibrary = {
                        while (backStack.size > 1) {
                            backStack.removeLastOrNull()
                        }
                    },
                    onNavigateToBuilder = { backStack.add(BuilderNavKey) },
                    onNavigateToStats = { backStack.add(CompleteNavKey) },
                    onStartRoutine = { backStack.add(PlayerNavKey) }
                )
            }
            entry<CompleteNavKey> {
                CompleteScreen(
                    viewModel = viewModel,
                    onReturnToLibrary = {
                        while (backStack.size > 1) {
                            backStack.removeLastOrNull()
                        }
                    },
                    onNavigateToRoutines = {
                        while (backStack.size > 1) {
                            backStack.removeLastOrNull()
                        }
                        backStack.add(RoutinesNavKey)
                    }
                )
            }
            entry<SoundMixerNavKey> {
                SoundMixerScreen(
                    viewModel = viewModel,
                    onNavigateBack = { backStack.removeLastOrNull() }
                )
            }
            entry<VisualSettingsNavKey> {
                VisualSettingsScreen(
                    viewModel = viewModel,
                    onNavigateBack = { backStack.removeLastOrNull() }
                )
            }
            entry<PracticeEditorNavKey> { key ->
                PracticeEditorScreen(
                    viewModel = viewModel,
                    practiceId = key.practiceId,
                    duplicateFromId = key.duplicateFromId,
                    onNavigateBack = { backStack.removeLastOrNull() },
                    onStartTestSession = { backStack.add(PlayerNavKey) }
                )
            }
        }
    )
}
