package com.evartem.metronavlab.feature.types.impl

import androidx.compose.runtime.Composable
import androidx.navigation3.runtime.NavKey
import com.evartem.metronavlab.core.navigation.AppScope
import com.evartem.metronavlab.core.navigation.EntryProviderInstaller
import com.evartem.metronavlab.core.navigation.Navigator
import com.evartem.metronavlab.feature.types.api.TypesList
import dev.zacsweers.metro.ContributesTo
import dev.zacsweers.metro.IntoMap
import dev.zacsweers.metro.IntoSet
import dev.zacsweers.metro.Provides
import dev.zacsweers.metro.StringKey

@ContributesTo(AppScope::class)
interface TypesContributions {
    @Provides
    @IntoSet
    fun provideTypesEntries(
        navigator: Navigator,
        listVmProvider: () -> TypesListViewModel,
        detailVmFactory: TypeDetailViewModel.Factory,
    ): EntryProviderInstaller = typesEntries(navigator, listVmProvider, detailVmFactory)

    @Provides
    @IntoSet
    fun provideTypesTopLevel(): NavKey = TypesList

    @Provides
    @IntoMap
    @StringKey("types-header")
    fun provideTypesHeader(state: TypesSearchState): @Composable () -> Unit =
        { TypesSearchHeader(state) }
}

