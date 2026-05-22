package com.evartem.metronavlab.core.ui.mvi

/**
 * Interface for transforming internal state (ViewModel state) to UI state.
 */
interface InternalToUIStateMapper<InternalState, UIState> {
    fun map(internalState: InternalState): UIState
}

/**
 * Default implementation that assumes InternalState = UIState.
 * Use this when no transformation is needed.
 */
class DefaultInternalToUIStateMapper<InternalState, UIState> : InternalToUIStateMapper<InternalState, UIState> {
    @Suppress("UNCHECKED_CAST")
    override fun map(internalState: InternalState): UIState = internalState as UIState
}
