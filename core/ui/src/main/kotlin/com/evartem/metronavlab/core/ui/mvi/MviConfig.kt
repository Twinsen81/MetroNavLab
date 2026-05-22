package com.evartem.metronavlab.core.ui.mvi

/**
 * Configuration interface for MVI logging behavior.
 * Provides a single switch to enable verbose logging of action / state / effect contents.
 */
interface MviConfig {
    val isMviFullLoggingEnabled: Boolean
}
