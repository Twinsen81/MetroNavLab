package com.evartem.metronavlab.feature.pokedex.impl

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.evartem.metronavlab.core.ui.ErrorState
import com.evartem.metronavlab.core.ui.LoadingState
import com.evartem.metronavlab.core.ui.RemoteImage
import com.evartem.metronavlab.core.ui.mvi.internalEffectInUILayerError

@Composable
internal fun PokedexListScreen(
    viewModel: PokedexListViewModel,
    onOpenDetail: (Int) -> Unit,
) {
    val state by viewModel.collectUiState()

    LaunchedEffect(viewModel) {
        viewModel.onUIAction(PokedexListUIAction.LoadRequested)
    }

    viewModel.HandleUIEffects { effect ->
        when (effect) {
            is PokedexListUIEffect.NavigateToDetail -> onOpenDetail(effect.pokemonId)
            is PokedexListInternalEffect -> internalEffectInUILayerError(effect)
        }
    }

    val modifier = Modifier
        .fillMaxSize()
        .windowInsetsPadding(WindowInsets.safeDrawing)

    when (val current = state) {
        PokedexListUIState.Loading -> LoadingState(modifier)
        is PokedexListUIState.Error -> ErrorState(
            message = current.message,
            modifier = modifier,
            onRetry = { viewModel.onUIAction(PokedexListUIAction.RetryTapped) },
        )
        is PokedexListUIState.Success -> LazyColumn(modifier) {
            items(current.items, key = { it.id }) { item ->
                PokemonRow(
                    item = item,
                    onClick = { viewModel.onUIAction(PokedexListUIAction.RowTapped(item.id)) },
                )
            }
        }
    }
}

@Composable
private fun PokemonRow(
    item: PokedexListItem,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        RemoteImage(
            url = item.spriteUrl,
            modifier = Modifier.size(64.dp),
            contentDescription = item.name,
        )
        Text(
            text = "#${item.id} ${item.name}",
            style = MaterialTheme.typography.titleMedium,
        )
        Spacer(Modifier.weight(1f))
    }
}
