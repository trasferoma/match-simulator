package org.tasktelemetry.matchsimulator.android.league

import androidx.annotation.StringRes
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import org.tasktelemetry.matchsimulator.android.R
import org.tasktelemetry.matchsimulator.android.theme.MatchTheme
import org.tasktelemetry.matchsimulator.android.theme.RetroBoard
import org.tasktelemetry.matchsimulator.android.theme.RetroText
import org.tasktelemetry.matchsimulator.android.theme.RetroTile
import org.tasktelemetry.matchsimulator.android.theme.ScreenColumn
import org.tasktelemetry.matchsimulator.android.theme.retroTextStyle

private const val OVERALL_FINAL_VALUE = 100
private const val OVERALL_WIDTH_FRACTION = 0.5f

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

private val DO_NOTHING: () -> Unit = {}

@Composable
fun LeagueGenerationScreen(animated: Boolean, onFinished: () -> Unit) {
    val plan = remember { GenerationCountersPlan.decorative(SERIES_LABELS.size, COLUMN_LABELS.size) }
    var countersStopped by remember { mutableStateOf(false) }
    ScreenColumn {
        MessagePanel()
        CountersGrid(plan, animated)
        OverallCounter(plan.longestDurationMillis, animated) { countersStopped = true }
        if (countersStopped) {
            DoneButton(onFinished)
        }
    }
}

@Composable
private fun DoneButton(onClick: () -> Unit) {
    val label = stringResource(R.string.league_done)
    Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        RetroTile(label, onClick, Modifier.fillMaxWidth(OVERALL_WIDTH_FRACTION))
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
private fun CountersGrid(plan: GenerationCountersPlan, animated: Boolean) {
    RetroBoard(modifier = Modifier.fillMaxWidth()) {
        ColumnHeaders()
        plan.rows.forEachIndexed { index, counters ->
            SeriesRow(SERIES_LABELS[index], counters, animated)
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
private fun SeriesRow(@StringRes label: Int, counters: List<CounterPlan>, animated: Boolean) {
    val text = stringResource(label)
    val textStyle = MaterialTheme.typography.labelMedium.copy(color = MatchTheme.colors.boardText)
    GridRow {
        RetroText(text, style = textStyle, modifier = Modifier.weight(MatchTheme.dimensions.generationLabelWeight))
        counters.forEach { counter -> CounterCell(counter, animated) }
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
private fun RowScope.CounterCell(counter: CounterPlan, animated: Boolean) {
    val value = countedValue(animated, counter.finalValue, counter.durationMillis, DO_NOTHING)
    CounterBox(value.toString(), Modifier.weight(1f))
}

@Composable
private fun OverallCounter(durationMillis: Int, animated: Boolean, onStopped: () -> Unit) {
    val value = countedValue(animated, OVERALL_FINAL_VALUE, durationMillis, onStopped)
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
private fun countedValue(
    animated: Boolean,
    finalValue: Int,
    durationMillis: Int,
    onReached: () -> Unit,
): Int {
    val counter = remember { Animatable(0f) }
    LaunchedEffect(animated) {
        if (animated) {
            val target = finalValue.toFloat()
            val linearCount = tween<Float>(durationMillis, easing = LinearEasing)
            counter.animateTo(target, linearCount)
            onReached()
        }
    }
    return counter.value.toInt()
}
