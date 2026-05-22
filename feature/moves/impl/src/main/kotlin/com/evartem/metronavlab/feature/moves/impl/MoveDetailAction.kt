package com.evartem.metronavlab.feature.moves.impl

import com.evartem.metronavlab.core.ui.mvi.Action
import com.evartem.metronavlab.core.ui.mvi.UIAction

sealed interface MoveDetailAction : Action

sealed interface MoveDetailUIAction : MoveDetailAction, UIAction {
    data object BackTapped : MoveDetailUIAction
    data class OpenPokemonTapped(val pokemonId: Int) : MoveDetailUIAction
}

