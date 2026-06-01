package com.evartem.metronavlab.feature.moves.impl

import com.evartem.metronavlab.core.ui.mvi.Effect
import com.evartem.metronavlab.core.ui.mvi.UIEffect

sealed interface MoveDetailEffect : Effect

internal sealed interface MoveDetailUIEffect : MoveDetailEffect, UIEffect {
    data object NavigateBack : MoveDetailUIEffect
    data class NavigateToPokemon(val pokemonId: Int) : MoveDetailUIEffect
}

