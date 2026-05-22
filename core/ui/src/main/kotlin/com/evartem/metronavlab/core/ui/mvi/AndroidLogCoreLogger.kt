package com.evartem.metronavlab.core.ui.mvi

import android.util.Log

class AndroidLogCoreLogger : CoreLogger {
    override fun d(tag: String, message: String) { Log.d(tag, message) }
    override fun e(tag: String, message: String, throwable: Throwable?) {
        if (throwable != null) Log.e(tag, message, throwable) else Log.e(tag, message)
    }
    override fun ee(tag: String, message: String, throwable: Throwable?) {
        if (throwable != null) Log.e(tag, message, throwable) else Log.e(tag, message)
    }
    override fun w(tag: String, message: String) { Log.w(tag, message) }
    override fun v(tag: String, message: String) { Log.v(tag, message) }
    override fun i(tag: String, message: String) { Log.i(tag, message) }
}
