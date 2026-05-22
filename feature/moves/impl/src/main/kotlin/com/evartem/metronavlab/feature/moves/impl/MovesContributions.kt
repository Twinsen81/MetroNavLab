package com.evartem.metronavlab.feature.moves.impl

import androidx.compose.runtime.Composable
import androidx.navigation3.runtime.NavKey
import com.evartem.metronavlab.core.navigation.AppScope
import com.evartem.metronavlab.core.navigation.EntryProviderInstaller
import com.evartem.metronavlab.core.navigation.Navigator
import com.evartem.metronavlab.feature.moves.api.MovesList
import dev.zacsweers.metro.ContributesTo
import dev.zacsweers.metro.IntoMap
import dev.zacsweers.metro.IntoSet
import dev.zacsweers.metro.Provides
import dev.zacsweers.metro.StringKey

@ContributesTo(AppScope::class)
interface MovesContributions {
    @Provides
    @IntoSet
    fun provideMovesEntries(
        navigator: Navigator,
        listVmProvider: () -> MovesListViewModel,
        detailVmFactory: MoveDetailViewModel.Factory,
    ): EntryProviderInstaller = movesEntries(navigator, listVmProvider, detailVmFactory)

    @Provides
    @IntoSet
    fun provideMovesTopLevel(): NavKey = MovesList

    @Provides
    @IntoMap
    @StringKey("moves-header")
    fun provideMovesHeader(state: MovesSearchState): @Composable () -> Unit =
        { MovesSearchHeader(state) }
}

