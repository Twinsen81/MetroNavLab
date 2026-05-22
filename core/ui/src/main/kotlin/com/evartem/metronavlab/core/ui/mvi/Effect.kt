package com.evartem.metronavlab.core.ui.mvi

/**
 * Base interface for all effects in the MVI architecture.
 *
 * Effects represent side effects that occur as a result of state changes but are not part
 * of the state itself. They are one-time events that should be consumed once and not
 * persisted in the UI state.
 *
 * Common examples include:
 * - Network or DB requests
 * - Navigation events
 * - Showing snackbars/toasts
 * - Triggering analytics events
 * - Opening external apps
 */
interface Effect

/**
 * Marker interface for effects that directly impact the UI layer.
 *
 * UIEffects are a subset of effects that specifically require UI interaction or
 * presentation changes. They are typically handled by Composables or Activities/Fragments.
 *
 * Examples of UIEffects:
 * - ShowSnackbar(message: String)
 * - NavigateToScreen(route: String)
 * - ShowDialog(title: String, message: String)
 * - ScrollToTop
 * - RequestPermission(permission: String)
 *
 * By implementing UIEffect instead of just Effect, you clearly indicate that this
 * effect needs to be handled at the UI layer rather than in the ViewModel.
 */
interface UIEffect : Effect
