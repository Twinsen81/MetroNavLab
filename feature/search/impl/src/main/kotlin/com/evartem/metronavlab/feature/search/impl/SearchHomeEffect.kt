package com.evartem.metronavlab.feature.search.impl

import com.evartem.metronavlab.core.ui.mvi.Effect
import com.evartem.metronavlab.core.ui.mvi.UIEffect

sealed interface SearchHomeEffect : Effect

internal sealed interface SearchHomeUIEffect : SearchHomeEffect, UIEffect {
    data class NavigateToPokemon(val pokemonId: Int) : SearchHomeUIEffect
    data class NavigateToMove(val moveId: Int) : SearchHomeUIEffect
    data class NavigateToType(val typeId: Int) : SearchHomeUIEffect
}

