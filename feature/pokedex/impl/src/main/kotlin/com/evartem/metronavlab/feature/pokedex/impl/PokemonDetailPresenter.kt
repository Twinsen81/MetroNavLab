package com.evartem.metronavlab.feature.pokedex.impl

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.evartem.metronavlab.core.network.PokeApiService
import com.evartem.metronavlab.core.network.dto.PokemonDto
import dev.zacsweers.metro.Assisted
import dev.zacsweers.metro.AssistedFactory
import dev.zacsweers.metro.AssistedInject

class PokemonDetailPresenter @AssistedInject constructor(
    @Assisted private val pokemonId: Int,
    private val pokeApiService: PokeApiService,
) {
    data class PokemonDetail(
        val id: Int,
        val name: String,
        val artworkUrl: String?,
        val types: List<String>,
        val stats: Map<String, Int>,
    )

    sealed interface State {
        data object Loading : State
        data class Success(val pokemon: PokemonDetail) : State
        data class Error(val message: String) : State
    }

    var state: State by mutableStateOf(State.Loading)
        private set

    suspend fun load() {
        state = State.Loading
        runCatching { pokeApiService.getPokemon(pokemonId) }
            .onSuccess { dto -> state = State.Success(dto.toDomain()) }
            .onFailure { state = State.Error(it.message ?: it::class.simpleName ?: "Unknown error") }
    }

    @AssistedFactory
    interface Factory {
        fun create(pokemonId: Int): PokemonDetailPresenter
    }
}

private fun PokemonDto.toDomain(): PokemonDetailPresenter.PokemonDetail =
    PokemonDetailPresenter.PokemonDetail(
        id = id,
        name = name.replaceFirstChar { it.uppercase() },
        artworkUrl = sprites.other?.officialArtwork?.frontDefault,
        types = types.sortedBy { it.slot }.map { it.type.name },
        stats = stats.associate { it.stat.name to it.baseStat },
    )
