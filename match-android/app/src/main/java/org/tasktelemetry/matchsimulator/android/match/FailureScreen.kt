package org.tasktelemetry.matchsimulator.android.match

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import org.tasktelemetry.matchsimulator.android.R
import org.tasktelemetry.matchsimulator.android.theme.MatchTheme
import org.tasktelemetry.matchsimulator.android.theme.RetroText
import org.tasktelemetry.matchsimulator.android.theme.ScreenColumn

@Composable
fun FailureScreen(failure: MatchFailure, @StringRes actionLabel: Int, onAction: () -> Unit) {
    val title = stringResource(R.string.failure_title)
    val errorText = failure.error.text()
    val actionText = stringResource(actionLabel)
    ScreenColumn {
        RetroText(title, style = MaterialTheme.typography.headlineSmall)
        Text(errorText, color = MaterialTheme.colorScheme.error)
        failure.rootCause?.let { RootCause(it) }
        Button(onClick = onAction, modifier = Modifier.fillMaxWidth()) {
            Text(actionText)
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
