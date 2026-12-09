package org.tasktelemetry.matchsimulator.android.league

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import org.tasktelemetry.matchsimulator.android.R
import org.tasktelemetry.matchsimulator.android.theme.MatchTheme
import org.tasktelemetry.matchsimulator.android.theme.ScreenColumn

@Composable
fun LeagueWaitingScreen(state: LeagueScreenState.Preparing) {
    val messageResource = messageOf(state.reason)
    val message = stringResource(messageResource)
    val arrangement = Arrangement.spacedBy(MatchTheme.dimensions.spacing, Alignment.CenterVertically)
    ScreenColumn {
        val centered = Modifier.fillMaxWidth().weight(1f)
        Column(
            modifier = centered,
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = arrangement,
        ) {
            CircularProgressIndicator()
            Text(message, style = MaterialTheme.typography.titleMedium)
        }
    }
}

@StringRes
private fun messageOf(reason: Preparation): Int = when (reason) {
    Preparation.GENERATING -> R.string.league_preparing_generating
    Preparation.LOADING -> R.string.league_preparing_loading
    Preparation.SAVING -> R.string.league_preparing_saving
    Preparation.NEW_SEASON -> R.string.league_preparing_new_season
    Preparation.INSTANT_MATCH -> R.string.league_preparing_instant_match
}
