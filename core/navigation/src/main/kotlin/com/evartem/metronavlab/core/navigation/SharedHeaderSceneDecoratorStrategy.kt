package com.evartem.metronavlab.core.navigation

import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.movableContentOf
import androidx.navigation3.runtime.NavEntry
import androidx.navigation3.runtime.NavMetadataKey
import androidx.navigation3.runtime.get
import androidx.navigation3.scene.Scene
import androidx.navigation3.scene.SceneDecoratorStrategy
import androidx.navigation3.scene.SceneDecoratorStrategyScope

/**
 * Metadata key set on scene entries that want a shared header rendered above their content.
 *
 * The value is the header id registered by a feature via Metro
 * `@Provides @IntoMap @StringKey(id)` (e.g. `"pokedex-header"`).
 */
public object SHARED_HEADER_KEY : NavMetadataKey<String>

/**
 * Wraps any [Scene] whose metadata names a known shared header so the header composable is
 * rendered above the scene content. Each header content is wrapped in [movableContentOf] at
 * construction time, so when consecutive scenes reuse the same header id, the underlying
 * composition moves rather than re-mounts — preserving text-field focus, cursor position
 * and other recomposition state across scene transitions.
 */
public class SharedHeaderSceneDecoratorStrategy<T : Any>(
    headers: Map<String, @Composable () -> Unit>,
) : SceneDecoratorStrategy<T> {
    private val movableHeaders: Map<String, @Composable () -> Unit> =
        headers.mapValues { (_, content) -> movableContentOf { content() } }

    public override fun SceneDecoratorStrategyScope<T>.decorateScene(scene: Scene<T>): Scene<T> {
        val headerId = scene.metadata[SHARED_HEADER_KEY] ?: return scene
        val movableHeader = movableHeaders[headerId] ?: return scene
        return SharedHeaderScene(scene, movableHeader)
    }
}

/**
 * A [Scene] that renders a shared header above its inner scene's content. Everything besides the
 * rendered [content] is delegated to [inner], so transitions, predictive-back and entry lifecycle
 * behaviour remain unchanged.
 */
@Immutable
internal class SharedHeaderScene<T : Any>(
    private val inner: Scene<T>,
    private val movableHeader: @Composable () -> Unit,
) : Scene<T> {
    override val key: Any get() = inner.key
    override val entries: List<NavEntry<T>> get() = inner.entries
    override val previousEntries: List<NavEntry<T>> get() = inner.previousEntries
    override val metadata: Map<String, Any> get() = inner.metadata

    override val content: @Composable () -> Unit = {
        Column {
            movableHeader()
            inner.content()
        }
    }
}
