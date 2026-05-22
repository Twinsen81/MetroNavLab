package com.evartem.metronavlab.internal

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.evartem.metronavlab.HomePresenter

@Composable
fun HomeScreen(
    presenter: HomePresenter,
    onOpenDetail: (Int) -> Unit,
) {
    var firstName by remember { mutableStateOf<String?>(null) }
    var error by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(Unit) {
        runCatching { presenter.firstPokemonName() }
            .onSuccess { firstName = it }
            .onFailure { error = it.message ?: it::class.simpleName }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        when {
            error != null -> Text("error: $error")
            firstName == null -> CircularProgressIndicator()
            else -> Text("first pokemon: $firstName")
        }
        Button(onClick = { onOpenDetail(1) }) {
            Text("Open detail #1")
        }
    }
}
