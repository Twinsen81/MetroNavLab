package com.evartem.metronavlab.feature.pokedex.impl

import com.evartem.metronavlab.core.ui.mvi.Effect
import com.evartem.metronavlab.core.ui.mvi.UIEffect

sealed interface PokedexListEffect : Effect

internal sealed interface PokedexListUIEffect : PokedexListEffect, UIEffect {
    data class NavigateToDetail(val pokemonId: Int) : PokedexListUIEffect
}

internal sealed interface PokedexListInternalEffect : PokedexListEffect {
    data object LoadList : PokedexListInternalEffect
}
