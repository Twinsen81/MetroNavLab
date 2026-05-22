package com.evartem.metronavlab.feature.types.impl

import com.evartem.metronavlab.core.ui.mvi.BaseViewModel
import com.evartem.metronavlab.core.ui.mvi.CoreLogger
import com.evartem.metronavlab.core.ui.mvi.MviConfig
import com.evartem.metronavlab.core.ui.mvi.ReduceResult
import com.evartem.metronavlab.core.ui.mvi.uiEffectInInternalLayerError
import dev.zacsweers.metro.Inject

@Inject
class TypesListViewModel(
    doLogger: CoreLogger,
    mviConfig: MviConfig,
) : BaseViewModel<TypesListUIState, TypesListUIState, TypesListEffect, TypesListAction, TypesListUIAction>(
    doLogger = doLogger,
    mviConfig = mviConfig,
    initialState = TypesListUIState,
) {
    init {
        setupActionFlows()
    }

    override fun reduce(currentState: TypesListUIState, action: TypesListAction): TypesListRResult =
        when (action) {
            is TypesListUIAction.OpenTypeTapped ->
                currentState.resultWithEffect(TypesListUIEffect.NavigateToTypeDetail(action.typeId))
        }

    override fun handleInternalEffect(effect: TypesListEffect) {
        when (effect) {
            is TypesListUIEffect -> uiEffectInInternalLayerError(effect)
        }
    }
}

private typealias TypesListRResult = ReduceResult<TypesListUIState, TypesListEffect>

