package org.tasktelemetry.matchsimulator.android.league

import androidx.annotation.StringRes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import org.tasktelemetry.matchsimulator.android.R
import org.tasktelemetry.matchsimulator.android.theme.RetroText
import org.tasktelemetry.matchsimulator.android.theme.ScreenColumn

@Composable
fun LeagueErrorScreen(state: LeagueScreenState.LoadFailed) {
    val detail = loadFailureDetail(state)
    val untouched = stringResource(R.string.league_file_untouched)
    ErrorContent(R.string.league_load_failed_title, detail, untouched)
}

@Composable
fun LeagueErrorScreen(state: LeagueScreenState.RoundFailed) {
    ErrorContent(R.string.league_round_failed_title, state.reason, null)
}

@Composable
fun LeagueErrorScreen(state: LeagueScreenState.LeagueFailed) {
    ErrorContent(R.string.league_failed_title, state.reason, null)
}

@Composable
private fun loadFailureDetail(state: LeagueScreenState.LoadFailed): String = when (state.problem) {
    LoadProblem.UNREADABLE -> state.detail
    LoadProblem.NO_USER_TEAM -> stringResource(R.string.league_load_no_user_team)
}

@Composable
private fun ErrorContent(@StringRes titleResource: Int, detail: String, footer: String?) {
    val title = stringResource(titleResource)
    ScreenColumn {
        RetroText(title, style = MaterialTheme.typography.headlineSmall)
        Text(detail, color = MaterialTheme.colorScheme.error)
        if (footer != null) {
            Text(footer)
        }
    }
}
