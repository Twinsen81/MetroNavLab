package com.evartem.metronavlab.feature.evolution.impl

import com.evartem.metronavlab.core.navigation.AppScope
import com.evartem.metronavlab.core.navigation.EntryProviderInstaller
import com.evartem.metronavlab.core.navigation.Navigator
import dev.zacsweers.metro.ContributesTo
import dev.zacsweers.metro.IntoSet
import dev.zacsweers.metro.Provides

@ContributesTo(AppScope::class)
interface EvolutionContributions {
    @Provides
    @IntoSet
    fun provideEvolutionEntries(
        navigator: Navigator,
        vmFactory: EvolutionChainViewModel.Factory,
    ): EntryProviderInstaller = evolutionEntries(navigator, vmFactory)
}

