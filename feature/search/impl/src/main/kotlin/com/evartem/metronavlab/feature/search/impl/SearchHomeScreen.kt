package com.evartem.metronavlab.feature.search.impl

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

@Composable
internal fun SearchHomeScreen(
    viewModel: SearchHomeViewModel,
    onFindPokemon: (Int) -> Unit,
    onFindMove: (Int) -> Unit,
    onFindType: (Int) -> Unit,
) {
    viewModel.HandleUIEffects { effect ->
        when (effect) {
            is SearchHomeUIEffect.NavigateToPokemon -> onFindPokemon(effect.pokemonId)
            is SearchHomeUIEffect.NavigateToMove -> onFindMove(effect.moveId)
            is SearchHomeUIEffect.NavigateToType -> onFindType(effect.typeId)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Text("Search across pokemon, moves, and types")
        Button(onClick = { viewModel.onUIAction(SearchHomeUIAction.FindPokemonTapped(1)) }) {
            Text("Find Pokémon #1")
        }
        Button(onClick = { viewModel.onUIAction(SearchHomeUIAction.FindMoveTapped(1)) }) {
            Text("Find Move #1")
        }
        Button(onClick = { viewModel.onUIAction(SearchHomeUIAction.FindTypeTapped(1)) }) {
            Text("Find Type #1")
        }
    }
}

