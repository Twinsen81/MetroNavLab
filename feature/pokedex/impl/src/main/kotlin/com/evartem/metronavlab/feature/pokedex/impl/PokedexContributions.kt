package com.evartem.metronavlab.feature.pokedex.impl

import androidx.compose.runtime.Composable
import com.evartem.metronavlab.core.navigation.AppScope
import com.evartem.metronavlab.core.navigation.EntryProviderInstaller
import com.evartem.metronavlab.core.navigation.Navigator
import dev.zacsweers.metro.ContributesTo
import dev.zacsweers.metro.IntoMap
import dev.zacsweers.metro.IntoSet
import dev.zacsweers.metro.Provides
import dev.zacsweers.metro.StringKey

@ContributesTo(AppScope::class)
interface PokedexContributions {
    @Provides
    @IntoSet
    fun providePokedexEntries(
        navigator: Navigator,
        presenter: PokedexPresenter,
    ): EntryProviderInstaller = pokedexEntries(navigator, presenter)

    @Provides
    @IntoMap
    @StringKey("pokedex-header")
    fun providePokedexHeader(state: PokedexSearchState): @Composable () -> Unit =
        { PokedexSearchHeader(state) }
}
