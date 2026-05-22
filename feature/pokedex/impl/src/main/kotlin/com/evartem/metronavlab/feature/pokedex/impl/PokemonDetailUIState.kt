package com.evartem.metronavlab.feature.pokedex.impl

sealed interface PokemonDetailUIState {
    data object Loading : PokemonDetailUIState
    data class Success(val pokemon: PokemonDetail) : PokemonDetailUIState
    data class Error(val message: String) : PokemonDetailUIState
}
