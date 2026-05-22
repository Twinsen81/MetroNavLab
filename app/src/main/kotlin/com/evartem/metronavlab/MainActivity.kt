package com.evartem.metronavlab

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Home
import androidx.compose.material3.Surface
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.lifecycle.viewmodel.navigation3.rememberViewModelStoreNavEntryDecorator
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.runtime.rememberSaveableStateHolderNavEntryDecorator
import androidx.navigation3.ui.NavDisplay
import com.evartem.metronavlab.core.design.MetroNavLabTheme
import com.evartem.metronavlab.core.navigation.AdaptiveNavSceneDecoratorStrategy
import com.evartem.metronavlab.core.navigation.SharedHeaderSceneDecoratorStrategy
import com.evartem.metronavlab.feature.pokedex.api.PokedexList

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        val graph = (application as MetroNavLabApplication).graph
        setContent {
            MetroNavLabTheme {
                Surface(modifier = Modifier.fillMaxSize()) {
                    val navigator = graph.navigator
                    val sharedHeader = remember(graph.sharedHeaders) {
                        SharedHeaderSceneDecoratorStrategy<NavKey>(graph.sharedHeaders)
                    }
                    val adaptiveNav = remember {
                        AdaptiveNavSceneDecoratorStrategy<NavKey>(
                            tabs = listOf(PokedexList),
                            currentTab = { PokedexList },
                            onTabSelected = { /* single tab — nothing to switch to yet */ },
                            iconFor = { Icons.Default.Home },
                            labelFor = { "Pokédex" },
                        )
                    }
                    NavDisplay(
                        backStack = navigator.backStack,
                        onBack = { navigator.goBack() },
                        entryDecorators = listOf(
                            rememberSaveableStateHolderNavEntryDecorator(),
                            rememberViewModelStoreNavEntryDecorator(),
                        ),
                        sceneDecoratorStrategies = listOf(sharedHeader, adaptiveNav),
                        entryProvider = entryProvider {
                            graph.entryInstallers.forEach { it() }
                        },
                    )
                }
            }
        }
    }
}
