package com.evartem.metronavlab.feature.evolution.impl

import com.evartem.metronavlab.core.ui.mvi.BaseViewModel
import com.evartem.metronavlab.core.ui.mvi.CoreLogger
import com.evartem.metronavlab.core.ui.mvi.MviConfig
import com.evartem.metronavlab.core.ui.mvi.ReduceResult
import com.evartem.metronavlab.core.ui.mvi.uiEffectInInternalLayerError
import dev.zacsweers.metro.Assisted
import dev.zacsweers.metro.AssistedFactory
import dev.zacsweers.metro.AssistedInject

@AssistedInject
class EvolutionChainViewModel(
    doLogger: CoreLogger,
    mviConfig: MviConfig,
    @Assisted private val speciesId: Int,
) : BaseViewModel<EvolutionChainUIState, EvolutionChainUIState, EvolutionChainEffect, EvolutionChainAction, EvolutionChainUIAction>(
    doLogger = doLogger,
    mviConfig = mviConfig,
    initialState = EvolutionChainUIState(speciesId = speciesId),
) {
    init {
        setupActionFlows()
    }

    override fun reduce(currentState: EvolutionChainUIState, action: EvolutionChainAction): EvolutionChainRResult =
        when (action) {
            EvolutionChainUIAction.BackTapped ->
                currentState.resultWithEffect(EvolutionChainUIEffect.NavigateBack)
        }

    override fun handleInternalEffect(effect: EvolutionChainEffect) {
        when (effect) {
            is EvolutionChainUIEffect -> uiEffectInInternalLayerError(effect)
        }
    }

    @AssistedFactory
    interface Factory {
        fun create(speciesId: Int): EvolutionChainViewModel
    }
}

private typealias EvolutionChainRResult = ReduceResult<EvolutionChainUIState, EvolutionChainEffect>

