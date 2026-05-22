package com.evartem.metronavlab.core.ui.mvi

/**
 * Represents an action that can change the ViewModel state.
 * Actions are the single source of truth for state changes.
 */
interface Action

/**
 * An action originating from the UI.
 */
interface UIAction : Action
