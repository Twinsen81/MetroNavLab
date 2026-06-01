package com.evartem.metronavlab.core.navigation

import androidx.compose.ui.graphics.vector.ImageVector
import androidx.navigation3.runtime.NavKey

/**
 * Presentation and ordering metadata for a bottom-nav tab, contributed by each top-level feature
 * so the app shell never hardcodes per-feature icons, labels, or tab order. Tabs are sorted by
 * [order] ascending.
 */
data class TopLevelDestination(
    val route: NavKey,
    val icon: ImageVector,
    val label: String,
    val order: Int,
)
