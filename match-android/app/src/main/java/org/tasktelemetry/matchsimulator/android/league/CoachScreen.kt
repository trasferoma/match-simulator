package org.tasktelemetry.matchsimulator.android.league

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import org.tasktelemetry.matchsimulator.android.R
import org.tasktelemetry.matchsimulator.android.theme.MatchTheme
import org.tasktelemetry.matchsimulator.android.theme.RetroTile
import org.tasktelemetry.matchsimulator.android.theme.ScreenColumn
import org.tasktelemetry.matchsimulator.android.theme.TitleBar
import org.tasktelemetry.matchsimulator.league.presentation.CoachDepartmentView

@Composable
fun CoachScreen(state: LeagueScreenState.Coach, controls: LeagueControls) {
    val view = state.view
    val doneLabel = stringResource(R.string.league_done)
    val spacing = Arrangement.spacedBy(MatchTheme.dimensions.smallSpacing)
    ScreenColumn {
        val scrollState = rememberScrollState()
        val scrollModifier = Modifier.weight(1f).verticalScroll(scrollState)
        TitleBar(view.title(), null)
        Column(modifier = scrollModifier, verticalArrangement = spacing) {
            view.departments().forEach { department -> DepartmentRow(department) }
        }
        RetroTile(doneLabel, controls::back, Modifier.fillMaxWidth())
    }
}

@Composable
private fun DepartmentRow(department: CoachDepartmentView) {
    val gradeText = stringResource(R.string.league_coach_grade, department.grade(), department.maxGrade())
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(department.title(), style = MaterialTheme.typography.bodyMedium)
        Text(gradeText, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold)
    }
}
