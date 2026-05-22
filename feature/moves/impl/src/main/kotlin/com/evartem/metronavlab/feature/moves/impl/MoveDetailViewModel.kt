package com.evartem.metronavlab.feature.moves.impl

import com.evartem.metronavlab.core.ui.mvi.BaseViewModel
import com.evartem.metronavlab.core.ui.mvi.CoreLogger
import com.evartem.metronavlab.core.ui.mvi.MviConfig
import com.evartem.metronavlab.core.ui.mvi.ReduceResult
import com.evartem.metronavlab.core.ui.mvi.uiEffectInInternalLayerError
import dev.zacsweers.metro.Assisted
import dev.zacsweers.metro.AssistedFactory
import dev.zacsweers.metro.AssistedInject

@AssistedInject
class MoveDetailViewModel(
    doLogger: CoreLogger,
    mviConfig: MviConfig,
    @Assisted private val moveId: Int,
) : BaseViewModel<MoveDetailUIState, MoveDetailUIState, MoveDetailEffect, MoveDetailAction, MoveDetailUIAction>(
    doLogger = doLogger,
    mviConfig = mviConfig,
    initialState = MoveDetailUIState(moveId = moveId),
) {
    init {
        setupActionFlows()
    }

    override fun reduce(currentState: MoveDetailUIState, action: MoveDetailAction): MoveDetailRResult =
        when (action) {
            MoveDetailUIAction.BackTapped ->
                currentState.resultWithEffect(MoveDetailUIEffect.NavigateBack)

            is MoveDetailUIAction.OpenPokemonTapped ->
                currentState.resultWithEffect(MoveDetailUIEffect.NavigateToPokemon(action.pokemonId))
        }

    override fun handleInternalEffect(effect: MoveDetailEffect) {
        when (effect) {
            is MoveDetailUIEffect -> uiEffectInInternalLayerError(effect)
        }
    }

    @AssistedFactory
    interface Factory {
        fun create(moveId: Int): MoveDetailViewModel
    }
}

private typealias MoveDetailRResult = ReduceResult<MoveDetailUIState, MoveDetailEffect>

