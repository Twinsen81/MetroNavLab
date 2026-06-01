package com.evartem.metronavlab.feature.evolution.impl

import com.evartem.metronavlab.core.ui.mvi.Effect
import com.evartem.metronavlab.core.ui.mvi.UIEffect

sealed interface EvolutionChainEffect : Effect

internal sealed interface EvolutionChainUIEffect : EvolutionChainEffect, UIEffect {
    data object NavigateBack : EvolutionChainUIEffect
}

