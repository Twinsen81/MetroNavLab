package com.evartem.metronavlab

import android.app.Application
import dev.zacsweers.metro.createGraph

class MetroNavLabApplication : Application() {
    val graph: AppGraph by lazy { createGraph<AppGraph>() }
}
