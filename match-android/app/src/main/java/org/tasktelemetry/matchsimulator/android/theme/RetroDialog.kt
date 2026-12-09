package org.tasktelemetry.matchsimulator.android.theme

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.window.Dialog

@Composable
fun RetroDialog(
    title: String?,
    message: String,
    confirmLabel: String,
    onConfirm: () -> Unit,
    dismissLabel: String,
    onDismiss: () -> Unit,
) {
    val colors = MatchTheme.colors
    val arrangement = Arrangement.spacedBy(MatchTheme.dimensions.spacing)
    Dialog(onDismissRequest = onDismiss) {
        RetroBoard(modifier = Modifier.fillMaxWidth()) {
            Column(verticalArrangement = arrangement) {
                if (title != null) {
                    DialogTitle(title)
                }
                Text(message, style = MaterialTheme.typography.bodyMedium, color = colors.boardText)
                TileRow {
                    val cell = tileCell()
                    RetroTile(dismissLabel, onDismiss, cell)
                    RetroTile(confirmLabel, onConfirm, cell)
                }
            }
        }
    }
}

@Composable
private fun DialogTitle(title: String) {
    Text(
        title,
        style = MaterialTheme.typography.titleMedium,
        fontWeight = FontWeight.Bold,
        color = MatchTheme.colors.tileText,
    )
}
