package com.evartem.metronavlab.feature.types.impl

import com.evartem.metronavlab.core.ui.mvi.Effect
import com.evartem.metronavlab.core.ui.mvi.UIEffect

sealed interface TypesListEffect : Effect

internal sealed interface TypesListUIEffect : TypesListEffect, UIEffect {
    data class NavigateToTypeDetail(val typeId: Int) : TypesListUIEffect
}

