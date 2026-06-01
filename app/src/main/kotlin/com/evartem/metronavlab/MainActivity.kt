package com.evartem.metronavlab

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.material3.adaptive.ExperimentalMaterial3AdaptiveApi
import androidx.compose.material3.adaptive.navigation3.rememberListDetailSceneStrategy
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

class MainActivity : ComponentActivity() {
    @OptIn(ExperimentalMaterial3AdaptiveApi::class)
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
                    val destinationsByRoute = remember(graph) {
                        graph.topLevelDestinations.associateBy { it.route }
                    }
                    val adaptiveNav = remember(navigator, destinationsByRoute) {
                        AdaptiveNavSceneDecoratorStrategy<NavKey>(
                            tabs = navigator.tabs,
                            currentTab = { navigator.currentTab },
                            onTabSelected = { navigator.switchTab(it) },
                            iconFor = { route -> destinationsByRoute.getValue(route).icon },
                            labelFor = { route -> destinationsByRoute.getValue(route).label },
                        )
                    }
                    val listDetailStrategy = rememberListDetailSceneStrategy<NavKey>()
                    NavDisplay(
                        backStack = navigator.backStack,
                        onBack = { navigator.goBack() },
                        entryDecorators = listOf(
                            rememberSaveableStateHolderNavEntryDecorator(),
                            rememberViewModelStoreNavEntryDecorator(),
                        ),
                        sceneStrategies = listOf(listDetailStrategy),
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
