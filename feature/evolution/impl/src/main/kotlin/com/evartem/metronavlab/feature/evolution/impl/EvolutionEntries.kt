package com.evartem.metronavlab.feature.evolution.impl

import com.evartem.metronavlab.core.navigation.EntryProviderInstaller
import com.evartem.metronavlab.core.navigation.Navigator
import com.evartem.metronavlab.core.ui.mvi.rememberMetroViewModel
import com.evartem.metronavlab.feature.evolution.api.EvolutionChain

internal fun evolutionEntries(
    navigator: Navigator,
    vmFactory: EvolutionChainViewModel.Factory,
): EntryProviderInstaller = {
    entry<EvolutionChain> { key ->
        val vm = rememberMetroViewModel(key = "evolution-chain-${key.speciesId}") {
            vmFactory.create(speciesId = key.speciesId)
        }
        EvolutionChainScreen(
            viewModel = vm,
            onBack = { navigator.goBack() },
        )
    }
}

