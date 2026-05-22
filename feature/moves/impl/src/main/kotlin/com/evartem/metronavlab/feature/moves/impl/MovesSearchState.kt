package com.evartem.metronavlab.feature.moves.impl

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.text.input.TextFieldValue
import com.evartem.metronavlab.core.navigation.AppScope
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn

@SingleIn(AppScope::class)
@Inject
class MovesSearchState {
    var query: TextFieldValue by mutableStateOf(TextFieldValue(""))
}
