package org.tasktelemetry.matchsimulator.android.match

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import org.tasktelemetry.matchsimulator.android.R
import org.tasktelemetry.matchsimulator.android.theme.MatchTheme
import org.tasktelemetry.matchsimulator.android.theme.ScreenColumn

@Composable
fun FailureScreen(failure: MatchFailure, onBackToSelection: () -> Unit) {
    val title = stringResource(R.string.failure_title)
    val errorText = failure.error.text()
    val backLabel = stringResource(R.string.back_to_selection)
    ScreenColumn {
        Text(title, style = MaterialTheme.typography.headlineSmall)
        Text(errorText, color = MaterialTheme.colorScheme.error)
        failure.rootCause?.let { RootCause(it) }
        Button(onClick = onBackToSelection, modifier = Modifier.fillMaxWidth()) {
            Text(backLabel)
        }
    }
}

@Composable
private fun RootCause(rootCause: ErrorSummary) {
    val rootCauseText = rootCause.text()
    val label = stringResource(R.string.failure_root_cause_label)
    Text(
        label,
        style = MaterialTheme.typography.labelMedium,
        color = MatchTheme.colors.mutedText,
    )
    Text(rootCauseText, color = MaterialTheme.colorScheme.error)
}
