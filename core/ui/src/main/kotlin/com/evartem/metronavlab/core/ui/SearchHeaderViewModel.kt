package com.evartem.metronavlab.core.ui

import androidx.compose.ui.text.input.TextFieldValue
import com.evartem.metronavlab.core.ui.mvi.Action
import com.evartem.metronavlab.core.ui.mvi.BaseViewModel
import com.evartem.metronavlab.core.ui.mvi.CoreLogger
import com.evartem.metronavlab.core.ui.mvi.Effect
import com.evartem.metronavlab.core.ui.mvi.MviConfig
import com.evartem.metronavlab.core.ui.mvi.ReduceResult
import com.evartem.metronavlab.core.ui.mvi.UIAction

data class SearchHeaderUiState(val query: TextFieldValue = TextFieldValue(""))

sealed interface SearchHeaderAction : Action

sealed interface SearchHeaderUIAction : SearchHeaderAction, UIAction {
    data class QueryChanged(val query: TextFieldValue) : SearchHeaderUIAction
}

sealed interface SearchHeaderEffect : Effect

/**
 * Reusable view model backing the shared search header. The query is held as MVI state and updated
 * through [SearchHeaderUIAction.QueryChanged] instead of being mutated in place, so the header obeys
 * the same unidirectional flow as the rest of the app. Scope one per feature with a distinct
 * `rememberMetroViewModel` key.
 */
class SearchHeaderViewModel(
    doLogger: CoreLogger,
    mviConfig: MviConfig,
) : BaseViewModel<SearchHeaderUiState, SearchHeaderUiState, SearchHeaderEffect, SearchHeaderAction, SearchHeaderUIAction>(
    doLogger = doLogger,
    mviConfig = mviConfig,
    initialState = SearchHeaderUiState(),
) {
    init {
        setupActionFlows()
    }

    override fun reduce(
        currentState: SearchHeaderUiState,
        action: SearchHeaderAction,
    ): ReduceResult<SearchHeaderUiState, SearchHeaderEffect> =
        when (action) {
            is SearchHeaderUIAction.QueryChanged -> currentState.copy(query = action.query).asResult()
        }
}
