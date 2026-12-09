package org.tasktelemetry.matchsimulator.android.theme

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier

@Composable
fun RetroMenu(label: String, options: List<String>, onChosen: (Int) -> Unit, modifier: Modifier = Modifier) {
    var expanded by remember { mutableStateOf(false) }
    val colors = MatchTheme.colors
    val close = { expanded = false }
    Box(modifier = modifier) {
        RetroTile(label, { expanded = true }, Modifier.fillMaxSize())
        DropdownMenu(
            expanded = expanded,
            onDismissRequest = close,
            containerColor = colors.board,
            shape = MatchTheme.tileShape,
        ) {
            options.forEachIndexed { index, option ->
                DropdownMenuItem(
                    text = { Text(option, color = colors.boardText) },
                    onClick = {
                        close()
                        onChosen(index)
                    },
                )
            }
        }
    }
}
