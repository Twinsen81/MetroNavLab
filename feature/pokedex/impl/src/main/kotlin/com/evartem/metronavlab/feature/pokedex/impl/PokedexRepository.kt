package com.evartem.metronavlab.feature.pokedex.impl

import com.evartem.metronavlab.core.network.PokeApiService
import com.evartem.metronavlab.core.network.dto.PokemonDto
import dev.zacsweers.metro.Inject

/**
 * Data layer for the Pokédex feature: owns the network calls and the DTO-to-domain mapping so the
 * view models depend only on domain models, not on Retrofit or the wire format.
 */
@Inject
class PokedexRepository(
    private val pokeApiService: PokeApiService,
) {
    suspend fun getPokemonList(): List<PokedexListItem> =
        pokeApiService.getPokemonList(limit = 20, offset = 0).results.mapIndexed { index, res ->
            val id = index + 1
            PokedexListItem(
                id = id,
                name = res.name.replaceFirstChar { it.uppercase() },
                spriteUrl = "https://raw.githubusercontent.com/PokeAPI/sprites/master/sprites/pokemon/$id.png",
            )
        }

    suspend fun getPokemon(id: Int): PokemonDetail = pokeApiService.getPokemon(id).toDomain()
}

private fun PokemonDto.toDomain(): PokemonDetail =
    PokemonDetail(
        id = id,
        name = name.replaceFirstChar { it.uppercase() },
        artworkUrl = sprites.other?.officialArtwork?.frontDefault,
        types = types.sortedBy { it.slot }.map { it.type.name },
        stats = stats.associate { it.stat.name to it.baseStat },
    )
