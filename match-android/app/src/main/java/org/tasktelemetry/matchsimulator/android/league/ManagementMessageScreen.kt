package org.tasktelemetry.matchsimulator.android.league

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import org.tasktelemetry.matchsimulator.android.R
import org.tasktelemetry.matchsimulator.android.theme.MatchTheme
import org.tasktelemetry.matchsimulator.android.theme.RetroTile
import org.tasktelemetry.matchsimulator.android.theme.ScreenColumn
import org.tasktelemetry.matchsimulator.league.management.message.ManagementMessageMood

@Composable
fun ManagementMessageScreen(state: LeagueScreenState.ManagementMessageSheet, controls: LeagueControls) {
    val view = state.view
    val continueLabel = stringResource(R.string.league_continue)
    val titleColor = titleColorOf(view.mood())
    val spacing = Arrangement.spacedBy(MatchTheme.dimensions.smallSpacing)
    ScreenColumn {
        val scrollModifier = Modifier.weight(1f).verticalScroll(rememberScrollState())
        Column(modifier = scrollModifier, verticalArrangement = spacing) {
            Text(
                view.title(),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = titleColor,
            )
            Text(view.body(), style = MaterialTheme.typography.bodyLarge)
        }
        RetroTile(continueLabel, controls::continueAfterManagementMessage, Modifier.fillMaxWidth())
    }
}

@Composable
private fun titleColorOf(mood: ManagementMessageMood): Color {
    val colors = MatchTheme.colors
    return when (mood) {
        ManagementMessageMood.JOY -> colors.positiveText
        ManagementMessageMood.DISAPPOINTMENT -> colors.errorText
    }
}
