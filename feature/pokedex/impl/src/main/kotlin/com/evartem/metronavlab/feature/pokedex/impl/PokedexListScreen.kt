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
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.evartem.metronavlab.core.ui.ErrorState
import com.evartem.metronavlab.core.ui.LoadingState
import com.evartem.metronavlab.core.ui.RemoteImage
import kotlinx.coroutines.launch

@Composable
fun PokedexListScreen(
    presenter: PokedexPresenter,
    onOpenDetail: (Int) -> Unit,
) {
    LaunchedEffect(Unit) { presenter.load() }

    val state = presenter.state
    val scope = rememberCoroutineScope()
    val modifier = Modifier
        .fillMaxSize()
        .windowInsetsPadding(WindowInsets.safeDrawing)

    when (state) {
        PokedexPresenter.State.Loading -> LoadingState(modifier)
        is PokedexPresenter.State.Error -> ErrorState(
            message = state.message,
            modifier = modifier,
            onRetry = { scope.launch { presenter.load() } },
        )
        is PokedexPresenter.State.Success -> LazyColumn(modifier) {
            items(state.items, key = { it.id }) { item ->
                PokemonRow(item, onClick = { onOpenDetail(item.id) })
            }
        }
    }
}

@Composable
private fun PokemonRow(
    item: PokedexPresenter.PokemonListItem,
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
