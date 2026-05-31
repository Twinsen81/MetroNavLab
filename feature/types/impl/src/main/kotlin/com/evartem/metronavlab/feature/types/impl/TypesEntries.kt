package com.evartem.metronavlab.feature.types.impl

import androidx.navigation3.runtime.metadata
import com.evartem.metronavlab.core.navigation.EntryProviderInstaller
import com.evartem.metronavlab.core.navigation.NAV_BAR
import com.evartem.metronavlab.core.navigation.Navigator
import com.evartem.metronavlab.core.navigation.SHARED_HEADER_KEY
import com.evartem.metronavlab.core.ui.mvi.rememberMetroViewModel
import com.evartem.metronavlab.feature.pokedex.api.PokedexDetail
import com.evartem.metronavlab.feature.types.api.TypesDetail
import com.evartem.metronavlab.feature.types.api.TypesList

internal fun typesEntries(
    navigator: Navigator,
    listVmProvider: () -> TypesListViewModel,
    detailVmFactory: TypeDetailViewModel.Factory,
): EntryProviderInstaller = {
    entry<TypesList>(
        metadata = metadata {
            put(NAV_BAR, true)
            put(SHARED_HEADER_KEY, "types-header")
        },
    ) {
        val vm = rememberMetroViewModel { listVmProvider() }
        TypesListScreen(
            viewModel = vm,
            onOpenType = { id -> navigator.goTo(TypesDetail(typeId = id)) },
        )
    }
    entry<TypesDetail>(
        metadata = metadata {
            put(SHARED_HEADER_KEY, "types-header")
        },
    ) { key ->
        val vm = rememberMetroViewModel(key = "types-detail-${key.typeId}") {
            detailVmFactory.create(typeId = key.typeId)
        }
        TypesDetailScreen(
            viewModel = vm,
            onBack = { navigator.goBack() },
            onOpenPokemon = { id -> navigator.goTo(PokedexDetail(pokemonId = id)) },
        )
    }
}

