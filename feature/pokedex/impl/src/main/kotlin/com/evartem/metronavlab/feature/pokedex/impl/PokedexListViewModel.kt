package com.evartem.metronavlab.feature.pokedex.impl

import androidx.lifecycle.viewModelScope
import com.evartem.metronavlab.core.network.PokeApiService
import com.evartem.metronavlab.core.ui.mvi.BaseViewModel
import com.evartem.metronavlab.core.ui.mvi.CoreLogger
import com.evartem.metronavlab.core.ui.mvi.MviConfig
import com.evartem.metronavlab.core.ui.mvi.ReduceResult
import com.evartem.metronavlab.core.ui.mvi.uiEffectInInternalLayerError
import dev.zacsweers.metro.Inject
import kotlinx.coroutines.launch

@Inject
class PokedexListViewModel(
    doLogger: CoreLogger,
    mviConfig: MviConfig,
    private val pokeApiService: PokeApiService,
) : BaseViewModel<PokedexListUIState, PokedexListUIState, PokedexListEffect, PokedexListAction, PokedexListUIAction>(
    doLogger = doLogger,
    mviConfig = mviConfig,
    initialState = PokedexListUIState.Loading,
) {
    init {
        setupActionFlows()
    }

    override fun reduce(currentState: PokedexListUIState, action: PokedexListAction): PokedexListRResult =
        when (action) {
            PokedexListUIAction.LoadRequested -> when (currentState) {
                PokedexListUIState.Loading -> currentState.resultWithEffect(PokedexListInternalEffect.LoadList)
                else -> currentState.asResult()
            }

            PokedexListUIAction.RetryTapped ->
                PokedexListUIState.Loading.resultWithEffect(PokedexListInternalEffect.LoadList)

            is PokedexListUIAction.RowTapped ->
                currentState.resultWithEffect(PokedexListUIEffect.NavigateToDetail(action.pokemonId))

            is PokedexListInternalAction.LoadSucceeded ->
                PokedexListUIState.Success(action.items).asResult()

            is PokedexListInternalAction.LoadFailed ->
                PokedexListUIState.Error(action.message).asResult()
        }

    override fun handleInternalEffect(effect: PokedexListEffect) {
        when (effect) {
            PokedexListInternalEffect.LoadList -> loadList()
            is PokedexListUIEffect -> uiEffectInInternalLayerError(effect)
        }
    }

    private fun loadList() {
        viewModelScope.launch {
            runCatching {
                pokeApiService.getPokemonList(limit = 20, offset = 0).results
            }.onSuccess { results ->
                val items = results.mapIndexed { index, res ->
                    val id = index + 1
                    PokedexListItem(
                        id = id,
                        name = res.name.replaceFirstChar { it.uppercase() },
                        spriteUrl = "https://raw.githubusercontent.com/PokeAPI/sprites/master/sprites/pokemon/$id.png",
                    )
                }
                onInternalAction(PokedexListInternalAction.LoadSucceeded(items))
            }.onFailure { t ->
                onInternalAction(
                    PokedexListInternalAction.LoadFailed(
                        t.message ?: t::class.simpleName ?: "Unknown error",
                    ),
                )
            }
        }
    }
}

private typealias PokedexListRResult = ReduceResult<PokedexListUIState, PokedexListEffect>
