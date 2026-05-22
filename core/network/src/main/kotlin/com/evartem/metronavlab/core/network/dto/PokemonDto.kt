package com.evartem.metronavlab.core.network.dto

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class PokemonDto(
    val id: Int,
    val name: String,
    val sprites: PokemonSpritesDto = PokemonSpritesDto(),
    val types: List<PokemonTypeSlotDto> = emptyList(),
    val stats: List<PokemonStatDto> = emptyList(),
)

@Serializable
data class PokemonSpritesDto(
    val other: PokemonOtherSpritesDto? = null,
)

@Serializable
data class PokemonOtherSpritesDto(
    @SerialName("official-artwork")
    val officialArtwork: OfficialArtworkDto? = null,
)

@Serializable
data class OfficialArtworkDto(
    @SerialName("front_default")
    val frontDefault: String? = null,
)

@Serializable
data class PokemonTypeSlotDto(
    val slot: Int,
    val type: NamedApiResourceDto,
)

@Serializable
data class PokemonStatDto(
    @SerialName("base_stat")
    val baseStat: Int,
    val stat: NamedApiResourceDto,
)
