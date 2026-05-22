package com.evartem.metronavlab.feature.search.impl

import com.evartem.metronavlab.core.ui.mvi.BaseViewModel
import com.evartem.metronavlab.core.ui.mvi.CoreLogger
import com.evartem.metronavlab.core.ui.mvi.MviConfig
import com.evartem.metronavlab.core.ui.mvi.ReduceResult
import com.evartem.metronavlab.core.ui.mvi.uiEffectInInternalLayerError
import dev.zacsweers.metro.Inject

@Inject
class SearchHomeViewModel(
    doLogger: CoreLogger,
    mviConfig: MviConfig,
) : BaseViewModel<SearchHomeUIState, SearchHomeUIState, SearchHomeEffect, SearchHomeAction, SearchHomeUIAction>(
    doLogger = doLogger,
    mviConfig = mviConfig,
    initialState = SearchHomeUIState,
) {
    init {
        setupActionFlows()
    }

    override fun reduce(currentState: SearchHomeUIState, action: SearchHomeAction): SearchHomeRResult =
        when (action) {
            is SearchHomeUIAction.FindPokemonTapped ->
                currentState.resultWithEffect(SearchHomeUIEffect.NavigateToPokemon(action.pokemonId))

            is SearchHomeUIAction.FindMoveTapped ->
                currentState.resultWithEffect(SearchHomeUIEffect.NavigateToMove(action.moveId))

            is SearchHomeUIAction.FindTypeTapped ->
                currentState.resultWithEffect(SearchHomeUIEffect.NavigateToType(action.typeId))
        }

    override fun handleInternalEffect(effect: SearchHomeEffect) {
        when (effect) {
            is SearchHomeUIEffect -> uiEffectInInternalLayerError(effect)
        }
    }
}

private typealias SearchHomeRResult = ReduceResult<SearchHomeUIState, SearchHomeEffect>

