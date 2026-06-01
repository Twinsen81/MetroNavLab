package com.evartem.metronavlab.feature.pokedex.impl

import androidx.compose.material3.adaptive.ExperimentalMaterial3AdaptiveApi
import androidx.compose.material3.adaptive.navigation3.ListDetailSceneStrategy
import androidx.navigation3.runtime.metadata
import com.evartem.metronavlab.core.navigation.EntryProviderInstaller
import com.evartem.metronavlab.core.navigation.NAV_BAR
import com.evartem.metronavlab.core.navigation.Navigator
import com.evartem.metronavlab.core.navigation.SHARED_HEADER_KEY
import com.evartem.metronavlab.core.ui.mvi.rememberMetroViewModel
import com.evartem.metronavlab.feature.evolution.api.EvolutionChain
import com.evartem.metronavlab.feature.moves.api.MovesDetail
import com.evartem.metronavlab.feature.pokedex.api.PokedexDetail
import com.evartem.metronavlab.feature.pokedex.api.PokedexList
import com.evartem.metronavlab.feature.types.api.TypesDetail

@OptIn(ExperimentalMaterial3AdaptiveApi::class)
internal fun pokedexEntries(
    navigator: Navigator,
    listVmProvider: () -> PokedexListViewModel,
    detailVmFactory: PokemonDetailViewModel.Factory,
): EntryProviderInstaller = {
    entry<PokedexList>(
        metadata = metadata {
            put(NAV_BAR, true)
            put(SHARED_HEADER_KEY, "pokedex-header")
        } + ListDetailSceneStrategy.listPane(
            detailPlaceholder = { PlaceholderPane() },
        ),
    ) {
        val vm = rememberMetroViewModel { listVmProvider() }
        PokedexListScreen(
            viewModel = vm,
            onOpenDetail = { id -> navigator.goTo(PokedexDetail(pokemonId = id)) },
        )
    }
    entry<PokedexDetail>(
        metadata = metadata {
            put(NAV_BAR, true)
            put(SHARED_HEADER_KEY, "pokedex-header")
        } + ListDetailSceneStrategy.detailPane(),
    ) { key ->
        val vm = rememberMetroViewModel(key = "pokedex-detail-${key.pokemonId}") {
            detailVmFactory.create(pokemonId = key.pokemonId)
        }
        PokedexDetailScreen(
            viewModel = vm,
            onBack = { navigator.goBack() },
            onOpenMove = { id -> navigator.goTo(MovesDetail(moveId = id)) },
            onOpenType = { id -> navigator.goTo(TypesDetail(typeId = id)) },
            onOpenEvolution = { id -> navigator.goTo(EvolutionChain(speciesId = id)) },
        )
    }
}
