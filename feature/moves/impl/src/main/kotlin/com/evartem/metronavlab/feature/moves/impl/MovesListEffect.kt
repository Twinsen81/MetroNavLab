package com.evartem.metronavlab.feature.moves.impl

import com.evartem.metronavlab.core.ui.mvi.Effect
import com.evartem.metronavlab.core.ui.mvi.UIEffect

sealed interface MovesListEffect : Effect

internal sealed interface MovesListUIEffect : MovesListEffect, UIEffect {
    data class NavigateToMoveDetail(val moveId: Int) : MovesListUIEffect
}

