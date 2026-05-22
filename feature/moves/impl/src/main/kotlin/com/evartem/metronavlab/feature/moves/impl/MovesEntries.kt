package com.evartem.metronavlab.feature.moves.impl

import androidx.navigation3.runtime.metadata
import com.evartem.metronavlab.core.navigation.EntryProviderInstaller
import com.evartem.metronavlab.core.navigation.NAV_BAR
import com.evartem.metronavlab.core.navigation.Navigator
import com.evartem.metronavlab.core.navigation.SHARED_HEADER_KEY
import com.evartem.metronavlab.feature.moves.api.MovesDetail
import com.evartem.metronavlab.feature.moves.api.MovesList
import com.evartem.metronavlab.feature.pokedex.api.PokedexDetail

fun movesEntries(navigator: Navigator): EntryProviderInstaller = {
    entry<MovesList>(
        metadata = metadata {
            put(NAV_BAR, true)
            put(SHARED_HEADER_KEY, "moves-header")
        },
    ) {
        MovesListScreen(
            onOpenMove = { id -> navigator.goTo(MovesDetail(moveId = id)) },
        )
    }
    entry<MovesDetail>(
        metadata = metadata {
            put(SHARED_HEADER_KEY, "moves-header")
        },
    ) { key ->
        MovesDetailScreen(
            moveId = key.moveId,
            onBack = { navigator.goBack() },
            onOpenPokemon = { id -> navigator.goTo(PokedexDetail(pokemonId = id)) },
        )
    }
}
