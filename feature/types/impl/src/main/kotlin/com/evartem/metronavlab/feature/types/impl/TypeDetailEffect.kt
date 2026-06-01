package com.evartem.metronavlab.feature.types.impl

import com.evartem.metronavlab.core.ui.mvi.Effect
import com.evartem.metronavlab.core.ui.mvi.UIEffect

sealed interface TypeDetailEffect : Effect

internal sealed interface TypeDetailUIEffect : TypeDetailEffect, UIEffect {
    data object NavigateBack : TypeDetailUIEffect
    data class NavigateToPokemon(val pokemonId: Int) : TypeDetailUIEffect
}

