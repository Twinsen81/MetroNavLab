package com.evartem.metronavlab.feature.moves.impl

import com.evartem.metronavlab.core.ui.mvi.BaseViewModel
import com.evartem.metronavlab.core.ui.mvi.CoreLogger
import com.evartem.metronavlab.core.ui.mvi.MviConfig
import com.evartem.metronavlab.core.ui.mvi.ReduceResult
import com.evartem.metronavlab.core.ui.mvi.uiEffectInInternalLayerError
import dev.zacsweers.metro.Inject

@Inject
class MovesListViewModel(
    doLogger: CoreLogger,
    mviConfig: MviConfig,
) : BaseViewModel<MovesListUIState, MovesListUIState, MovesListEffect, MovesListAction, MovesListUIAction>(
    doLogger = doLogger,
    mviConfig = mviConfig,
    initialState = MovesListUIState,
) {
    init {
        setupActionFlows()
    }

    override fun reduce(currentState: MovesListUIState, action: MovesListAction): MovesListRResult =
        when (action) {
            is MovesListUIAction.OpenMoveTapped ->
                currentState.resultWithEffect(MovesListUIEffect.NavigateToMoveDetail(action.moveId))
        }

    override fun handleInternalEffect(effect: MovesListEffect) {
        when (effect) {
            is MovesListUIEffect -> uiEffectInInternalLayerError(effect)
        }
    }
}

private typealias MovesListRResult = ReduceResult<MovesListUIState, MovesListEffect>

