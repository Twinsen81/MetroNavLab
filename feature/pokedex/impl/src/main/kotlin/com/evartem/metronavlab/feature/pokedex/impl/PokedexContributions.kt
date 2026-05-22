package com.evartem.metronavlab.feature.pokedex.impl

import com.evartem.metronavlab.core.navigation.AppScope
import com.evartem.metronavlab.core.navigation.EntryProviderInstaller
import com.evartem.metronavlab.core.navigation.Navigator
import dev.zacsweers.metro.ContributesTo
import dev.zacsweers.metro.IntoSet
import dev.zacsweers.metro.Provides

@ContributesTo(AppScope::class)
interface PokedexContributions {
    @Provides
    @IntoSet
    fun providePokedexEntries(
        navigator: Navigator,
        presenter: PokedexPresenter,
    ): EntryProviderInstaller = pokedexEntries(navigator, presenter)
}
