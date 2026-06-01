package com.evartem.metronavlab.feature.search.impl

import androidx.navigation3.runtime.metadata
import com.evartem.metronavlab.core.navigation.EntryProviderInstaller
import com.evartem.metronavlab.core.navigation.NAV_BAR
import com.evartem.metronavlab.core.navigation.Navigator
import com.evartem.metronavlab.core.navigation.SHARED_HEADER_KEY
import com.evartem.metronavlab.core.ui.mvi.rememberMetroViewModel
import com.evartem.metronavlab.feature.moves.api.MovesDetail
import com.evartem.metronavlab.feature.pokedex.api.PokedexDetail
import com.evartem.metronavlab.feature.search.api.SearchHome
import com.evartem.metronavlab.feature.types.api.TypesDetail

internal fun searchEntries(
    navigator: Navigator,
    homeVmProvider: () -> SearchHomeViewModel,
): EntryProviderInstaller = {
    entry<SearchHome>(
        metadata = metadata {
            put(NAV_BAR, true)
            put(SHARED_HEADER_KEY, "search-header")
        },
    ) {
        val vm = rememberMetroViewModel { homeVmProvider() }
        SearchHomeScreen(
            viewModel = vm,
            onFindPokemon = { id -> navigator.goTo(PokedexDetail(pokemonId = id)) },
            onFindMove = { id -> navigator.goTo(MovesDetail(moveId = id)) },
            onFindType = { id -> navigator.goTo(TypesDetail(typeId = id)) },
        )
    }
}

