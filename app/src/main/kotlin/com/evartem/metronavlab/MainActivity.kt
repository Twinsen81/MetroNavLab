package com.evartem.metronavlab

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import com.evartem.metronavlab.core.design.MetroNavLabTheme
import com.evartem.metronavlab.core.network.PokeApiServiceFactory

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        setContent {
            MetroNavLabTheme {
                Surface(modifier = Modifier.fillMaxSize()) {
                    HomeScreen()
                }
            }
        }
    }
}

@Composable
private fun HomeScreen() {
    val service = remember { PokeApiServiceFactory.create() }
    var firstName by remember { mutableStateOf<String?>(null) }
    var error by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(Unit) {
        runCatching {
            service.getPokemonList(limit = 1)
        }.onSuccess { response ->
            firstName = response.results.firstOrNull()?.name
        }.onFailure { t ->
            error = t.message ?: t::class.simpleName
        }
    }

    Column(modifier = Modifier.windowInsetsPadding(WindowInsets.safeDrawing)) {
        when {
            error != null -> Text("error: $error")
            firstName == null -> CircularProgressIndicator()
            else -> Text("first pokemon: $firstName")
        }
    }
}
