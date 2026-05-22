package com.evartem.metronavlab.feature.moves.impl

import com.evartem.metronavlab.core.ui.mvi.Action
import com.evartem.metronavlab.core.ui.mvi.UIAction

sealed interface MovesListAction : Action

sealed interface MovesListUIAction : MovesListAction, UIAction {
    data class OpenMoveTapped(val moveId: Int) : MovesListUIAction
}

