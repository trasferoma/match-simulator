package org.tasktelemetry.matchsimulator.android.dugout

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import org.tasktelemetry.matchsimulator.android.R
import org.tasktelemetry.matchsimulator.android.theme.InfoBar
import org.tasktelemetry.matchsimulator.android.theme.MatchTheme
import org.tasktelemetry.matchsimulator.android.theme.RetroBoard
import org.tasktelemetry.matchsimulator.android.theme.RetroMenu
import org.tasktelemetry.matchsimulator.android.theme.RetroTile
import org.tasktelemetry.matchsimulator.android.theme.ScreenColumn
import org.tasktelemetry.matchsimulator.android.theme.TileRow
import org.tasktelemetry.matchsimulator.android.theme.TitleBar
import org.tasktelemetry.matchsimulator.android.theme.tileCell
import org.tasktelemetry.matchsimulator.dugout.DugoutView
import org.tasktelemetry.matchsimulator.dugout.MoveReply
import org.tasktelemetry.matchsimulator.dugout.RosterKind
import org.tasktelemetry.matchsimulator.dugout.RosterRow
import org.tasktelemetry.matchsimulator.dugout.RosterSection
import org.tasktelemetry.matchsimulator.dugout.StarRater
import org.tasktelemetry.matchsimulator.summary.report.MomentReadingView

private const val PART_SEPARATOR = " · "
private const val FILLED_STAR = "★"
private const val EMPTY_STAR = "☆"
private const val OUT_OF_POSITION_MARK = "!"

@Composable
fun DugoutScreen(dugout: DugoutState, scoreLine: String, controls: DugoutControls) {
    var leavingNumber by rememberSaveable { mutableStateOf<Int?>(null) }
    val tapRow = { kind: RosterKind, number: Int ->
        val step = SubstitutionPick(leavingNumber).tapped(kind, number)
        when (step) {
            is SubstitutionStep.Picking -> leavingNumber = step.pick.leavingNumber
            is SubstitutionStep.Ready -> {
                leavingNumber = null
                controls.substitute(step.leavingNumber, step.enteringNumber)
            }
        }
    }
    val proposal = dugout.proposal
    if (proposal != null) {
        FormationProposalDialog(proposal, onConfirm = controls::confirmProposal, onDrop = controls::dropProposal)
    }
    val lastReply = dugout.lastReply
    ScreenColumn {
        Header(dugout.view.header())
        InfoBar(scoreLine)
        if (lastReply != null) {
            LastReply(lastReply)
        }
        DugoutBody(dugout.view, dugout.reading, SubstitutionPick(leavingNumber), controls, tapRow, Modifier.weight(1f))
        DugoutActions(controls)
    }
}

@Composable
private fun DugoutBody(
    view: DugoutView,
    reading: MomentReadingView?,
    pick: SubstitutionPick,
    controls: DugoutControls,
    onRowTap: (RosterKind, Int) -> Unit,
    modifier: Modifier,
) {
    val hint = stringResource(R.string.dugout_substitution_hint)
    val arrangement = Arrangement.spacedBy(MatchTheme.dimensions.smallSpacing)
    RetroBoard(modifier = modifier.fillMaxWidth()) {
        LazyColumn(verticalArrangement = arrangement) {
            item { Lines(view.plannedMoves()) }
            if (reading != null) {
                item { MomentReadingSector(reading) }
            }
            item { Choices(view, controls) }
            item { Text(hint, style = MaterialTheme.typography.bodySmall, color = MatchTheme.colors.mutedText) }
            view.sections().forEach { section ->
                item { SectionTitle(section) }
                items(section.rows()) { row -> RosterRowItem(section.kind(), row, pick, onRowTap) }
            }
        }
    }
}

@Composable
private fun Header(lines: List<String>) {
    Column(verticalArrangement = Arrangement.spacedBy(MatchTheme.dimensions.smallSpacing)) {
        lines.take(1).forEach { TitleBar(it, null) }
        lines.drop(1).forEach { Text(it, style = MaterialTheme.typography.bodySmall, color = MatchTheme.colors.mutedText) }
    }
}

@Composable
private fun LastReply(reply: MoveReply) {
    if (reply.accepted()) {
        InfoBar(reply.text())
        return
    }
    val dimensions = MatchTheme.dimensions
    val shape = RoundedCornerShape(dimensions.smallSpacing)
    Text(
        reply.text(),
        style = MaterialTheme.typography.bodyMedium,
        fontWeight = FontWeight.SemiBold,
        color = MaterialTheme.colorScheme.error,
        modifier = Modifier
            .fillMaxWidth()
            .background(MatchTheme.colors.refusedReplyBackground, shape)
            .padding(dimensions.smallSpacing),
    )
}

@Composable
private fun Lines(lines: List<String>) {
    Column {
        lines.forEach { Text(it, style = MaterialTheme.typography.bodyMedium, color = MatchTheme.colors.boardText) }
    }
}

@Composable
private fun MomentReadingSector(reading: MomentReadingView) {
    val sectorTitle = stringResource(R.string.dugout_reading_title)
    Column(verticalArrangement = Arrangement.spacedBy(MatchTheme.dimensions.smallSpacing)) {
        Text(sectorTitle, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = MatchTheme.colors.tileText)
        Text(reading.title(), style = MaterialTheme.typography.bodySmall, color = MatchTheme.colors.mutedText)
        reading.lines().forEach { MomentReadingLine(it) }
        if (reading.lines().isEmpty()) {
            Text(reading.emptyText(), style = MaterialTheme.typography.bodyMedium, color = MatchTheme.colors.boardText)
            if (reading.baseLine().isNotBlank()) {
                Text(reading.baseLine(), style = MaterialTheme.typography.bodySmall, color = MatchTheme.colors.mutedText)
            }
        }
    }
}

@Composable
private fun MomentReadingLine(line: MomentReadingView.Line) {
    val textColor = if (line.critical()) MatchTheme.colors.errorText else MatchTheme.colors.boardText
    Column {
        Text(line.text(), style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, color = textColor)
        if (line.adviceText().isNotBlank()) {
            Text(line.adviceText(), style = MaterialTheme.typography.bodySmall, color = MatchTheme.colors.mutedText)
        }
    }
}

@Composable
private fun Choices(view: DugoutView, controls: DugoutControls) {
    val formationTitle = stringResource(R.string.dugout_formation_list)
    val styleTitle = stringResource(R.string.dugout_style_list)
    val formationChoices = view.formationChoices()
    val styleChoices = view.styleChoices()
    TileRow {
        val cell = tileCell()
        if (formationChoices.isNotEmpty()) {
            val formationLabels = formationChoices.map { it.label() }
            val proposeFormation = { index: Int -> controls.proposeFormation(formationChoices[index].formation()) }
            RetroMenu(formationTitle, formationLabels, proposeFormation, cell)
        }
        val styleLabels = styleChoices.map { it.label() }
        val changeStyle = { index: Int -> controls.changeStyle(styleChoices[index].style()) }
        RetroMenu(styleTitle, styleLabels, changeStyle, cell)
    }
}

@Composable
private fun SectionTitle(section: RosterSection) {
    Text(
        section.title(),
        style = MaterialTheme.typography.titleSmall,
        fontWeight = FontWeight.Bold,
        color = MatchTheme.colors.tileText,
        modifier = Modifier.padding(top = MatchTheme.dimensions.smallSpacing),
    )
}

@Composable
private fun RosterRowItem(
    kind: RosterKind,
    row: RosterRow,
    pick: SubstitutionPick,
    onRowTap: (RosterKind, Int) -> Unit,
) {
    val colors = MatchTheme.colors
    val dimensions = MatchTheme.dimensions
    val isLeaving = pick.isLeaving(row.number())
    val background = if (isLeaving) colors.userRowBackground else Color.Transparent
    val textColor = if (isLeaving) colors.userRowText else colors.boardText
    val starsDescription = stringResource(R.string.dugout_stars_description, row.stars(), StarRater.MAX_STARS)
    val outOfPositionDescription = stringResource(R.string.dugout_out_of_position)
    val description = row.position().ifBlank { row.role() }
    val status = listOf(row.fatigue(), row.caution(), row.unavailableReason()).filter(String::isNotBlank)
    val detailParts = listOf(starsOf(row), description) + status
    val detailText = detailParts.joinToString(PART_SEPARATOR)
    val detailDescription = (listOf(starsDescription, description) + status).joinToString(PART_SEPARATOR)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(background)
            .clickable(enabled = kind != RosterKind.UNAVAILABLE) { onRowTap(kind, row.number()) }
            .padding(dimensions.smallSpacing),
    ) {
        Row {
            Text("${row.number()}  ${row.name()}", fontWeight = FontWeight.SemiBold, color = textColor)
            LetterMark(row, textColor)
            if (row.outOfPosition()) {
                Text(
                    " $OUT_OF_POSITION_MARK",
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.semantics { contentDescription = outOfPositionDescription },
                )
            }
        }
        Text(
            detailText,
            style = MaterialTheme.typography.bodySmall,
            color = textColor,
            modifier = Modifier.semantics { contentDescription = detailDescription },
        )
    }
}

@Composable
private fun LetterMark(row: RosterRow, textColor: Color) {
    val letter = row.letter()
    if (letter.isBlank()) {
        return
    }
    val color = if (row.letterEnabled()) textColor else MatchTheme.colors.mutedText
    Text(" $letter", fontWeight = FontWeight.Bold, color = color)
}

private fun starsOf(row: RosterRow): String =
    FILLED_STAR.repeat(row.stars()) + EMPTY_STAR.repeat(StarRater.MAX_STARS - row.stars())

@Composable
private fun DugoutActions(controls: DugoutControls) {
    val undoLabel = stringResource(R.string.dugout_undo)
    val resumeLabel = stringResource(R.string.dugout_resume)
    TileRow {
        val cell = tileCell()
        RetroTile(undoLabel, controls::undoMoves, cell)
        RetroTile(resumeLabel, controls::resume, cell)
    }
}
