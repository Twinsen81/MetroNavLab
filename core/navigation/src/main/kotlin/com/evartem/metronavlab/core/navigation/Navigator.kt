package com.evartem.metronavlab.core.navigation

import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.snapshots.SnapshotStateList
import androidx.navigation3.runtime.NavKey

class Navigator(initialRoute: NavKey) {
    val backStack: SnapshotStateList<NavKey> = mutableStateListOf(initialRoute)

    fun goTo(route: NavKey) {
        backStack.add(route)
    }

    fun goBack(): Boolean {
        if (backStack.size <= 1) return false
        backStack.removeAt(backStack.lastIndex)
        return true
    }
}
