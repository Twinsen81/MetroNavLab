package com.evartem.metronavlab.feature.evolution.impl

import com.evartem.metronavlab.core.ui.mvi.Action
import com.evartem.metronavlab.core.ui.mvi.UIAction

sealed interface EvolutionChainAction : Action

sealed interface EvolutionChainUIAction : EvolutionChainAction, UIAction {
    data object BackTapped : EvolutionChainUIAction
}

