package com.evartem.metronavlab.core.navigation

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.SnapshotStateList
import androidx.navigation3.runtime.NavKey

class Navigator(
    topLevelRoutes: List<NavKey>,
    startRoute: NavKey,
) {
    init {
        require(startRoute in topLevelRoutes) {
            "startRoute $startRoute must be one of $topLevelRoutes"
        }
    }

    private val tabStacks: Map<NavKey, SnapshotStateList<NavKey>> =
        topLevelRoutes.associateWith { mutableStateListOf<NavKey>(it) }

    var currentTab: NavKey by mutableStateOf(startRoute)
        private set

    val tabs: List<NavKey> = topLevelRoutes.toList()

    /** Back stack of the currently visible tab. Re-derives when [currentTab] changes. */
    val backStack: SnapshotStateList<NavKey>
        get() = tabStacks.getValue(currentTab)

    fun switchTab(route: NavKey) {
        require(route in tabStacks) { "$route is not a top-level route" }
        currentTab = route
    }

    fun goTo(route: NavKey) {
        backStack.add(route)
    }

    fun goBack(): Boolean {
        val stack = backStack
        if (stack.size <= 1) return false
        stack.removeAt(stack.lastIndex)
        return true
    }
}
