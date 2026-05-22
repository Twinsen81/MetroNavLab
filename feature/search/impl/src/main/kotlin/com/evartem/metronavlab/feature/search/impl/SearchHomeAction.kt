package com.evartem.metronavlab.feature.search.impl

import com.evartem.metronavlab.core.ui.mvi.Action
import com.evartem.metronavlab.core.ui.mvi.UIAction

sealed interface SearchHomeAction : Action

sealed interface SearchHomeUIAction : SearchHomeAction, UIAction {
    data class FindPokemonTapped(val pokemonId: Int) : SearchHomeUIAction
    data class FindMoveTapped(val moveId: Int) : SearchHomeUIAction
    data class FindTypeTapped(val typeId: Int) : SearchHomeUIAction
}

