package com.evartem.metronavlab.feature.types.impl

import com.evartem.metronavlab.core.ui.mvi.Action
import com.evartem.metronavlab.core.ui.mvi.UIAction

sealed interface TypeDetailAction : Action

sealed interface TypeDetailUIAction : TypeDetailAction, UIAction {
    data object BackTapped : TypeDetailUIAction
    data class OpenPokemonTapped(val pokemonId: Int) : TypeDetailUIAction
}

