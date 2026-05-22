package com.evartem.metronavlab

import com.evartem.metronavlab.core.navigation.AppScope
import com.evartem.metronavlab.core.navigation.EntryProviderInstaller
import com.evartem.metronavlab.core.navigation.Navigator
import com.evartem.metronavlab.core.network.PokeApiService
import com.evartem.metronavlab.core.network.PokeApiServiceFactory
import com.evartem.metronavlab.internal.HomeKey
import com.evartem.metronavlab.internal.appEntries
import dev.zacsweers.metro.DependencyGraph
import dev.zacsweers.metro.IntoSet
import dev.zacsweers.metro.Multibinds
import dev.zacsweers.metro.Provides
import dev.zacsweers.metro.SingleIn

@DependencyGraph(AppScope::class)
interface AppGraph {
    val homePresenter: HomePresenter
    val navigator: Navigator

    @Multibinds(allowEmpty = true)
    val entryInstallers: Set<@JvmSuppressWildcards EntryProviderInstaller>

    @Provides
    fun providePokeApiService(): PokeApiService = PokeApiServiceFactory.create()

    @Provides
    @SingleIn(AppScope::class)
    fun provideNavigator(): Navigator = Navigator(HomeKey)

    @Provides
    @IntoSet
    fun provideAppEntries(
        navigator: Navigator,
        homePresenter: HomePresenter,
    ): EntryProviderInstaller = appEntries(navigator, homePresenter)
}
