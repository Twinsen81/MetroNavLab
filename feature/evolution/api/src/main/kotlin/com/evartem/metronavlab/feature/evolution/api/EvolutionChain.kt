package com.evartem.metronavlab.feature.evolution.api

import androidx.navigation3.runtime.NavKey
import kotlinx.serialization.Serializable

@Serializable
data class EvolutionChain(val speciesId: Int) : NavKey
