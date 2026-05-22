package com.evartem.metronavlab.internal

import androidx.navigation3.runtime.NavKey
import kotlinx.serialization.Serializable

@Serializable
data class DetailKey(val id: Int) : NavKey
