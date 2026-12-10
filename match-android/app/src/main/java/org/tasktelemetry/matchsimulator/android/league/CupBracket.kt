package org.tasktelemetry.matchsimulator.android.league

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import org.tasktelemetry.matchsimulator.android.R
import org.tasktelemetry.matchsimulator.android.theme.MatchTheme
import org.tasktelemetry.matchsimulator.league.presentation.CupBracketColumnView
import org.tasktelemetry.matchsimulator.league.presentation.CupBracketSlotView
import org.tasktelemetry.matchsimulator.league.presentation.CupTieView

@Composable
fun CupBracket(columns: List<CupBracketColumnView>, onOpenTeam: (String) -> Unit, modifier: Modifier) {
    val horizontalState = rememberScrollState()
    val verticalState = rememberScrollState()
    val scrollModifier = modifier.verticalScroll(verticalState).horizontalScroll(horizontalState)
    Column(modifier = scrollModifier) {
        BracketHeaders(columns)
        BracketBody(columns, onOpenTeam)
    }
}

@Composable
private fun BracketHeaders(columns: List<CupBracketColumnView>) {
    val dimensions = MatchTheme.dimensions
    val columnModifier = Modifier.width(dimensions.cupSlotWidth)
    val connectorGap = Modifier.width(dimensions.cupConnectorWidth)
    Row(verticalAlignment = Alignment.CenterVertically) {
        columns.forEachIndexed { index, column ->
            if (index > 0) {
                Spacer(connectorGap)
            }
            Text(
                column.name(),
                style = MaterialTheme.typography.bodyMedium,
                color = MatchTheme.colors.boardText,
                textAlign = TextAlign.Center,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = columnModifier,
            )
        }
    }
}

@Composable
private fun BracketBody(columns: List<CupBracketColumnView>, onOpenTeam: (String) -> Unit) {
    val dimensions = MatchTheme.dimensions
    val firstColumnSlots = columns.first().slots().size
    val bodyHeight = dimensions.cupSlotHeight * firstColumnSlots
    Row(modifier = Modifier.height(bodyHeight)) {
        columns.forEachIndexed { index, column ->
            if (index > 0) {
                val feedingSlots = columns[index - 1].slots().size
                BracketConnectors(feedingSlots)
            }
            BracketColumn(column, onOpenTeam)
        }
    }
}

@Composable
private fun BracketColumn(column: CupBracketColumnView, onOpenTeam: (String) -> Unit) {
    val dimensions = MatchTheme.dimensions
    val columnModifier = Modifier.width(dimensions.cupSlotWidth).fillMaxHeight()
    Column(modifier = columnModifier, verticalArrangement = Arrangement.SpaceAround) {
        column.slots().forEach { slot -> BracketSlot(slot, onOpenTeam) }
    }
}

@Composable
private fun BracketConnectors(feedingSlots: Int) {
    val dimensions = MatchTheme.dimensions
    val lineColor = MatchTheme.colors.boardText
    val connectorModifier = Modifier.width(dimensions.cupConnectorWidth).fillMaxHeight()
    Canvas(modifier = connectorModifier) {
        val lineWidth = dimensions.cupLineWidth.toPx()
        drawConnectors(feedingSlots, lineColor, lineWidth)
    }
}

private fun DrawScope.drawConnectors(feedingSlots: Int, color: Color, lineWidth: Float) {
    val cellHeight = size.height / feedingSlots
    val middleX = size.width / 2
    repeat(feedingSlots / 2) { pair ->
        val upperY = (2 * pair + 0.5f) * cellHeight
        val lowerY = (2 * pair + 1.5f) * cellHeight
        val meetingY = (upperY + lowerY) / 2
        drawLine(color, Offset(0f, upperY), Offset(middleX, upperY), lineWidth)
        drawLine(color, Offset(0f, lowerY), Offset(middleX, lowerY), lineWidth)
        drawLine(color, Offset(middleX, upperY), Offset(middleX, lowerY), lineWidth)
        drawLine(color, Offset(middleX, meetingY), Offset(size.width, meetingY), lineWidth)
    }
}

@Composable
private fun BracketSlot(slot: CupBracketSlotView, onOpenTeam: (String) -> Unit) {
    if (slot is CupBracketSlotView.Played) {
        PlayedSlot(slot.tie(), onOpenTeam)
        return
    }
    EmptySlot()
}

@Composable
private fun slotFrame(userTie: Boolean): Modifier {
    val colors = MatchTheme.colors
    val dimensions = MatchTheme.dimensions
    val slotBackground = if (userTie) colors.userRowBackground else Color.Transparent
    return Modifier
        .fillMaxWidth()
        .height(dimensions.cupSlotHeight)
        .padding(vertical = dimensions.smallSpacing)
        .background(slotBackground)
        .border(dimensions.cupLineWidth, colors.mutedText)
        .padding(dimensions.smallSpacing)
}

@Composable
private fun PlayedSlot(tie: CupTieView, onOpenTeam: (String) -> Unit) {
    val colors = MatchTheme.colors
    val textColor = if (tie.userTie()) colors.userRowText else colors.boardText
    val homeGoals = tie.homeGoals().toString()
    val awayGoals = tie.awayGoals().toString()
    val homeFontWeight = fontWeightOf(tie, tie.homeTeam())
    val awayFontWeight = fontWeightOf(tie, tie.awayTeam())
    val homeTeam = tie.homeTeam()
    val awayTeam = tie.awayTeam()
    Column(modifier = slotFrame(tie.userTie()), verticalArrangement = Arrangement.Center) {
        SlotTeamLine(homeTeam, homeGoals, homeFontWeight, textColor) { onOpenTeam(homeTeam) }
        SlotTeamLine(awayTeam, awayGoals, awayFontWeight, textColor) { onOpenTeam(awayTeam) }
        if (tie.shootoutLine().isNotEmpty()) {
            SlotShootoutLine(tie.shootoutLine(), textColor)
        }
    }
}

@Composable
private fun SlotTeamLine(
    team: String,
    goals: String,
    fontWeight: FontWeight,
    textColor: Color,
    onOpen: () -> Unit,
) {
    val style = MaterialTheme.typography.bodySmall
    Row(verticalAlignment = Alignment.CenterVertically) {
        val teamModifier = Modifier.weight(1f).clickable(onClick = onOpen)
        Text(
            team,
            style = style,
            fontWeight = fontWeight,
            color = textColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = teamModifier,
        )
        Text(goals, style = style, fontWeight = fontWeight, color = textColor, maxLines = 1)
    }
}

@Composable
private fun SlotShootoutLine(line: String, textColor: Color) {
    Text(
        line,
        style = MaterialTheme.typography.bodySmall,
        color = textColor,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
    )
}

@Composable
private fun EmptySlot() {
    val emptyMark = stringResource(R.string.league_cup_empty_slot)
    Box(modifier = slotFrame(false), contentAlignment = Alignment.Center) {
        Text(
            emptyMark,
            style = MaterialTheme.typography.bodyMedium,
            color = MatchTheme.colors.mutedText,
        )
    }
}
