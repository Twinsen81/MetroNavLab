package com.evartem.metronavlab.internal

import com.evartem.metronavlab.HomePresenter
import com.evartem.metronavlab.core.navigation.EntryProviderInstaller
import com.evartem.metronavlab.core.navigation.Navigator

fun appEntries(
    navigator: Navigator,
    homePresenter: HomePresenter,
): EntryProviderInstaller = {
    entry<HomeKey> {
        HomeScreen(
            presenter = homePresenter,
            onOpenDetail = { id -> navigator.goTo(DetailKey(id)) },
        )
    }
    entry<DetailKey> { key ->
        DetailScreen(
            id = key.id,
            onBack = { navigator.goBack() },
        )
    }
}
