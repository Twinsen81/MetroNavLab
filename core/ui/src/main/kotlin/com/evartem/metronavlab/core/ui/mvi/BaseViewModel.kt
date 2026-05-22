package com.evartem.metronavlab.core.ui.mvi

import androidx.annotation.VisibleForTesting
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.merge
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.scan
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

abstract class BaseViewModel<InternalState, UIState, E : Effect, A : Action, UIA : UIAction>(
    val doLogger: CoreLogger,
    private val mviConfig: MviConfig,
    private val initialState: InternalState,
    private val stateMapper: InternalToUIStateMapper<InternalState, UIState> = DefaultInternalToUIStateMapper(),
) : ViewModel() {
    protected val loggingTag = this::class.java.simpleName.take(23)

    private val uiActions = MutableSharedFlow<A>()
    private val internalActions = MutableSharedFlow<A>()

    private lateinit var actions: Flow<A>
    private lateinit var internalStateFlow: StateFlow<InternalState>
    private lateinit var _uiStateFlow: Flow<UIState>
    val uiStateFlow: Flow<UIState>
        get() {
            if (!::_uiStateFlow.isInitialized) {
                error("Call setupActionFlows in the init block of $loggingTag")
            }
            return _uiStateFlow
        }

    protected fun setupActionFlows(vararg actionSources: Flow<A>, sharingStarted: SharingStarted = SharingStarted.Eagerly) {
        actions =
            merge(
                uiActions,
                internalActions,
                *actionSources
            )

        internalStateFlow =
            actions
                .onEach { action -> logAction(action) }
                .scan(initialState) { currentState, action ->
                    val result = reduce(currentState, action)
                    logInternalState(result.newState)
                    handleEffects(result.effects)
                    result.newState
                }
                .stateIn(
                    scope = viewModelScope,
                    started = sharingStarted,
                    initialValue = initialState,
                )

        _uiStateFlow =
            internalStateFlow
                .map { stateMapper.map(it) }
                .onEach { logUiState(it) }
    }

    private val uiEffectsChannel =
        Channel<E>(
            capacity = Channel.BUFFERED,
            onBufferOverflow = BufferOverflow.SUSPEND
        )
    val uiEffectsFlow = uiEffectsChannel.receiveAsFlow()

    /**
     * Pure function to reduce state based on actions
     */
    protected abstract fun reduce(currentState: InternalState, action: A): ReduceResult<InternalState, E>

    @VisibleForTesting
    fun testReduce(currentState: InternalState, action: A): ReduceResult<InternalState, E> = reduce(currentState, action)

    private suspend fun handleEffects(effects: List<E>) {
        effects.forEach { effect ->
            if (effect is UIEffect) {
                doLogger.d(loggingTag, "❇️[UI Effect]: ${formatForLog(effect)}")
                uiEffectsChannel.send(effect)
            } else {
                doLogger.d(loggingTag, "🛜[Effect]: ${formatForLog(effect)}")
                handleInternalEffect(effect)
            }
        }
    }

    /**
     * Handles non-UI effects within the ViewModel layer.
     *
     * This method is called for effects that are not [UIEffect]s and should be processed
     * at the ViewModel level rather than being sent to the UI. Examples include:
     * - Triggering repository operations
     * - Logging analytics events
     * - Starting background tasks
     * - Updating cached data
     *
     * Override this method in your ViewModel subclass to handle domain-specific effects.
     *
     * @param effect The effect to handle at the ViewModel level
     */
    protected open fun handleInternalEffect(effect: E) {}

    @VisibleForTesting
    fun testHandleInternalEffect(effect: E) = handleInternalEffect(effect)

    protected fun InternalState.resultWithEffect(vararg effect: E) = ReduceResult(this, *effect)

    protected fun <S : InternalState, E : Effect> S.resultWith(block: S.() -> S) = ReduceResult<S, E>(newState = block())

    protected fun <S : InternalState, E : Effect> S.asResult() = ReduceResult<S, E>(this)

    /**
     * Handles intents from UI (clicks, swipes, etc.)
     */
    fun onUIAction(action: UIA) {
        viewModelScope.launch {
            @Suppress("UNCHECKED_CAST")
            uiActions.emit(action as A)
        }
    }

    fun onInternalAction(action: A) {
        viewModelScope.launch {
            if (action is UIAction) error("UI action passed to the internal action handler")
            internalActions.emit(action)
        }
    }

    @Composable
    fun collectUiState() = uiStateFlow.collectAsState(stateMapper.map(initialState))

    @Composable
    fun HandleUIEffects(onUIEffect: suspend (E) -> Unit) {
        LaunchedEffect(Unit) {
            uiEffectsFlow.collect { uiEffect -> onUIEffect(uiEffect) }
        }
    }

    private fun logAction(action: A) {
        val actionType = if (action is UIAction) "👦[UI Action]" else "🤖[Action]"
        doLogger.d(loggingTag, "$actionType: ${formatForLog(action)}")
    }

    private fun logInternalState(state: InternalState) = doLogger.d(loggingTag, "💾[VM State]: ${formatForLog(state)}")

    private fun logUiState(state: UIState) = doLogger.d(loggingTag, "🖼️[UI State]: ${formatForLog(state)}")

    private fun formatForLog(value: Any?): String {
        if (value == null) return "null"
        return if (isMviFullLoggingEnabled) {
            value.toString()
        } else {
            value::class.java.simpleName
        }
    }

    private val isMviFullLoggingEnabled by lazy { mviConfig.isMviFullLoggingEnabled }

    companion object {
        // The timeout duration for config changes to keep the subscription to view model state alive
        private const val CONFIG_CHANGES_TIMEOUT_MS = 5000L
        val whileUISubscribedWithTimeout = SharingStarted.WhileSubscribed(CONFIG_CHANGES_TIMEOUT_MS)
    }
}

data class ReduceResult<VMS, E : Effect>(
    val newState: VMS,
    val effects: List<E> = emptyList()
) {
    constructor(newState: VMS, effect: E) : this(newState, listOf(effect))
    constructor(newState: VMS, vararg effect: E?) : this(newState, effect.asList().filterNotNull())
}

fun internalEffectInUILayerError(effect: Effect): Nothing = error("Internal effect in UI layer: $effect")

fun uiEffectInInternalLayerError(effect: Effect): Nothing = error("UI effect in internal layer: $effect")
