package com.evartem.metronavlab.feature.pokedex.api

import androidx.navigation3.runtime.NavKey
import kotlinx.serialization.Serializable

@Serializable
data class PokedexDetail(val pokemonId: Int) : NavKey
