package com.evartem.metronavlab.feature.types.api

import androidx.navigation3.runtime.NavKey
import kotlinx.serialization.Serializable

@Serializable
data class TypesDetail(val typeId: Int) : NavKey
