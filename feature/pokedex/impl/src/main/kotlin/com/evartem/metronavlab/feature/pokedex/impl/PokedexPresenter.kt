package com.evartem.metronavlab.feature.pokedex.impl

import com.evartem.metronavlab.core.network.PokeApiService
import dev.zacsweers.metro.Inject

@Inject
class PokedexPresenter(
    private val pokeApiService: PokeApiService,
) {
    suspend fun firstPokemonName(): String? =
        pokeApiService.getPokemonList(limit = 1).results.firstOrNull()?.name
}
