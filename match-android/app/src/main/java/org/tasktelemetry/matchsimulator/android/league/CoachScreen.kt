package org.tasktelemetry.matchsimulator.android.league

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import org.tasktelemetry.matchsimulator.android.R
import org.tasktelemetry.matchsimulator.android.theme.MatchTheme
import org.tasktelemetry.matchsimulator.android.theme.RetroBoard
import org.tasktelemetry.matchsimulator.android.theme.RetroText
import org.tasktelemetry.matchsimulator.android.theme.RetroTile
import org.tasktelemetry.matchsimulator.android.theme.ScreenColumn
import org.tasktelemetry.matchsimulator.android.theme.TitleBar
import org.tasktelemetry.matchsimulator.league.presentation.CoachDepartmentView

@Composable
fun CoachScreen(state: LeagueScreenState.Coach, controls: LeagueControls) {
    val view = state.view
    val doneLabel = stringResource(R.string.league_done)
    ScreenColumn {
        val halfOfTheSpace = Modifier.weight(1f)
        TitleBar(view.title(), null)
        GradesBoard(view.departments(), halfOfTheSpace)
        // TODO JESTER bottoni dell'allenatore: sotto la frase del morale la metà bassa resta vuota
        MoraleLine(view.moraleLine(), halfOfTheSpace)
        RetroTile(doneLabel, controls::back, Modifier.fillMaxWidth())
    }
}

@Composable
private fun GradesBoard(departments: List<CoachDepartmentView>, modifier: Modifier) {
    val boardModifier = modifier.fillMaxWidth()
    RetroBoard(boardModifier) {
        val sameShare = Modifier.weight(1f).fillMaxWidth()
        departments.forEach { department -> DepartmentGrade(department, sameShare) }
    }
}

@Composable
private fun MoraleLine(moraleLine: String, modifier: Modifier) {
    val colors = MatchTheme.colors
    val typography = MaterialTheme.typography
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.Top,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(moraleLine, color = colors.bodyText, style = typography.titleMedium, textAlign = TextAlign.Center)
    }
}

@Composable
private fun DepartmentGrade(department: CoachDepartmentView, modifier: Modifier) {
    val colors = MatchTheme.colors
    val typography = MaterialTheme.typography
    val gradeText = stringResource(R.string.league_coach_grade, department.grade(), department.maxGrade())
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(department.title(), color = colors.tileText, style = typography.titleMedium, textAlign = TextAlign.Center)
        RetroText(gradeText, typography.displaySmall.copy(color = colors.bodyText), textAlign = TextAlign.Center)
    }
}
