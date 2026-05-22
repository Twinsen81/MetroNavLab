package com.evartem.metronavlab.feature.pokedex.impl

import androidx.lifecycle.viewModelScope
import com.evartem.metronavlab.core.network.PokeApiService
import com.evartem.metronavlab.core.network.dto.PokemonDto
import com.evartem.metronavlab.core.ui.mvi.BaseViewModel
import com.evartem.metronavlab.core.ui.mvi.CoreLogger
import com.evartem.metronavlab.core.ui.mvi.MviConfig
import com.evartem.metronavlab.core.ui.mvi.ReduceResult
import com.evartem.metronavlab.core.ui.mvi.uiEffectInInternalLayerError
import dev.zacsweers.metro.Assisted
import dev.zacsweers.metro.AssistedFactory
import dev.zacsweers.metro.AssistedInject
import kotlinx.coroutines.launch

@AssistedInject
class PokemonDetailViewModel(
    doLogger: CoreLogger,
    mviConfig: MviConfig,
    @Assisted private val pokemonId: Int,
    private val pokeApiService: PokeApiService,
) : BaseViewModel<PokemonDetailUIState, PokemonDetailUIState, PokemonDetailEffect, PokemonDetailAction, PokemonDetailUIAction>(
    doLogger = doLogger,
    mviConfig = mviConfig,
    initialState = PokemonDetailUIState.Loading,
) {
    init {
        setupActionFlows()
    }

    override fun reduce(currentState: PokemonDetailUIState, action: PokemonDetailAction): PokemonDetailRResult =
        when (action) {
            PokemonDetailUIAction.LoadRequested -> when (currentState) {
                PokemonDetailUIState.Loading -> currentState.resultWithEffect(PokemonDetailInternalEffect.LoadDetail)
                else -> currentState.asResult()
            }

            PokemonDetailUIAction.RetryTapped ->
                PokemonDetailUIState.Loading.resultWithEffect(PokemonDetailInternalEffect.LoadDetail)

            PokemonDetailUIAction.BackTapped ->
                currentState.resultWithEffect(PokemonDetailUIEffect.NavigateBack)

            is PokemonDetailUIAction.OpenMoveTapped ->
                currentState.resultWithEffect(PokemonDetailUIEffect.NavigateToMove(action.moveId))

            is PokemonDetailUIAction.OpenTypeTapped ->
                currentState.resultWithEffect(PokemonDetailUIEffect.NavigateToType(action.typeId))

            is PokemonDetailUIAction.OpenEvolutionTapped ->
                currentState.resultWithEffect(PokemonDetailUIEffect.NavigateToEvolution(action.speciesId))

            is PokemonDetailInternalAction.LoadSucceeded ->
                PokemonDetailUIState.Success(action.pokemon).asResult()

            is PokemonDetailInternalAction.LoadFailed ->
                PokemonDetailUIState.Error(action.message).asResult()
        }

    override fun handleInternalEffect(effect: PokemonDetailEffect) {
        when (effect) {
            PokemonDetailInternalEffect.LoadDetail -> loadDetail()
            is PokemonDetailUIEffect -> uiEffectInInternalLayerError(effect)
        }
    }

    private fun loadDetail() {
        viewModelScope.launch {
            runCatching { pokeApiService.getPokemon(pokemonId) }
                .onSuccess { dto ->
                    onInternalAction(PokemonDetailInternalAction.LoadSucceeded(dto.toDomain()))
                }
                .onFailure { t ->
                    onInternalAction(
                        PokemonDetailInternalAction.LoadFailed(
                            t.message ?: t::class.simpleName ?: "Unknown error",
                        ),
                    )
                }
        }
    }

    @AssistedFactory
    interface Factory {
        fun create(pokemonId: Int): PokemonDetailViewModel
    }
}

private typealias PokemonDetailRResult = ReduceResult<PokemonDetailUIState, PokemonDetailEffect>

private fun PokemonDto.toDomain(): PokemonDetail =
    PokemonDetail(
        id = id,
        name = name.replaceFirstChar { it.uppercase() },
        artworkUrl = sprites.other?.officialArtwork?.frontDefault,
        types = types.sortedBy { it.slot }.map { it.type.name },
        stats = stats.associate { it.stat.name to it.baseStat },
    )
