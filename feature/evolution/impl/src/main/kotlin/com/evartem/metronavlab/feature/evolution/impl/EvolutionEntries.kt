package com.evartem.metronavlab.feature.evolution.impl

import com.evartem.metronavlab.core.navigation.EntryProviderInstaller
import com.evartem.metronavlab.core.navigation.Navigator
import com.evartem.metronavlab.feature.evolution.api.EvolutionChain

fun evolutionEntries(navigator: Navigator): EntryProviderInstaller = {
    entry<EvolutionChain> { key ->
        EvolutionChainScreen(
            speciesId = key.speciesId,
            onBack = { navigator.goBack() },
        )
    }
}
