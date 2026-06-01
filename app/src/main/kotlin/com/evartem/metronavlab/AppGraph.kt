package com.evartem.metronavlab

import androidx.compose.runtime.Composable
import androidx.navigation3.runtime.NavKey
import com.evartem.metronavlab.core.navigation.AppScope
import com.evartem.metronavlab.core.navigation.EntryProviderInstaller
import com.evartem.metronavlab.core.navigation.Navigator
import com.evartem.metronavlab.core.navigation.TopLevelDestination
import com.evartem.metronavlab.core.network.PokeApiService
import com.evartem.metronavlab.core.network.PokeApiServiceFactory
import com.evartem.metronavlab.core.ui.mvi.AndroidLogCoreLogger
import com.evartem.metronavlab.core.ui.mvi.CoreLogger
import com.evartem.metronavlab.core.ui.mvi.MviConfig
import com.evartem.metronavlab.core.ui.mvi.StaticMviConfig
import com.evartem.metronavlab.feature.pokedex.api.PokedexList
import dev.zacsweers.metro.DependencyGraph
import dev.zacsweers.metro.Multibinds
import dev.zacsweers.metro.Named
import dev.zacsweers.metro.Provides
import dev.zacsweers.metro.SingleIn

@DependencyGraph(AppScope::class)
interface AppGraph {
    val navigator: Navigator

    @Multibinds(allowEmpty = true)
    val entryInstallers: Set<@JvmSuppressWildcards EntryProviderInstaller>

    @Multibinds(allowEmpty = true)
    val sharedHeaders: Map<String, @JvmSuppressWildcards @Composable () -> Unit>

    @Multibinds(allowEmpty = true)
    val topLevelDestinations: Set<@JvmSuppressWildcards TopLevelDestination>

    @Provides
    fun providePokeApiService(): PokeApiService = PokeApiServiceFactory.create()

    @Provides
    @SingleIn(AppScope::class)
    fun provideNavigator(
        topLevelDestinations: Set<@JvmSuppressWildcards TopLevelDestination>,
        @Named("startRoute") startRoute: NavKey,
    ): Navigator = Navigator(
        topLevelRoutes = topLevelDestinations.sortedBy { it.order }.map { it.route },
        startRoute = startRoute,
    )

    @Provides
    @Named("startRoute")
    fun provideStartRoute(): NavKey = PokedexList

    @Provides
    @SingleIn(AppScope::class)
    fun provideCoreLogger(): CoreLogger = AndroidLogCoreLogger()

    @Provides
    @SingleIn(AppScope::class)
    fun provideMviConfig(): MviConfig = StaticMviConfig
}
