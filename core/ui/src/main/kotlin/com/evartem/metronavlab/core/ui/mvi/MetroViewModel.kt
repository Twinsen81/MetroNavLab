package com.evartem.metronavlab.core.ui.mvi

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewmodel.compose.LocalViewModelStoreOwner
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory

/**
 * Bridges Metro-constructed ViewModels into Compose.
 *
 * Given a [create] lambda that builds the ViewModel via Metro (`@Inject`-aware), this
 * composable returns an instance scoped to the current [LocalViewModelStoreOwner]. Pair
 * with a per-entry ViewModelStoreOwner (e.g. the navigation decorator) to survive config
 * changes without leaking across screens.
 */
@Composable
inline fun <reified VM : ViewModel> rememberMetroViewModel(
    key: String? = null,
    crossinline create: () -> VM,
): VM {
    val factory = remember {
        viewModelFactory { initializer { create() } }
    }
    return viewModel(
        viewModelStoreOwner = checkNotNull(LocalViewModelStoreOwner.current) {
            "No ViewModelStoreOwner available via LocalViewModelStoreOwner"
        },
        key = key,
        factory = factory,
    )
}
