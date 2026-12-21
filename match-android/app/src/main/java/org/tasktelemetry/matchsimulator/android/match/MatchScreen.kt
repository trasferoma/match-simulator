package org.tasktelemetry.matchsimulator.android.match

import androidx.annotation.StringRes
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import org.tasktelemetry.matchsimulator.android.R
import org.tasktelemetry.matchsimulator.android.dugout.DugoutRequest
import org.tasktelemetry.matchsimulator.android.selection.MatchRequest
import org.tasktelemetry.matchsimulator.android.theme.MatchTheme
import org.tasktelemetry.matchsimulator.android.theme.RetroText
import org.tasktelemetry.matchsimulator.android.theme.ScreenColumn
import org.tasktelemetry.matchsimulator.narration.PitchView
import org.tasktelemetry.matchsimulator.narration.SetupDescription
import org.tasktelemetry.matchsimulator.narration.TeamShortNameConverter

@Composable
fun StartingScreen(request: MatchRequest) {
    val startingText = stringResource(R.string.match_starting)
    ScreenColumn {
        Text(request.home.name(), style = MaterialTheme.typography.titleMedium)
        Text(request.away.name(), style = MaterialTheme.typography.titleMedium)
        Text(startingText, color = MatchTheme.colors.mutedText)
    }
}

@Composable
fun MatchScreen(
    request: MatchRequest,
    playing: MatchScreenState.Playing,
    setupDescription: SetupDescription,
    moveMillis: Int,
    onRequestDugout: () -> Unit,
) {
    val layout = MatchLayout.of(request.viewMode, playing.field != null, request.controlledSide != null)
    ScreenColumn {
        if (layout.scoreboard) {
            Scoreboard(request, playing.pitch, setupDescription)
        }
        if (layout.strip) {
            PitchBar(playing.pitch, moveMillis)
            SidesUnderThePitch(request)
        }
        if (layout.dugoutButton) {
            DugoutButton(playing.dugoutRequest, playing.shownBenchSignal, onRequestDugout)
        }
        if (layout.replayLabel) {
            ReplayLabel()
        }
        if (layout.field) {
            FieldPanel(playing.field)
        }
        if (layout.currentLine) {
            CurrentLine(playing.currentLine)
        }
        if (layout.lineList) {
            val remainingSpace = Modifier.weight(1f)
            ToldLines(playing.lines, remainingSpace)
        }
        if (layout.stopPanel && playing.dugoutRequest == DugoutRequest.REQUESTED) {
            DugoutRequestedNotice()
        }
    }
}

@Composable
fun StoppedMatchScreen(
    request: MatchRequest,
    stopped: MatchScreenState.AtStop,
    setupDescription: SetupDescription,
    controls: QuickControls,
) {
    val hasControlledTeam = request.controlledSide != null
    val layout = MatchLayout.of(request.viewMode, fieldShown = false, hasControlledTeam = hasControlledTeam)
    ScreenColumn {
        if (layout.scoreboard) {
            Scoreboard(request, stopped.pitch, setupDescription)
        }
        if (layout.lineList) {
            val remainingSpace = Modifier.weight(1f)
            ToldLines(stopped.lines, remainingSpace)
        }
        if (layout.stopPanel) {
            QuickStopPanel(stopped.title, stopped.benchSignal?.label, controls)
        }
    }
}

@Composable
private fun DugoutRequestedNotice() {
    val notice = stringResource(R.string.dugout_requested)
    Text(notice, style = MaterialTheme.typography.bodyMedium, color = MatchTheme.colors.mutedText)
}

@Composable
private fun ReplayLabel() {
    val label = stringResource(R.string.field_replay_label)
    Text(label, style = MaterialTheme.typography.labelMedium, color = MatchTheme.colors.mutedText)
}

@Composable
private fun ColumnScope.FieldPanel(frame: FieldFrame?) {
    val shown = checkNotNull(frame) { "the layout asks for the field, but none is shown" }
    Box(modifier = Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
        FieldCanvas(shown)
    }
}

@Composable
private fun CurrentLine(line: String?) {
    val current = line ?: return
    LastToldLine(current)
}

@Composable
private fun DugoutButton(dugoutRequest: DugoutRequest, signal: BenchSignalView?, onRequestDugout: () -> Unit) {
    when (dugoutRequest) {
        DugoutRequest.UNAVAILABLE -> Unit
        DugoutRequest.AVAILABLE -> AvailableDugoutButton(signal, onRequestDugout)
        DugoutRequest.REQUESTED -> DugoutRequestButton(R.string.dugout_requested, enabled = false, onRequestDugout)
        DugoutRequest.MATCH_OVER -> DugoutOver(onRequestDugout)
    }
}

@Composable
private fun AvailableDugoutButton(signal: BenchSignalView?, onClick: () -> Unit) {
    if (signal == null) {
        DugoutRequestButton(R.string.dugout_request, enabled = true, onClick)
        return
    }
    val label = stringResource(R.string.dugout_request)
    val colors = MatchTheme.colors
    val signalColors = ButtonDefaults.buttonColors(containerColor = colors.benchSignal, contentColor = colors.onBenchSignal)
    val pulse = benchSignalPulse(signal.id)
    Column(verticalArrangement = Arrangement.spacedBy(MatchTheme.dimensions.smallSpacing)) {
        val pulsingWidth = Modifier.fillMaxWidth().alpha(pulse)
        Button(onClick = onClick, colors = signalColors, modifier = pulsingWidth) {
            Text(label)
        }
        Text(signal.label, style = MaterialTheme.typography.bodySmall, color = colors.benchSignal)
    }
}

@Composable
private fun benchSignalPulse(signalId: Int): Float {
    val dimensions = MatchTheme.dimensions
    val alpha = remember { Animatable(1f) }
    LaunchedEffect(signalId) {
        val halfCycleMillis = dimensions.benchSignalPulseMillis / dimensions.benchSignalPulseCount / 2
        val spec = tween<Float>(halfCycleMillis)
        repeat(dimensions.benchSignalPulseCount) {
            alpha.animateTo(dimensions.benchSignalPulseMinAlpha, spec)
            alpha.animateTo(1f, spec)
        }
    }
    return alpha.value
}

@Composable
private fun DugoutRequestButton(@StringRes labelResource: Int, enabled: Boolean, onClick: () -> Unit) {
    val label = stringResource(labelResource)
    Button(onClick = onClick, enabled = enabled, modifier = Modifier.fillMaxWidth()) {
        Text(label)
    }
}

@Composable
private fun DugoutOver(onClick: () -> Unit) {
    val notice = stringResource(R.string.dugout_match_over)
    Column(verticalArrangement = Arrangement.spacedBy(MatchTheme.dimensions.smallSpacing)) {
        DugoutRequestButton(R.string.dugout_request, enabled = false, onClick)
        Text(notice, style = MaterialTheme.typography.bodySmall, color = MatchTheme.colors.mutedText)
    }
}

@Composable
private fun Scoreboard(request: MatchRequest, pitch: PitchView, setupDescription: SetupDescription) {
    val homeSetup = setupDescription.of(pitch.setups().home())
    val awaySetup = setupDescription.of(pitch.setups().away())
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        TeamHeader(request.home.name(), homeSetup, TextAlign.Start, Modifier.weight(1f))
        ScoreAndMinute(pitch)
        TeamHeader(request.away.name(), awaySetup, TextAlign.End, Modifier.weight(1f))
    }
}

@Composable
private fun TeamHeader(name: String, setup: String, alignment: TextAlign, modifier: Modifier) {
    Column(modifier = modifier) {
        Text(
            name,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold,
            textAlign = alignment,
            modifier = Modifier.fillMaxWidth(),
        )
        Text(
            setup,
            style = MaterialTheme.typography.bodySmall,
            color = MatchTheme.colors.mutedText,
            textAlign = alignment,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

@Composable
private fun ScoreAndMinute(pitch: PitchView) {
    val score = stringResource(R.string.score, pitch.score().home(), pitch.score().away())
    val minute = pitch.time().display()
    Column(
        modifier = Modifier.padding(horizontal = MatchTheme.dimensions.spacing),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        RetroText(score, style = MaterialTheme.typography.headlineMedium)
        if (pitch.inShootout()) {
            ShootoutScore(pitch)
        }
        Text(minute, style = MaterialTheme.typography.bodySmall, color = MatchTheme.colors.mutedText)
    }
}

@Composable
private fun ShootoutScore(pitch: PitchView) {
    val shootoutScore = pitch.shootoutScore()
    val text = stringResource(R.string.shootout_score, shootoutScore.home(), shootoutScore.away())
    Text(text, style = MaterialTheme.typography.labelMedium)
}

@Composable
private fun SidesUnderThePitch(request: MatchRequest) {
    val converter = TeamShortNameConverter()
    val homeShortName = converter.shortNameOf(request.home.name())
    val awayShortName = converter.shortNameOf(request.away.name())
    val homeSide = stringResource(R.string.defends, homeShortName)
    val awaySide = stringResource(R.string.defends, awayShortName)
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        SideLabel(homeSide)
        SideLabel(awaySide)
    }
}

@Composable
private fun SideLabel(text: String) {
    Text(text, style = MaterialTheme.typography.labelSmall, color = MatchTheme.colors.mutedText)
}

@Composable
private fun ToldLines(lines: List<String>, modifier: Modifier = Modifier) {
    val listState = rememberLazyListState()
    val newestFirst = lines.asReversed()
    LaunchedEffect(lines.size) {
        listState.scrollToItem(0)
    }
    LazyColumn(
        state = listState,
        reverseLayout = true,
        verticalArrangement = Arrangement.spacedBy(MatchTheme.dimensions.smallSpacing),
        modifier = modifier.fillMaxWidth(),
    ) {
        itemsIndexed(newestFirst, key = { index, _ -> lines.lastIndex - index }) { index, line ->
            ToldLine(line, isLast = index == 0)
        }
    }
}

@Composable
private fun ToldLine(line: String, isLast: Boolean) {
    if (isLast) {
        LastToldLine(line)
        return
    }
    Text(line, style = MaterialTheme.typography.bodyMedium, color = MatchTheme.colors.mutedText)
}

@Composable
private fun LastToldLine(line: String) {
    val colors = MatchTheme.colors
    val dimensions = MatchTheme.dimensions
    val barColor = MaterialTheme.colorScheme.primary
    val barWidth = dimensions.lastLineBarWidth
    val shape = RoundedCornerShape(dimensions.smallSpacing)
    Text(
        line,
        style = MaterialTheme.typography.bodyMedium,
        fontWeight = FontWeight.SemiBold,
        modifier = Modifier
            .fillMaxWidth()
            .background(colors.lastLineBackground, shape)
            .drawBehind {
                val bar = Size(barWidth.toPx(), size.height)
                drawRect(barColor, Offset.Zero, bar)
            }
            .padding(dimensions.smallSpacing),
    )
}
