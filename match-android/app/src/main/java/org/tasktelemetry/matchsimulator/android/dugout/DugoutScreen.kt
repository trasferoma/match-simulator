package org.tasktelemetry.matchsimulator.android.dugout

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import org.tasktelemetry.matchsimulator.android.R
import org.tasktelemetry.matchsimulator.android.theme.MatchTheme
import org.tasktelemetry.matchsimulator.android.theme.ScreenColumn
import org.tasktelemetry.matchsimulator.dugout.DugoutView
import org.tasktelemetry.matchsimulator.dugout.MoveReply
import org.tasktelemetry.matchsimulator.dugout.RosterKind
import org.tasktelemetry.matchsimulator.dugout.RosterRow
import org.tasktelemetry.matchsimulator.dugout.RosterSection
import org.tasktelemetry.matchsimulator.dugout.StarRater

private const val PART_SEPARATOR = " · "
private const val FILLED_STAR = "★"
private const val EMPTY_STAR = "☆"
private const val OUT_OF_POSITION_MARK = "!"

@Composable
fun DugoutScreen(dugout: DugoutState, controls: DugoutControls) {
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
        if (lastReply != null) {
            LastReply(lastReply)
        }
        DugoutBody(dugout.view, SubstitutionPick(leavingNumber), controls, tapRow, Modifier.weight(1f))
        DugoutActions(controls)
    }
}

@Composable
private fun DugoutBody(
    view: DugoutView,
    pick: SubstitutionPick,
    controls: DugoutControls,
    onRowTap: (RosterKind, Int) -> Unit,
    modifier: Modifier,
) {
    val hint = stringResource(R.string.dugout_substitution_hint)
    LazyColumn(modifier = modifier, verticalArrangement = Arrangement.spacedBy(MatchTheme.dimensions.smallSpacing)) {
        item { Lines(view.plannedMoves()) }
        item { Choices(view, controls) }
        item { Text(hint, style = MaterialTheme.typography.bodySmall, color = MatchTheme.colors.mutedText) }
        view.sections().forEach { section ->
            item { SectionTitle(section) }
            items(section.rows()) { row -> RosterRowItem(section.kind(), row, pick, onRowTap) }
        }
    }
}

@Composable
private fun Header(lines: List<String>) {
    Column {
        lines.forEachIndexed { index, line ->
            if (index == 0) {
                Text(line, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            } else {
                Text(line, style = MaterialTheme.typography.bodySmall, color = MatchTheme.colors.mutedText)
            }
        }
    }
}

@Composable
private fun LastReply(reply: MoveReply) {
    val dimensions = MatchTheme.dimensions
    val shape = RoundedCornerShape(dimensions.smallSpacing)
    val background = if (reply.accepted()) Color.Transparent else MatchTheme.colors.refusedReplyBackground
    val color = if (reply.accepted()) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.error
    Text(
        reply.text(),
        style = MaterialTheme.typography.bodyMedium,
        fontWeight = FontWeight.SemiBold,
        color = color,
        modifier = Modifier
            .fillMaxWidth()
            .background(background, shape)
            .padding(dimensions.smallSpacing),
    )
}

@Composable
private fun Lines(lines: List<String>) {
    Column {
        lines.forEach { Text(it, style = MaterialTheme.typography.bodyMedium) }
    }
}

@Composable
private fun Choices(view: DugoutView, controls: DugoutControls) {
    val formationTitle = stringResource(R.string.dugout_formation_list)
    val styleTitle = stringResource(R.string.dugout_style_list)
    val formationChoices = view.formationChoices()
    val styleChoices = view.styleChoices()
    Row(horizontalArrangement = Arrangement.spacedBy(MatchTheme.dimensions.spacing)) {
        if (formationChoices.isNotEmpty()) {
            val formationLabels = formationChoices.map { it.label() }
            ChoiceList(formationTitle, formationLabels, Modifier.weight(1f)) { index ->
                controls.proposeFormation(formationChoices[index].formation())
            }
        }
        val styleLabels = styleChoices.map { it.label() }
        ChoiceList(styleTitle, styleLabels, Modifier.weight(1f)) { index ->
            controls.changeStyle(styleChoices[index].style())
        }
    }
}

@Composable
private fun ChoiceList(title: String, labels: List<String>, modifier: Modifier, onChosen: (Int) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    Box(modifier = modifier) {
        OutlinedButton(onClick = { expanded = true }, modifier = Modifier.fillMaxWidth()) {
            Text(title)
        }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            labels.forEachIndexed { index, label ->
                DropdownMenuItem(
                    text = { Text(label) },
                    onClick = {
                        expanded = false
                        onChosen(index)
                    },
                )
            }
        }
    }
}

@Composable
private fun SectionTitle(section: RosterSection) {
    Text(
        section.title(),
        style = MaterialTheme.typography.titleSmall,
        fontWeight = FontWeight.Bold,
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
    val dimensions = MatchTheme.dimensions
    val shape = RoundedCornerShape(dimensions.smallSpacing)
    val background = if (pick.isLeaving(row.number())) MatchTheme.colors.selectedRowBackground else Color.Transparent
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
            .background(background, shape)
            .clickable(enabled = kind != RosterKind.UNAVAILABLE) { onRowTap(kind, row.number()) }
            .padding(dimensions.smallSpacing),
    ) {
        Row {
            Text("${row.number()}  ${row.name()}", fontWeight = FontWeight.SemiBold)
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
            modifier = Modifier.semantics { contentDescription = detailDescription },
        )
    }
}

private fun starsOf(row: RosterRow): String =
    FILLED_STAR.repeat(row.stars()) + EMPTY_STAR.repeat(StarRater.MAX_STARS - row.stars())

@Composable
private fun DugoutActions(controls: DugoutControls) {
    val undoLabel = stringResource(R.string.dugout_undo)
    val resumeLabel = stringResource(R.string.dugout_resume)
    Row(horizontalArrangement = Arrangement.spacedBy(MatchTheme.dimensions.spacing)) {
        OutlinedButton(onClick = controls::undoMoves, modifier = Modifier.weight(1f)) { Text(undoLabel) }
        Button(onClick = controls::resume, modifier = Modifier.weight(1f)) { Text(resumeLabel) }
    }
}
