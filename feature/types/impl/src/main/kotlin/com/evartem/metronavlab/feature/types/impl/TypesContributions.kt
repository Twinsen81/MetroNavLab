package com.evartem.metronavlab.feature.types.impl

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Star
import androidx.compose.runtime.Composable
import com.evartem.metronavlab.core.navigation.AppScope
import com.evartem.metronavlab.core.navigation.EntryProviderInstaller
import com.evartem.metronavlab.core.navigation.Navigator
import com.evartem.metronavlab.core.navigation.TopLevelDestination
import com.evartem.metronavlab.core.ui.SearchHeader
import com.evartem.metronavlab.core.ui.SearchHeaderViewModel
import com.evartem.metronavlab.core.ui.mvi.CoreLogger
import com.evartem.metronavlab.core.ui.mvi.MviConfig
import com.evartem.metronavlab.core.ui.mvi.rememberMetroViewModel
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
    fun provideTypesTopLevelDestination(): TopLevelDestination =
        TopLevelDestination(
            route = TypesList,
            icon = Icons.Default.Star,
            label = "Types",
            order = 2,
        )

    @Provides
    @IntoMap
    @StringKey("types-header")
    fun provideTypesHeader(
        doLogger: CoreLogger,
        mviConfig: MviConfig,
    ): @Composable () -> Unit = {
        val viewModel = rememberMetroViewModel(key = "types-header") {
            SearchHeaderViewModel(doLogger, mviConfig)
        }
        SearchHeader(viewModel, placeholder = "Search types")
    }
}

