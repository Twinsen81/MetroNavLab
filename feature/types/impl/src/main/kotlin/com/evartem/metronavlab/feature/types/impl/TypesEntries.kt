package com.evartem.metronavlab.feature.types.impl

import androidx.navigation3.runtime.metadata
import com.evartem.metronavlab.core.navigation.EntryProviderInstaller
import com.evartem.metronavlab.core.navigation.NAV_BAR
import com.evartem.metronavlab.core.navigation.Navigator
import com.evartem.metronavlab.core.navigation.SHARED_HEADER_KEY
import com.evartem.metronavlab.feature.pokedex.api.PokedexDetail
import com.evartem.metronavlab.feature.types.api.TypesDetail
import com.evartem.metronavlab.feature.types.api.TypesList

fun typesEntries(navigator: Navigator): EntryProviderInstaller = {
    entry<TypesList>(
        metadata = metadata {
            put(NAV_BAR, true)
            put(SHARED_HEADER_KEY, "types-header")
        },
    ) {
        TypesListScreen(
            onOpenType = { id -> navigator.goTo(TypesDetail(typeId = id)) },
        )
    }
    entry<TypesDetail>(
        metadata = metadata {
            put(SHARED_HEADER_KEY, "types-header")
        },
    ) { key ->
        TypesDetailScreen(
            typeId = key.typeId,
            onBack = { navigator.goBack() },
            onOpenPokemon = { id -> navigator.goTo(PokedexDetail(pokemonId = id)) },
        )
    }
}
