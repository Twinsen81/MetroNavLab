package com.evartem.metronavlab.feature.evolution.impl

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
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

@Composable
internal fun EvolutionChainScreen(
    viewModel: EvolutionChainViewModel,
    onBack: () -> Unit,
) {
    val state by viewModel.collectUiState()

    viewModel.HandleUIEffects { effect ->
        when (effect) {
            EvolutionChainUIEffect.NavigateBack -> onBack()
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Text("Evolution chain for species #${state.speciesId}")
        Button(onClick = { viewModel.onUIAction(EvolutionChainUIAction.BackTapped) }) {
            Text("Back")
        }
    }
}

