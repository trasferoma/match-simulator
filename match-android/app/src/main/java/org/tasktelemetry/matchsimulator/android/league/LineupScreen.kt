package org.tasktelemetry.matchsimulator.android.league

import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import org.tasktelemetry.matchsimulator.android.R
import org.tasktelemetry.matchsimulator.android.theme.MatchTheme
import org.tasktelemetry.matchsimulator.android.theme.RetroBoard
import org.tasktelemetry.matchsimulator.android.theme.RetroTab
import org.tasktelemetry.matchsimulator.android.theme.RetroTile
import org.tasktelemetry.matchsimulator.android.theme.ScreenColumn
import org.tasktelemetry.matchsimulator.android.theme.TileRow
import org.tasktelemetry.matchsimulator.android.theme.TitleBar
import org.tasktelemetry.matchsimulator.android.theme.tileCell
import org.tasktelemetry.matchsimulator.league.presentation.LineupButtonView
import org.tasktelemetry.matchsimulator.league.presentation.LineupView
import org.tasktelemetry.matchsimulator.league.presentation.SquadGroupView
import org.tasktelemetry.matchsimulator.league.presentation.SquadPlayerView

internal val LETTER_CELL_WIDTH = 28.dp
internal val MARK_SLOT_WIDTH = 20.dp
internal val MARKS_CELL_WIDTH = MARK_SLOT_WIDTH * 3
private const val OUT_OF_POSITION_MARK = "!"
private const val UNAVAILABLE_LETTER = "I"

@Composable
fun LineupScreen(state: LeagueScreenState.Lineup, controls: LeagueControls) {
    val teamName = state.desk.matchSquad().squad().name()
    LineupScreen(teamName, state.view, controls, controls::openLineupPlayer)
}

@Composable
fun LineupScreen(
    teamName: String,
    view: LineupView,
    controls: LineupControls,
    onPlayerDetail: ((Int) -> Unit)? = null,
) {
    val title = stringResource(R.string.league_lineup)
    ScreenColumn {
        val boardModifier = Modifier.weight(1f).fillMaxWidth()
        TitleBar(title, teamName)
        FormationTabs(view, controls)
        StyleTabs(view, controls)
        LetterButtons(view.buttons(), controls)
        NoticeLine(view.notice())
        RetroBoard(modifier = boardModifier) {
            LineupPlayers(view.groups(), view.maxStars(), controls, onPlayerDetail)
        }
        LineupActions(view.confirmEnabled(), controls)
    }
}

@Composable
private fun LineupActions(confirmEnabled: Boolean, controls: LineupControls) {
    val backLabel = stringResource(R.string.league_lineup_back)
    val confirmLabel = stringResource(R.string.league_lineup_confirm)
    TileRow {
        val cell = tileCell()
        RetroTile(backLabel, controls::back, cell)
        RetroTile(confirmLabel, controls::confirmLineup, cell, enabled = confirmEnabled)
    }
}

@Composable
private fun FormationTabs(view: LineupView, controls: LineupControls) {
    val tabsModifier = Modifier.horizontalScroll(rememberScrollState())
    val arrangement = Arrangement.spacedBy(MatchTheme.dimensions.smallSpacing)
    Row(modifier = tabsModifier, horizontalArrangement = arrangement) {
        view.formations().forEach { formation ->
            RetroTab(formation.label(), formation.selected(), { controls.chooseFormation(formation.index()) })
        }
    }
}

@Composable
private fun StyleTabs(view: LineupView, controls: LineupControls) {
    val tabsModifier = Modifier.horizontalScroll(rememberScrollState())
    val arrangement = Arrangement.spacedBy(MatchTheme.dimensions.smallSpacing)
    Text(stringResource(R.string.league_lineup_style), style = MaterialTheme.typography.labelLarge)
    Row(modifier = tabsModifier, horizontalArrangement = arrangement) {
        view.styles().forEach { style ->
            RetroTab(style.label(), style.selected(), { controls.chooseStyle(style.index()) })
        }
    }
}

@Composable
private fun LetterButtons(buttons: List<LineupButtonView>, controls: LineupControls) {
    val tabsModifier = Modifier.horizontalScroll(rememberScrollState())
    val arrangement = Arrangement.spacedBy(MatchTheme.dimensions.smallSpacing)
    Row(modifier = tabsModifier, horizontalArrangement = arrangement) {
        buttons.forEach { button ->
            RetroTab(
                button.label(),
                button.selected(),
                { controls.selectLetter(button.letter()) },
                enabled = button.enabled(),
            )
        }
    }
}

@Composable
private fun NoticeLine(notice: String) {
    if (notice.isBlank()) {
        return
    }
    Text(notice, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.error)
}

@Composable
private fun LineupPlayers(
    groups: List<SquadGroupView>,
    maxStars: Int,
    controls: LineupControls,
    onPlayerDetail: ((Int) -> Unit)?,
) {
    LazyColumn {
        groups.forEach { group ->
            item { SquadGroupTitle(group.title()) }
            items(group.players()) { player -> LineupPlayerRow(player, maxStars, controls, onPlayerDetail) }
        }
    }
}

@Composable
private fun LineupPlayerRow(
    player: SquadPlayerView,
    maxStars: Int,
    controls: LineupControls,
    onPlayerDetail: ((Int) -> Unit)?,
) {
    val textColor = if (player.selectable()) MatchTheme.colors.boardText else MatchTheme.colors.mutedText
    val tapModifier = tapModifierOf(player, controls)
    val openDetail = detailOpenerOf(player, onPlayerDetail)
    val rowModifier = tapModifier.fillMaxWidth().padding(vertical = MatchTheme.dimensions.smallSpacing)
    Row(modifier = rowModifier, verticalAlignment = Alignment.CenterVertically) {
        val letter = if (player.selectable()) player.letter() else UNAVAILABLE_LETTER
        val letterColor = if (player.selectable()) textColor else MaterialTheme.colorScheme.error
        PlayerNameCell(player, textColor, Modifier.weight(1f), roleAndStatusOf(player), letter, letterColor)
        PlayerMarksCell(player)
        PlayerStarsCell(player, maxStars)
        if (openDetail != null) {
            DetailAction(openDetail)
        }
    }
}

private fun roleAndStatusOf(player: SquadPlayerView): String =
    listOf(player.roleSymbol(), player.statusLabel()).filter(String::isNotBlank).joinToString(" · ")

private fun tapModifierOf(player: SquadPlayerView, controls: LineupControls): Modifier {
    if (!player.selectable()) {
        return Modifier
    }
    val assignment = assignmentOf(player, controls)
    return Modifier.clickable(role = Role.Button, onClick = assignment)
}

private fun assignmentOf(player: SquadPlayerView, controls: LineupControls): () -> Unit =
    { controls.tapPlayer(player.index()) }

private fun detailOpenerOf(player: SquadPlayerView, onPlayerDetail: ((Int) -> Unit)?): (() -> Unit)? {
    if (onPlayerDetail == null || player.youth()) {
        return null
    }
    return { onPlayerDetail(player.index()) }
}

@Composable
internal fun SquadGroupTitle(title: String) {
    val titleModifier = Modifier.padding(top = MatchTheme.dimensions.spacing)
    val style = MaterialTheme.typography.labelLarge
    Text(title, style = style, color = MatchTheme.colors.mutedText, modifier = titleModifier)
}

@Composable
internal fun PlayerNameCell(
    player: SquadPlayerView,
    textColor: Color,
    modifier: Modifier,
    detail: String = player.statusLabel(),
    letter: String = player.letter(),
    letterColor: Color = textColor,
) {
    val letterModifier = Modifier.width(LETTER_CELL_WIDTH)
    Column(modifier = modifier) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            val nameModifier = Modifier.weight(1f, fill = false)
            Text(
                letter,
                fontWeight = FontWeight.Bold,
                color = letterColor,
                maxLines = 1,
                modifier = letterModifier,
            )
            Text(
                player.name(),
                style = MaterialTheme.typography.bodyMedium,
                color = textColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = nameModifier,
            )
        }
        StatusLine(detail)
    }
}

@Composable
internal fun PlayerMarksCell(player: SquadPlayerView) {
    val outOfPositionMark = if (player.outOfPosition()) OUT_OF_POSITION_MARK else ""
    val outOfPositionDescription = stringResource(R.string.dugout_out_of_position)
    val contractDescription = stringResource(R.string.league_contract_expiring_description)
    val primary = MaterialTheme.colorScheme.primary
    val error = MaterialTheme.colorScheme.error
    val muted = MatchTheme.colors.mutedText
    Row(modifier = Modifier.width(MARKS_CELL_WIDTH)) {
        MarkSlot(outOfPositionMark, error, outOfPositionDescription)
        MarkSlot(player.contractMark(), muted, contractDescription)
        MarkSlot(player.saleMark(), primary, null)
    }
}

@Composable
private fun MarkSlot(mark: String, color: Color, description: String?) {
    val describedModifier = describedModifierOf(mark, description)
    val slotModifier = describedModifier.width(MARK_SLOT_WIDTH)
    Text(
        mark,
        fontWeight = FontWeight.Bold,
        color = color,
        maxLines = 1,
        textAlign = TextAlign.Center,
        modifier = slotModifier,
    )
}

private fun describedModifierOf(mark: String, description: String?): Modifier {
    if (mark.isBlank() || description == null) {
        return Modifier
    }
    return Modifier.semantics { contentDescription = description }
}

@Composable
private fun StatusLine(status: String) {
    if (status.isBlank()) {
        return
    }
    val statusModifier = Modifier.padding(start = LETTER_CELL_WIDTH)
    val style = MaterialTheme.typography.bodySmall
    Text(
        status,
        style = style,
        color = MatchTheme.colors.mutedText,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = statusModifier,
    )
}
