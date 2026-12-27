package org.tasktelemetry.matchsimulator.android.league

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import org.tasktelemetry.matchsimulator.android.R
import org.tasktelemetry.matchsimulator.android.theme.InfoBar
import org.tasktelemetry.matchsimulator.android.theme.MatchTheme
import org.tasktelemetry.matchsimulator.android.theme.RetroBoard
import org.tasktelemetry.matchsimulator.android.theme.RetroDialog
import org.tasktelemetry.matchsimulator.android.theme.RetroTile
import org.tasktelemetry.matchsimulator.android.theme.ScreenColumn
import org.tasktelemetry.matchsimulator.android.theme.TitleBar
import org.tasktelemetry.matchsimulator.league.presentation.RecordBoardGroupView
import org.tasktelemetry.matchsimulator.league.presentation.RecordBoardView
import org.tasktelemetry.matchsimulator.league.presentation.RecordBookResetView
import org.tasktelemetry.matchsimulator.league.presentation.RecordLineView

@Composable
fun RecordBoardScreen(state: LeagueScreenState.RecordBoard, controls: LeagueControls) {
    val view = state.view
    val reset = view.reset().orElse(null)
    if (reset != null && state.resetRequested) {
        ResetDialog(reset, controls)
    }
    val doneLabel = stringResource(R.string.league_done)
    val spacing = Arrangement.spacedBy(MatchTheme.dimensions.spacing)
    val fullWidth = Modifier.fillMaxWidth()
    ScreenColumn {
        val scrollState = rememberScrollState()
        val scrollModifier = Modifier.weight(1f).verticalScroll(scrollState)
        TitleBar(view.title(), null)
        Column(modifier = scrollModifier, verticalArrangement = spacing) {
            RecordBoardContent(view, controls)
        }
        RetroTile(doneLabel, controls::back, fullWidth)
    }
}

@Composable
fun RecordEntry(name: String, value: String, holder: String, note: String) {
    val headline = stringResource(R.string.league_record_value, name, value)
    val color = MatchTheme.colors.boardText
    val style = MaterialTheme.typography.bodyMedium
    val entryModifier = Modifier.padding(vertical = MatchTheme.dimensions.smallSpacing)
    Column(modifier = entryModifier) {
        Text(headline, style = style, color = color, fontWeight = FontWeight.Bold)
        if (holder.isNotBlank()) {
            Text(holder, style = style, color = color)
        }
        if (note.isNotBlank()) {
            Text(note, style = style, color = color)
        }
    }
}

@Composable
private fun RecordBoardContent(view: RecordBoardView, controls: LeagueControls) {
    val notice = view.notice()
    if (notice.isNotBlank()) {
        Text(notice, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.error)
    }
    val reset = view.reset().orElse(null)
    if (reset != null) {
        val fullWidth = Modifier.fillMaxWidth()
        RetroTile(reset.buttonLabel(), controls::requestRecordReset, fullWidth)
    }
    view.groups().forEach { group -> RecordBoardGroup(group) }
}

@Composable
private fun RecordBoardGroup(group: RecordBoardGroupView) {
    val fullWidth = Modifier.fillMaxWidth()
    Column {
        InfoBar(group.title())
        RetroBoard(modifier = fullWidth) {
            group.lines().forEach { line -> RecordBoardLine(line) }
        }
    }
}

@Composable
private fun RecordBoardLine(line: RecordLineView) {
    val current = line.current()
    val currentNote = if (current.isBlank()) "" else stringResource(R.string.league_record_current, current)
    RecordEntry(line.name(), line.value(), line.holder(), currentNote)
}

@Composable
private fun ResetDialog(reset: RecordBookResetView, controls: LeagueControls) {
    RetroDialog(
        null,
        reset.question(),
        reset.confirmLabel(),
        controls::confirmRecordReset,
        reset.cancelLabel(),
        controls::cancelRecordReset,
    )
}
