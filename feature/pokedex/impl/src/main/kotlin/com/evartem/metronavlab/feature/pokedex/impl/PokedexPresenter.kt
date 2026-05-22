package com.evartem.metronavlab.feature.pokedex.impl

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.evartem.metronavlab.core.navigation.AppScope
import com.evartem.metronavlab.core.network.PokeApiService
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn

@SingleIn(AppScope::class)
@Inject
class PokedexPresenter(
    private val pokeApiService: PokeApiService,
) {
    data class PokemonListItem(
        val id: Int,
        val name: String,
        val spriteUrl: String,
    )

    sealed interface State {
        data object Loading : State
        data class Success(val items: List<PokemonListItem>) : State
        data class Error(val message: String) : State
    }

    var state: State by mutableStateOf(State.Loading)
        private set

    suspend fun load() {
        state = State.Loading
        runCatching {
            pokeApiService.getPokemonList(limit = 20, offset = 0).results
        }.onSuccess { results ->
            state = State.Success(
                results.mapIndexed { index, res ->
                    val id = index + 1
                    PokemonListItem(
                        id = id,
                        name = res.name.replaceFirstChar { it.uppercase() },
                        spriteUrl = "https://raw.githubusercontent.com/PokeAPI/sprites/master/sprites/pokemon/$id.png",
                    )
                }
            )
        }.onFailure { t ->
            state = State.Error(t.message ?: t::class.simpleName ?: "Unknown error")
        }
    }
}
