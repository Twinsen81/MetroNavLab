package com.evartem.metronavlab.feature.pokedex.impl

import com.evartem.metronavlab.core.ui.mvi.Action
import com.evartem.metronavlab.core.ui.mvi.UIAction

sealed interface PokedexListAction : Action

sealed interface PokedexListUIAction : PokedexListAction, UIAction {
    data object LoadRequested : PokedexListUIAction
    data class RowTapped(val pokemonId: Int) : PokedexListUIAction
    data object RetryTapped : PokedexListUIAction
}

internal sealed interface PokedexListInternalAction : PokedexListAction {
    data class LoadSucceeded(val items: List<PokedexListItem>) : PokedexListInternalAction
    data class LoadFailed(val message: String) : PokedexListInternalAction
}
