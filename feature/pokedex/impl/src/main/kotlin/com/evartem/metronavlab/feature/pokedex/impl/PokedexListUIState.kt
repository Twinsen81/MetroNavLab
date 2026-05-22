package com.evartem.metronavlab.feature.pokedex.impl

sealed interface PokedexListUIState {
    data object Loading : PokedexListUIState
    data class Success(val items: List<PokedexListItem>) : PokedexListUIState
    data class Error(val message: String) : PokedexListUIState
}
