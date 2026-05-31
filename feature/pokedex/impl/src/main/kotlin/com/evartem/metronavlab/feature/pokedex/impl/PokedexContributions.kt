package com.evartem.metronavlab.feature.pokedex.impl

import androidx.compose.runtime.Composable
import androidx.navigation3.runtime.NavKey
import com.evartem.metronavlab.core.navigation.AppScope
import com.evartem.metronavlab.core.navigation.EntryProviderInstaller
import com.evartem.metronavlab.core.navigation.Navigator
import com.evartem.metronavlab.core.ui.SearchHeader
import com.evartem.metronavlab.core.ui.SearchHeaderViewModel
import com.evartem.metronavlab.core.ui.mvi.CoreLogger
import com.evartem.metronavlab.core.ui.mvi.MviConfig
import com.evartem.metronavlab.core.ui.mvi.rememberMetroViewModel
import com.evartem.metronavlab.feature.pokedex.api.PokedexList
import dev.zacsweers.metro.ContributesTo
import dev.zacsweers.metro.IntoMap
import dev.zacsweers.metro.IntoSet
import dev.zacsweers.metro.Provides
import dev.zacsweers.metro.StringKey

@ContributesTo(AppScope::class)
interface PokedexContributions {
    @Provides
    @IntoSet
    fun providePokedexEntries(
        navigator: Navigator,
        listVmProvider: () -> PokedexListViewModel,
        detailVmFactory: PokemonDetailViewModel.Factory,
    ): EntryProviderInstaller = pokedexEntries(navigator, listVmProvider, detailVmFactory)

    @Provides
    @IntoSet
    fun providePokedexTopLevel(): NavKey = PokedexList

    @Provides
    @IntoMap
    @StringKey("pokedex-header")
    fun providePokedexHeader(
        doLogger: CoreLogger,
        mviConfig: MviConfig,
    ): @Composable () -> Unit = {
        val viewModel = rememberMetroViewModel(key = "pokedex-header") {
            SearchHeaderViewModel(doLogger, mviConfig)
        }
        SearchHeader(viewModel, placeholder = "Search Pokémon")
    }
}
