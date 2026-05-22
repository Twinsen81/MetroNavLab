package com.evartem.metronavlab.core.navigation

import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.adaptive.navigationsuite.NavigationSuiteScaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.navigation3.runtime.NavEntry
import androidx.navigation3.runtime.NavMetadataKey
import androidx.navigation3.runtime.contains
import androidx.navigation3.scene.Scene
import androidx.navigation3.scene.SceneDecoratorStrategy
import androidx.navigation3.scene.SceneDecoratorStrategyScope

/**
 * Metadata key tagged on scene entries that should render the adaptive navigation chrome
 * (NavigationBar on phones, NavigationRail on larger windows).
 *
 * Set `true` on tab-root entries; omit on detail/leaf entries that should take the full surface.
 */
public object NAV_BAR : NavMetadataKey<Boolean>

/**
 * Wraps any [Scene] whose metadata contains [NAV_BAR] inside a [NavigationSuiteScaffold] that
 * renders the supplied [tabs] as adaptive nav items. Other scenes are returned untouched.
 */
public class AdaptiveNavSceneDecoratorStrategy<T : Any>(
    private val tabs: List<T>,
    private val currentTab: () -> T,
    private val onTabSelected: (T) -> Unit,
    private val iconFor: (T) -> ImageVector,
    private val labelFor: (T) -> String,
) : SceneDecoratorStrategy<T> {
    public override fun SceneDecoratorStrategyScope<T>.decorateScene(scene: Scene<T>): Scene<T> =
        if (NAV_BAR in scene.metadata) {
            AdaptiveNavScene(
                inner = scene,
                tabs = tabs,
                currentTab = currentTab,
                onTabSelected = onTabSelected,
                iconFor = iconFor,
                labelFor = labelFor,
            )
        } else {
            scene
        }
}

/**
 * A [Scene] that wraps another scene's content with [NavigationSuiteScaffold]. Everything besides
 * the rendered [content] is delegated to [inner], so transitions, predictive-back and entry
 * lifecycle behaviour remain unchanged.
 */
@Immutable
internal class AdaptiveNavScene<T : Any>(
    private val inner: Scene<T>,
    private val tabs: List<T>,
    private val currentTab: () -> T,
    private val onTabSelected: (T) -> Unit,
    private val iconFor: (T) -> ImageVector,
    private val labelFor: (T) -> String,
) : Scene<T> {
    override val key: Any = inner.key
    override val entries: List<NavEntry<T>> = inner.entries
    override val previousEntries: List<NavEntry<T>> = inner.previousEntries
    override val metadata: Map<String, Any> = inner.metadata

    override val content: @Composable () -> Unit = {
        AdaptiveNavSurface(
            tabs = tabs,
            currentTab = currentTab(),
            onTabSelected = onTabSelected,
            iconFor = iconFor,
            labelFor = labelFor,
            inner = inner.content,
        )
    }
}

@Composable
private fun <T : Any> AdaptiveNavSurface(
    tabs: List<T>,
    currentTab: T,
    onTabSelected: (T) -> Unit,
    iconFor: (T) -> ImageVector,
    labelFor: (T) -> String,
    inner: @Composable () -> Unit,
) {
    NavigationSuiteScaffold(
        navigationSuiteItems = {
            tabs.forEach { tab ->
                val label = labelFor(tab)
                item(
                    selected = tab == currentTab,
                    onClick = { onTabSelected(tab) },
                    icon = { Icon(iconFor(tab), contentDescription = label) },
                    label = { Text(label) },
                )
            }
        },
        content = inner,
    )
}
