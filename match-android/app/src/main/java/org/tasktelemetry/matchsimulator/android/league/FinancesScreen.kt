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
import androidx.compose.ui.text.style.TextAlign
import org.tasktelemetry.matchsimulator.android.R
import org.tasktelemetry.matchsimulator.android.theme.InfoBar
import org.tasktelemetry.matchsimulator.android.theme.MatchTheme
import org.tasktelemetry.matchsimulator.android.theme.RetroTile
import org.tasktelemetry.matchsimulator.android.theme.ScreenColumn
import org.tasktelemetry.matchsimulator.android.theme.TitleBar
import org.tasktelemetry.matchsimulator.league.presentation.FinancesLineView
import org.tasktelemetry.matchsimulator.league.presentation.FinancesView

private const val CAUSE_WEIGHT = 2f
private const val AMOUNT_WEIGHT = 1f

@Composable
fun FinancesScreen(state: LeagueScreenState.Finances, controls: LeagueControls) {
    val view = state.view
    val doneLabel = stringResource(R.string.league_done)
    val spacing = Arrangement.spacedBy(MatchTheme.dimensions.smallSpacing)
    ScreenColumn {
        val scrollModifier = Modifier.weight(1f).verticalScroll(rememberScrollState())
        TitleBar(view.title(), null)
        InfoBar(view.bandLine())
        Column(modifier = scrollModifier, verticalArrangement = spacing) {
            Text(view.balanceLine(), style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold)
            FinancesLine(view.payrollLine())
            FinancesLine(view.expiringLine())
            FinancesLine(view.managementLine())
            MovementsSection(view)
        }
        RetroTile(doneLabel, controls::back, Modifier.fillMaxWidth())
    }
}

@Composable
private fun FinancesLine(text: String) {
    if (text.isBlank()) {
        return
    }
    Text(text, style = MaterialTheme.typography.bodyMedium)
}

@Composable
private fun MovementsSection(view: FinancesView) {
    if (view.movementLines().isEmpty()) {
        return
    }
    Text(view.movementsTitle(), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
    view.movementLines().forEach { line -> MovementRow(line) }
}

@Composable
private fun MovementRow(line: FinancesLineView) {
    val style = MaterialTheme.typography.bodyMedium
    val rowModifier = Modifier.fillMaxWidth()
    Row(modifier = rowModifier) {
        val causeModifier = Modifier.weight(CAUSE_WEIGHT)
        val amountModifier = Modifier.weight(AMOUNT_WEIGHT)
        Text(line.cause(), style = style, modifier = causeModifier)
        Text(line.amount(), style = style, textAlign = TextAlign.End, modifier = amountModifier)
        Text(line.balanceAfter(), style = style, textAlign = TextAlign.End, modifier = amountModifier)
    }
}
