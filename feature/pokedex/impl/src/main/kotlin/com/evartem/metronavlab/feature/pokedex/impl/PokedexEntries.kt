package com.evartem.metronavlab.feature.pokedex.impl

import androidx.navigation3.runtime.metadata
import com.evartem.metronavlab.core.navigation.EntryProviderInstaller
import com.evartem.metronavlab.core.navigation.NAV_BAR
import com.evartem.metronavlab.core.navigation.Navigator
import com.evartem.metronavlab.core.navigation.SHARED_HEADER_KEY
import com.evartem.metronavlab.feature.moves.api.MovesDetail
import com.evartem.metronavlab.feature.pokedex.api.PokedexDetail
import com.evartem.metronavlab.feature.pokedex.api.PokedexList

fun pokedexEntries(
    navigator: Navigator,
    presenter: PokedexPresenter,
): EntryProviderInstaller = {
    entry<PokedexList>(
        metadata = metadata {
            put(NAV_BAR, true)
            put(SHARED_HEADER_KEY, "pokedex-header")
        },
    ) {
        PokedexListScreen(
            presenter = presenter,
            onOpenDetail = { id -> navigator.goTo(PokedexDetail(pokemonId = id)) },
        )
    }
    entry<PokedexDetail>(
        metadata = metadata {
            put(SHARED_HEADER_KEY, "pokedex-header")
        },
    ) { key ->
        PokedexDetailScreen(
            pokemonId = key.pokemonId,
            onBack = { navigator.goBack() },
            onOpenMove = { id -> navigator.goTo(MovesDetail(moveId = id)) },
        )
    }
}
