package com.evartem.metronavlab

import com.evartem.metronavlab.core.network.PokeApiService
import dev.zacsweers.metro.Inject

@Inject
class HomePresenter(
    private val pokeApiService: PokeApiService,
) {
    suspend fun firstPokemonName(): String? =
        pokeApiService.getPokemonList(limit = 1).results.firstOrNull()?.name
}
