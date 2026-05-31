package com.evartem.metronavlab.core.ui

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

@Composable
fun SearchHeader(
    viewModel: SearchHeaderViewModel,
    placeholder: String,
) {
    val state by viewModel.collectUiState()
    Surface {
        OutlinedTextField(
            value = state.query,
            onValueChange = { viewModel.onUIAction(SearchHeaderUIAction.QueryChanged(it)) },
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp),
            placeholder = { Text(placeholder) },
            singleLine = true,
        )
    }
}
