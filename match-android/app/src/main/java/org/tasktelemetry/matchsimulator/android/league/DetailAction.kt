package org.tasktelemetry.matchsimulator.android.league

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import org.tasktelemetry.matchsimulator.android.R
import org.tasktelemetry.matchsimulator.android.theme.MatchTheme

@Composable
internal fun DetailAction(onOpen: () -> Unit) {
    val label = stringResource(R.string.league_team_open_detail)
    val actionModifier = Modifier
        .clickable(role = Role.Button, onClick = onOpen)
        .padding(MatchTheme.dimensions.spacing)
    Text(
        label,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.primary,
        modifier = actionModifier,
    )
}
