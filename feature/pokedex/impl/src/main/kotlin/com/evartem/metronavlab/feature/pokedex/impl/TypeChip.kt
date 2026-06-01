package com.evartem.metronavlab.feature.pokedex.impl

import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.evartem.metronavlab.core.design.TypeColors

@Composable
internal fun TypeChip(type: String, modifier: Modifier = Modifier) {
    val bg = TypeColors.forType(type)
    Surface(
        modifier = modifier,
        color = bg,
        contentColor = Color.White,
        shape = RoundedCornerShape(50),
    ) {
        Text(
            text = type.replaceFirstChar { it.uppercase() },
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold,
        )
    }
}
