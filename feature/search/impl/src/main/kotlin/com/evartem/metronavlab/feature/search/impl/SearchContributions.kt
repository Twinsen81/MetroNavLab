package com.evartem.metronavlab.feature.search.impl

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Search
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
import com.evartem.metronavlab.feature.search.api.SearchHome
import dev.zacsweers.metro.ContributesTo
import dev.zacsweers.metro.IntoMap
import dev.zacsweers.metro.IntoSet
import dev.zacsweers.metro.Provides
import dev.zacsweers.metro.StringKey

@ContributesTo(AppScope::class)
interface SearchContributions {
    @Provides
    @IntoSet
    fun provideSearchEntries(
        navigator: Navigator,
        homeVmProvider: () -> SearchHomeViewModel,
    ): EntryProviderInstaller = searchEntries(navigator, homeVmProvider)

    @Provides
    @IntoSet
    fun provideSearchTopLevelDestination(): TopLevelDestination =
        TopLevelDestination(
            route = SearchHome,
            icon = Icons.Default.Search,
            label = "Search",
            order = 3,
        )

    @Provides
    @IntoMap
    @StringKey("search-header")
    fun provideSearchHeader(
        doLogger: CoreLogger,
        mviConfig: MviConfig,
    ): @Composable () -> Unit = {
        val viewModel = rememberMetroViewModel(key = "search-header") {
            SearchHeaderViewModel(doLogger, mviConfig)
        }
        SearchHeader(viewModel, placeholder = "Search everywhere")
    }
}

