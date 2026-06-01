package com.evartem.metronavlab.feature.moves.impl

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
internal fun MovesListScreen(
    viewModel: MovesListViewModel,
    onOpenMove: (Int) -> Unit,
) {
    viewModel.HandleUIEffects { effect ->
        when (effect) {
            is MovesListUIEffect.NavigateToMoveDetail -> onOpenMove(effect.moveId)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Text("Moves list (placeholder)")
        Button(onClick = { viewModel.onUIAction(MovesListUIAction.OpenMoveTapped(1)) }) {
            Text("Open move #1")
        }
    }
}

