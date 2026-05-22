package com.evartem.metronavlab

import com.evartem.metronavlab.core.network.PokeApiService
import com.evartem.metronavlab.core.network.PokeApiServiceFactory
import dev.zacsweers.metro.DependencyGraph
import dev.zacsweers.metro.Provides

@DependencyGraph(AppScope::class)
interface AppGraph {
    val homePresenter: HomePresenter

    @Provides
    fun providePokeApiService(): PokeApiService = PokeApiServiceFactory.create()
}
