package org.tasktelemetry.matchsimulator.android.league

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import org.tasktelemetry.matchsimulator.android.R
import org.tasktelemetry.matchsimulator.android.theme.InfoBar
import org.tasktelemetry.matchsimulator.android.theme.MatchTheme
import org.tasktelemetry.matchsimulator.android.theme.RetroBoard
import org.tasktelemetry.matchsimulator.android.theme.RetroTile
import org.tasktelemetry.matchsimulator.android.theme.ScreenColumn
import org.tasktelemetry.matchsimulator.android.theme.TitleBar
import org.tasktelemetry.matchsimulator.league.presentation.RecordNewsGroupView

@Composable
fun RecordNewsScreen(state: LeagueScreenState.RecordNewsSheet, controls: LeagueControls) {
    val view = state.view
    val doneLabel = stringResource(R.string.league_done)
    val spacing = Arrangement.spacedBy(MatchTheme.dimensions.spacing)
    val fullWidth = Modifier.fillMaxWidth()
    ScreenColumn {
        val scrollState = rememberScrollState()
        val scrollModifier = Modifier.weight(1f).verticalScroll(scrollState)
        TitleBar(view.title(), null)
        Column(modifier = scrollModifier, verticalArrangement = spacing) {
            view.groups().forEach { group -> RecordNewsGroup(group) }
        }
        RetroTile(doneLabel, controls::continueAfterRecordNews, fullWidth)
    }
}

@Composable
private fun RecordNewsGroup(group: RecordNewsGroupView) {
    val fullWidth = Modifier.fillMaxWidth()
    Column {
        InfoBar(group.title())
        RetroBoard(modifier = fullWidth) {
            group.lines().forEach { line -> RecordEntry(line.name(), line.value(), line.holder(), line.previous()) }
        }
    }
}
