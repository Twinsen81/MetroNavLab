package com.evartem.metronavlab.feature.moves.api

import androidx.navigation3.runtime.NavKey
import kotlinx.serialization.Serializable

@Serializable
data class MovesDetail(val moveId: Int) : NavKey
