package com.evartem.metronavlab.feature.pokedex.impl

data class PokemonDetail(
    val id: Int,
    val name: String,
    val artworkUrl: String?,
    val types: List<String>,
    val stats: Map<String, Int>,
)
