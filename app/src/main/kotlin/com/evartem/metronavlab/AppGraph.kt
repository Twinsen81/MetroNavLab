package com.evartem.metronavlab

import com.evartem.metronavlab.core.navigation.AppScope
import com.evartem.metronavlab.core.navigation.Navigator
import com.evartem.metronavlab.core.network.PokeApiService
import com.evartem.metronavlab.core.network.PokeApiServiceFactory
import com.evartem.metronavlab.internal.HomeKey
import dev.zacsweers.metro.DependencyGraph
import dev.zacsweers.metro.Provides
import dev.zacsweers.metro.SingleIn

@DependencyGraph(AppScope::class)
interface AppGraph {
    val homePresenter: HomePresenter
    val navigator: Navigator

    @Provides
    fun providePokeApiService(): PokeApiService = PokeApiServiceFactory.create()

    @Provides
    @SingleIn(AppScope::class)
    fun provideNavigator(): Navigator = Navigator(HomeKey)
}
