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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import org.tasktelemetry.matchsimulator.android.R
import org.tasktelemetry.matchsimulator.android.theme.InfoBar
import org.tasktelemetry.matchsimulator.android.theme.MatchTheme
import org.tasktelemetry.matchsimulator.android.theme.RetroBoard
import org.tasktelemetry.matchsimulator.android.theme.RetroTab
import org.tasktelemetry.matchsimulator.android.theme.RetroTile
import org.tasktelemetry.matchsimulator.android.theme.ScreenColumn
import org.tasktelemetry.matchsimulator.android.theme.TitleBar
import org.tasktelemetry.matchsimulator.league.presentation.MarketLineView
import org.tasktelemetry.matchsimulator.league.presentation.MarketView

private val ROLE_SYMBOL_CELL_WIDTH = 32.dp
private val PRICE_CELL_WIDTH = 80.dp

@Composable
fun MarketScreen(state: LeagueScreenState.Market, controls: LeagueControls) {
    val view = state.view
    val doneLabel = stringResource(R.string.league_done)
    val selectedBand = state.bandLabelIndex
    val selectedRole = state.roleLabelIndex
    ScreenColumn {
        val boardModifier = Modifier.weight(1f).fillMaxWidth()
        TitleBar(view.title(), null)
        InfoBar(view.balanceLine())
        ClosedNotice(view.closedLine())
        FilterTabs(view.bandLabels(), selectedBand) { index -> controls.filterMarket(index, selectedRole) }
        FilterTabs(view.roleLabels(), selectedRole) { index -> controls.filterMarket(selectedBand, index) }
        RetroBoard(modifier = boardModifier) {
            MarketLines(view, controls)
        }
        RetroTile(doneLabel, controls::back, Modifier.fillMaxWidth())
    }
}

@Composable
private fun ClosedNotice(line: String) {
    if (line.isBlank()) {
        return
    }
    InfoBar(line)
}

@Composable
private fun FilterTabs(labels: List<String>, selectedIndex: Int, onSelect: (Int) -> Unit) {
    val scrollState = rememberScrollState()
    val tabsModifier = Modifier.horizontalScroll(scrollState)
    val arrangement = Arrangement.spacedBy(MatchTheme.dimensions.smallSpacing)
    Row(modifier = tabsModifier, horizontalArrangement = arrangement) {
        labels.forEachIndexed { index, label ->
            RetroTab(label, index == selectedIndex, { onSelect(index) })
        }
    }
}

@Composable
private fun MarketLines(view: MarketView, controls: LeagueControls) {
    if (view.lines().isEmpty()) {
        Text(view.emptyLine(), style = MaterialTheme.typography.bodyMedium, color = MatchTheme.colors.boardText)
        return
    }
    LazyColumn {
        items(view.lines()) { line -> MarketRow(line, controls) }
    }
}

@Composable
private fun MarketRow(line: MarketLineView, controls: LeagueControls) {
    val dimensions = MatchTheme.dimensions
    val boardText = MatchTheme.colors.boardText
    val rowModifier = Modifier
        .fillMaxWidth()
        .clickable(role = Role.Button) { controls.openMarketPlayer(line.playerId()) }
        .padding(vertical = dimensions.smallSpacing)
    Row(modifier = rowModifier, verticalAlignment = Alignment.CenterVertically) {
        val nameModifier = Modifier.weight(1f)
        val roleModifier = Modifier.width(ROLE_SYMBOL_CELL_WIDTH)
        val priceModifier = Modifier.width(PRICE_CELL_WIDTH)
        MarketNameCell(line, boardText, nameModifier)
        Text(
            line.roleSymbol(),
            style = MaterialTheme.typography.bodyMedium,
            color = boardText,
            maxLines = 1,
            modifier = roleModifier,
        )
        Text(
            line.priceLabel(),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.primary,
            maxLines = 1,
            textAlign = TextAlign.End,
            modifier = priceModifier,
        )
        RatingStarsCell(line.stars(), line.maxStars())
    }
}

@Composable
private fun MarketNameCell(line: MarketLineView, textColor: Color, modifier: Modifier) {
    Column(modifier = modifier) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            val nameModifier = Modifier.weight(1f, fill = false)
            Text(
                line.name(),
                style = MaterialTheme.typography.bodyMedium,
                color = textColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = nameModifier,
            )
            SaleMark(line.saleMark())
        }
        Text(line.detailLine(), style = MaterialTheme.typography.bodySmall, color = MatchTheme.colors.mutedText)
    }
}
