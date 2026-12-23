package com.silentbreath.app

import androidx.navigation3.runtime.NavKey
import kotlinx.serialization.Serializable

@Serializable data object LibraryNavKey : NavKey
@Serializable data object BuilderNavKey : NavKey
@Serializable data object PlayerNavKey : NavKey
@Serializable data object RoutinesNavKey : NavKey
@Serializable data object CompleteNavKey : NavKey
@Serializable data object SoundMixerNavKey : NavKey
@Serializable data object VisualSettingsNavKey : NavKey
@Serializable data class PracticeEditorNavKey(
    val practiceId: String? = null,
    val duplicateFromId: String? = null
) : NavKey
