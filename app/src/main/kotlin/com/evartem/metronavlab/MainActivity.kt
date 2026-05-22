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

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        val graph = (application as MetroNavLabApplication).graph
        setContent {
            MetroNavLabTheme {
                Surface(modifier = Modifier.fillMaxSize()) {
                    HomeScreen(presenter = graph.homePresenter)
                }
            }
        }
    }
}

@Composable
private fun HomeScreen(presenter: HomePresenter) {
    var firstName by remember { mutableStateOf<String?>(null) }
    var error by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(Unit) {
        runCatching { presenter.firstPokemonName() }
            .onSuccess { firstName = it }
            .onFailure { error = it.message ?: it::class.simpleName }
    }

    Column(modifier = Modifier.windowInsetsPadding(WindowInsets.safeDrawing)) {
        when {
            error != null -> Text("error: $error")
            firstName == null -> CircularProgressIndicator()
            else -> Text("first pokemon: $firstName")
        }
    }
}
