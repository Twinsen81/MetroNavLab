package com.evartem.metronavlab.feature.pokedex.impl

import com.evartem.metronavlab.core.navigation.EntryProviderInstaller
import com.evartem.metronavlab.core.navigation.Navigator
import com.evartem.metronavlab.feature.pokedex.api.PokedexDetail
import com.evartem.metronavlab.feature.pokedex.api.PokedexList

fun pokedexEntries(
    navigator: Navigator,
    presenter: PokedexPresenter,
): EntryProviderInstaller = {
    entry<PokedexList> {
        PokedexListScreen(
            presenter = presenter,
            onOpenDetail = { id -> navigator.goTo(PokedexDetail(pokemonId = id)) },
        )
    }
    entry<PokedexDetail> { key ->
        PokedexDetailScreen(
            pokemonId = key.pokemonId,
            onBack = { navigator.goBack() },
        )
    }
}
