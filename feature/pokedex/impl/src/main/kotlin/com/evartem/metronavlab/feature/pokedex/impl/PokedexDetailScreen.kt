package com.evartem.metronavlab.feature.pokedex.impl

import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import com.evartem.metronavlab.core.ui.ErrorState
import com.evartem.metronavlab.core.ui.LoadingState
import com.evartem.metronavlab.core.ui.RemoteImage
import com.evartem.metronavlab.core.ui.mvi.internalEffectInUILayerError

@Composable
internal fun PokedexDetailScreen(
    viewModel: PokemonDetailViewModel,
    onBack: () -> Unit,
    onOpenMove: (Int) -> Unit,
    onOpenType: (Int) -> Unit,
    onOpenEvolution: (Int) -> Unit,
) {
    val state by viewModel.collectUiState()

    LaunchedEffect(viewModel) {
        viewModel.onUIAction(PokemonDetailUIAction.LoadRequested)
    }

    viewModel.HandleUIEffects { effect ->
        when (effect) {
            PokemonDetailUIEffect.NavigateBack -> onBack()
            is PokemonDetailUIEffect.NavigateToMove -> onOpenMove(effect.moveId)
            is PokemonDetailUIEffect.NavigateToType -> onOpenType(effect.typeId)
            is PokemonDetailUIEffect.NavigateToEvolution -> onOpenEvolution(effect.speciesId)
            is PokemonDetailInternalEffect -> internalEffectInUILayerError(effect)
        }
    }

    val modifier = Modifier
        .fillMaxSize()
        .windowInsetsPadding(WindowInsets.safeDrawing)

    AnimatedContent(targetState = state, label = "pokemon-detail") { current ->
        when (current) {
            PokemonDetailUIState.Loading -> LoadingState(modifier)
            is PokemonDetailUIState.Error -> ErrorState(
                message = current.message,
                modifier = modifier,
                onRetry = { viewModel.onUIAction(PokemonDetailUIAction.RetryTapped) },
            )
            is PokemonDetailUIState.Success -> SuccessContent(
                pokemon = current.pokemon,
                modifier = modifier,
                onBackTapped = { viewModel.onUIAction(PokemonDetailUIAction.BackTapped) },
                onMoveTapped = { id -> viewModel.onUIAction(PokemonDetailUIAction.OpenMoveTapped(id)) },
                onTypeTapped = { id -> viewModel.onUIAction(PokemonDetailUIAction.OpenTypeTapped(id)) },
                onEvolutionTapped = { id -> viewModel.onUIAction(PokemonDetailUIAction.OpenEvolutionTapped(id)) },
            )
        }
    }
}

@Composable
private fun SuccessContent(
    pokemon: PokemonDetail,
    modifier: Modifier,
    onBackTapped: () -> Unit,
    onMoveTapped: (Int) -> Unit,
    onTypeTapped: (Int) -> Unit,
    onEvolutionTapped: (Int) -> Unit,
) {
    Column(
        modifier = modifier
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        RemoteImage(
            url = pokemon.artworkUrl,
            modifier = Modifier
                .fillMaxWidth()
                .height(240.dp),
            contentScale = ContentScale.Fit,
            contentDescription = pokemon.name,
        )

        Column {
            Text(
                "#${pokemon.id}",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(pokemon.name, style = MaterialTheme.typography.headlineMedium)
        }

        if (pokemon.types.isNotEmpty()) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                pokemon.types.forEach { TypeChip(it) }
            }
        }

        if (pokemon.stats.isNotEmpty()) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                pokemon.stats.forEach { (name, value) ->
                    StatBar(label = name, value = value)
                }
            }
        }

        Spacer(Modifier.height(8.dp))

        @OptIn(ExperimentalLayoutApi::class)
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            OutlinedButton(onClick = { onMoveTapped(1) }) {
                Text("Go to move #1")
            }
            OutlinedButton(onClick = { onTypeTapped(1) }) {
                Text("View type #1")
            }
            OutlinedButton(onClick = { onEvolutionTapped(1) }) {
                Text("View evolution")
            }
            Button(onClick = onBackTapped) {
                Text("Back")
            }
        }
    }
}
