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
import org.tasktelemetry.matchsimulator.android.theme.RetroDialog
import org.tasktelemetry.matchsimulator.android.theme.RetroText
import org.tasktelemetry.matchsimulator.android.theme.RetroTile
import org.tasktelemetry.matchsimulator.android.theme.ScreenColumn
import org.tasktelemetry.matchsimulator.android.theme.TitleBar
import org.tasktelemetry.matchsimulator.league.presentation.CoachCalendarView
import org.tasktelemetry.matchsimulator.league.presentation.CoachDepartmentView
import org.tasktelemetry.matchsimulator.league.presentation.TrainingButtonView

@Composable
fun CoachScreen(state: LeagueScreenState.Coach, controls: LeagueControls) {
    val view = state.view
    val doneLabel = stringResource(R.string.league_done)
    val confirmation = state.confirmationText()
    ScreenColumn {
        val halfOfTheSpace = Modifier.weight(1f)
        TitleBar(view.title(), null)
        GradesBoard(view.departments(), halfOfTheSpace)
        MoraleLine(view.moraleLine())
        CalendarLines(view.calendar())
        view.trainingButtons().forEach { button -> TrainingButton(button, controls) }
        RetroTile(doneLabel, controls::back, Modifier.fillMaxWidth())
    }
    if (confirmation != null) {
        TrainingConfirmationDialog(confirmation, controls)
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
private fun MoraleLine(moraleLine: String) {
    val colors = MatchTheme.colors
    val typography = MaterialTheme.typography
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.Top,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(moraleLine, color = colors.bodyText, style = typography.titleMedium, textAlign = TextAlign.Center)
    }
}

@Composable
private fun CalendarLines(calendar: CoachCalendarView) {
    val colors = MatchTheme.colors
    val typography = MaterialTheme.typography
    Column(modifier = Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        Text(calendar.leagueLine(), color = colors.bodyText, style = typography.bodySmall, textAlign = TextAlign.Center)
        Text(calendar.cupLine(), color = colors.bodyText, style = typography.bodySmall, textAlign = TextAlign.Center)
    }
}

@Composable
private fun TrainingButton(button: TrainingButtonView, controls: LeagueControls) {
    val colors = MatchTheme.colors
    val typography = MaterialTheme.typography
    val choice = button.choice()
    Column(modifier = Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        RetroTile(button.label(), { controls.requestTraining(choice) }, Modifier.fillMaxWidth(), button.enabled())
        Text(button.note(), color = colors.bodyText, style = typography.bodySmall, textAlign = TextAlign.Center)
    }
}

@Composable
private fun TrainingConfirmationDialog(message: String, controls: LeagueControls) {
    val confirmLabel = stringResource(R.string.league_confirm)
    val cancelLabel = stringResource(R.string.league_cancel)
    RetroDialog(null, message, confirmLabel, controls::confirmTraining, cancelLabel, controls::cancelTraining)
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
