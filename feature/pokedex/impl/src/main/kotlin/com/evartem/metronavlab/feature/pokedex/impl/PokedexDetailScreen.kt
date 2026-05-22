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
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import com.evartem.metronavlab.core.ui.ErrorState
import com.evartem.metronavlab.core.ui.LoadingState
import com.evartem.metronavlab.core.ui.RemoteImage
import kotlinx.coroutines.launch

@Composable
fun PokedexDetailScreen(
    presenter: PokemonDetailPresenter,
    onBack: () -> Unit,
    onOpenMove: (Int) -> Unit,
    onOpenType: (Int) -> Unit,
    onOpenEvolution: (Int) -> Unit,
) {
    LaunchedEffect(presenter) { presenter.load() }

    val scope = rememberCoroutineScope()
    val state = presenter.state
    val modifier = Modifier
        .fillMaxSize()
        .windowInsetsPadding(WindowInsets.safeDrawing)

    AnimatedContent(targetState = state, label = "pokemon-detail") { current ->
        when (current) {
            PokemonDetailPresenter.State.Loading -> LoadingState(modifier)
            is PokemonDetailPresenter.State.Error -> ErrorState(
                message = current.message,
                modifier = modifier,
                onRetry = { scope.launch { presenter.load() } },
            )
            is PokemonDetailPresenter.State.Success -> SuccessContent(
                pokemon = current.pokemon,
                modifier = modifier,
                onBack = onBack,
                onOpenMove = onOpenMove,
                onOpenType = onOpenType,
                onOpenEvolution = onOpenEvolution,
            )
        }
    }
}

@Composable
private fun SuccessContent(
    pokemon: PokemonDetailPresenter.PokemonDetail,
    modifier: Modifier,
    onBack: () -> Unit,
    onOpenMove: (Int) -> Unit,
    onOpenType: (Int) -> Unit,
    onOpenEvolution: (Int) -> Unit,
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
            OutlinedButton(onClick = { onOpenMove(1) }) {
                Text("Go to move #1")
            }
            OutlinedButton(onClick = { onOpenType(1) }) {
                Text("View type #1")
            }
            OutlinedButton(onClick = { onOpenEvolution(1) }) {
                Text("View evolution")
            }
            Button(onClick = onBack) {
                Text("Back")
            }
        }
    }
}
