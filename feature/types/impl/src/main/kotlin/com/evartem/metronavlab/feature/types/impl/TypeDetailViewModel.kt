package com.evartem.metronavlab.feature.types.impl

import com.evartem.metronavlab.core.ui.mvi.BaseViewModel
import com.evartem.metronavlab.core.ui.mvi.CoreLogger
import com.evartem.metronavlab.core.ui.mvi.MviConfig
import com.evartem.metronavlab.core.ui.mvi.ReduceResult
import com.evartem.metronavlab.core.ui.mvi.uiEffectInInternalLayerError
import dev.zacsweers.metro.Assisted
import dev.zacsweers.metro.AssistedFactory
import dev.zacsweers.metro.AssistedInject

@AssistedInject
class TypeDetailViewModel(
    doLogger: CoreLogger,
    mviConfig: MviConfig,
    @Assisted private val typeId: Int,
) : BaseViewModel<TypeDetailUIState, TypeDetailUIState, TypeDetailEffect, TypeDetailAction, TypeDetailUIAction>(
    doLogger = doLogger,
    mviConfig = mviConfig,
    initialState = TypeDetailUIState(typeId = typeId),
) {
    init {
        setupActionFlows()
    }

    override fun reduce(currentState: TypeDetailUIState, action: TypeDetailAction): TypeDetailRResult =
        when (action) {
            TypeDetailUIAction.BackTapped ->
                currentState.resultWithEffect(TypeDetailUIEffect.NavigateBack)

            is TypeDetailUIAction.OpenPokemonTapped ->
                currentState.resultWithEffect(TypeDetailUIEffect.NavigateToPokemon(action.pokemonId))
        }

    override fun handleInternalEffect(effect: TypeDetailEffect) {
        when (effect) {
            is TypeDetailUIEffect -> uiEffectInInternalLayerError(effect)
        }
    }

    @AssistedFactory
    interface Factory {
        fun create(typeId: Int): TypeDetailViewModel
    }
}

private typealias TypeDetailRResult = ReduceResult<TypeDetailUIState, TypeDetailEffect>

