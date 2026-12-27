package org.tasktelemetry.matchsimulator.android.league

import androidx.annotation.StringRes
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import org.tasktelemetry.matchsimulator.android.R
import org.tasktelemetry.matchsimulator.android.theme.MatchTheme
import org.tasktelemetry.matchsimulator.android.theme.RetroBoard
import org.tasktelemetry.matchsimulator.android.theme.RetroText
import org.tasktelemetry.matchsimulator.android.theme.ScreenColumn
import org.tasktelemetry.matchsimulator.android.theme.retroTextStyle
import org.tasktelemetry.matchsimulator.league.past.PastProgress

private const val OVERALL_FINAL_VALUE = 100
private const val OVERALL_WIDTH_FRACTION = 0.5f
private const val ADVANCEMENT_TRANSITION_MILLIS = 800

private val COLUMN_LABELS = listOf(
    R.string.league_generation_goalkeeper,
    R.string.league_generation_defender,
    R.string.league_generation_midfield,
    R.string.league_generation_forward,
)

private val SERIES_LABELS = listOf(
    R.string.league_generation_series_a,
    R.string.league_generation_series_b,
    R.string.league_generation_series_c,
)

@Composable
fun LeagueGenerationScreen(progress: PastProgress?) {
    val plan = remember { GenerationCountersPlan.decorative(SERIES_LABELS.size, COLUMN_LABELS.size) }
    val targetFraction = completedFraction(progress)
    val transition = tween<Float>(ADVANCEMENT_TRANSITION_MILLIS, easing = LinearEasing)
    val fraction by animateFloatAsState(targetFraction, transition, label = "generationAdvancement")
    KeepScreenOn()
    ScreenColumn {
        MessagePanel()
        CountersGrid(plan, fraction)
        OverallCounter(fraction)
        if (progress != null) {
            AdvancementLines(progress)
        }
    }
}

@Composable
private fun KeepScreenOn() {
    val view = LocalView.current
    DisposableEffect(view) {
        view.keepScreenOn = true
        onDispose { view.keepScreenOn = false }
    }
}

@Composable
private fun MessagePanel() {
    val message = stringResource(R.string.league_generation_message)
    val textStyle = MaterialTheme.typography.titleMedium.copy(color = MatchTheme.colors.boardText)
    RetroBoard(modifier = Modifier.fillMaxWidth()) {
        RetroText(message, style = textStyle, modifier = Modifier.padding(MatchTheme.dimensions.spacing))
    }
}

@Composable
private fun CountersGrid(plan: GenerationCountersPlan, fraction: Float) {
    RetroBoard(modifier = Modifier.fillMaxWidth()) {
        ColumnHeaders()
        plan.rows.forEachIndexed { index, finalValues ->
            SeriesRow(SERIES_LABELS[index], finalValues, fraction)
        }
    }
}

@Composable
private fun ColumnHeaders() {
    val textStyle = MaterialTheme.typography.labelSmall.copy(color = MatchTheme.colors.boardText)
    GridRow {
        LabelSpace()
        COLUMN_LABELS.forEach { label ->
            val text = stringResource(label)
            RetroText(text, style = textStyle, modifier = Modifier.weight(1f), textAlign = TextAlign.Center)
        }
    }
}

@Composable
private fun SeriesRow(@StringRes label: Int, finalValues: List<Int>, fraction: Float) {
    val text = stringResource(label)
    val textStyle = MaterialTheme.typography.labelMedium.copy(color = MatchTheme.colors.boardText)
    GridRow {
        RetroText(text, style = textStyle, modifier = Modifier.weight(MatchTheme.dimensions.generationLabelWeight))
        finalValues.forEach { finalValue -> CounterCell(finalValue, fraction) }
    }
}

@Composable
private fun GridRow(content: @Composable RowScope.() -> Unit) {
    val spacing = MatchTheme.dimensions.smallSpacing
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = spacing),
        horizontalArrangement = Arrangement.spacedBy(spacing),
        verticalAlignment = Alignment.CenterVertically,
        content = content,
    )
}

@Composable
private fun RowScope.LabelSpace() {
    Box(modifier = Modifier.weight(MatchTheme.dimensions.generationLabelWeight))
}

@Composable
private fun RowScope.CounterCell(finalValue: Int, fraction: Float) {
    val value = countedValue(finalValue, fraction)
    CounterBox(value.toString(), Modifier.weight(1f))
}

@Composable
private fun OverallCounter(fraction: Float) {
    val value = countedValue(OVERALL_FINAL_VALUE, fraction)
    val text = stringResource(R.string.league_generation_overall_percent, value)
    Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        CounterBox(text, Modifier.fillMaxWidth(OVERALL_WIDTH_FRACTION))
    }
}

@Composable
private fun CounterBox(text: String, modifier: Modifier) {
    val colors = MatchTheme.colors
    val textStyle = retroTextStyle(colors.tileText)
    val boxModifier = modifier
        .height(MatchTheme.dimensions.generationCellHeight)
        .background(colors.screenBackground)
    Box(modifier = boxModifier, contentAlignment = Alignment.Center) {
        RetroText(text, style = textStyle, textAlign = TextAlign.Center, maxLines = 1)
    }
}

@Composable
private fun AdvancementLines(progress: PastProgress) {
    val season = stringResource(R.string.league_past_season, progress.seasonNumber(), progress.seasonCount())
    val round = stringResource(R.string.league_past_round, progress.playedRounds(), progress.roundCount())
    val lineModifier = Modifier.fillMaxWidth()
    Text(season, modifier = lineModifier, style = MaterialTheme.typography.bodyLarge, textAlign = TextAlign.Center)
    Text(round, modifier = lineModifier, style = MaterialTheme.typography.bodyMedium, textAlign = TextAlign.Center)
}
