package com.evartem.metronavlab.feature.pokedex.impl

import com.evartem.metronavlab.core.ui.mvi.Effect
import com.evartem.metronavlab.core.ui.mvi.UIEffect

sealed interface PokemonDetailEffect : Effect

sealed interface PokemonDetailUIEffect : PokemonDetailEffect, UIEffect {
    data object NavigateBack : PokemonDetailUIEffect
    data class NavigateToMove(val moveId: Int) : PokemonDetailUIEffect
    data class NavigateToType(val typeId: Int) : PokemonDetailUIEffect
    data class NavigateToEvolution(val speciesId: Int) : PokemonDetailUIEffect
}

sealed interface PokemonDetailInternalEffect : PokemonDetailEffect {
    data object LoadDetail : PokemonDetailInternalEffect
}
