package com.evartem.metronavlab.core.ui.mvi

/**
 * Core logging interface for BaseViewModel.
 * This abstraction allows BaseViewModel to be decoupled from specific logger implementations.
 */
interface CoreLogger {
    fun d(tag: String, message: String)

    fun e(tag: String, message: String, throwable: Throwable? = null)

    fun ee(tag: String, message: String, throwable: Throwable? = null)

    fun w(tag: String, message: String)

    fun v(tag: String, message: String)

    fun i(tag: String, message: String)
}
