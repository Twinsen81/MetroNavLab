package com.evartem.metronavlab.feature.types.impl

import com.evartem.metronavlab.core.ui.mvi.Action
import com.evartem.metronavlab.core.ui.mvi.UIAction

sealed interface TypesListAction : Action

sealed interface TypesListUIAction : TypesListAction, UIAction {
    data class OpenTypeTapped(val typeId: Int) : TypesListUIAction
}

