package com.evartem.metronavlab.core.ui

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTagsAsResourceId
import androidx.compose.ui.unit.dp

@OptIn(ExperimentalComposeUiApi::class)
@Composable
fun SearchHeader(
    viewModel: SearchHeaderViewModel,
    placeholder: String,
) {
    val state by viewModel.collectUiState()
    Surface(modifier = Modifier.semantics { testTagsAsResourceId = true }) {
        OutlinedTextField(
            value = state.query,
            onValueChange = { viewModel.onUIAction(SearchHeaderUIAction.QueryChanged(it)) },
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp)
                .testTag("search-field"),
            placeholder = { Text(placeholder) },
            singleLine = true,
        )
    }
}
