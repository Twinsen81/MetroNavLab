package com.evartem.metronavlab.feature.pokedex.impl

import com.evartem.metronavlab.core.ui.mvi.Action
import com.evartem.metronavlab.core.ui.mvi.UIAction

sealed interface PokemonDetailAction : Action

sealed interface PokemonDetailUIAction : PokemonDetailAction, UIAction {
    data object LoadRequested : PokemonDetailUIAction
    data object RetryTapped : PokemonDetailUIAction
    data object BackTapped : PokemonDetailUIAction
    data class OpenMoveTapped(val moveId: Int) : PokemonDetailUIAction
    data class OpenTypeTapped(val typeId: Int) : PokemonDetailUIAction
    data class OpenEvolutionTapped(val speciesId: Int) : PokemonDetailUIAction
}

internal sealed interface PokemonDetailInternalAction : PokemonDetailAction {
    data class LoadSucceeded(val pokemon: PokemonDetail) : PokemonDetailInternalAction
    data class LoadFailed(val message: String) : PokemonDetailInternalAction
}
