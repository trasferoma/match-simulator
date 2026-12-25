package org.tasktelemetry.matchsimulator.android.match

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import org.tasktelemetry.matchsimulator.android.R
import org.tasktelemetry.matchsimulator.android.theme.MatchTheme
import org.tasktelemetry.matchsimulator.android.theme.RetroBoard
import org.tasktelemetry.matchsimulator.android.theme.RetroTile
import org.tasktelemetry.matchsimulator.android.theme.ScreenColumn
import org.tasktelemetry.matchsimulator.android.theme.TitleBar
import org.tasktelemetry.matchsimulator.engine.MatchSide
import org.tasktelemetry.matchsimulator.summary.MatchSummary
import org.tasktelemetry.matchsimulator.summary.analysis.MatchAnalysis
import org.tasktelemetry.matchsimulator.summary.report.MatchAnalysisPresenter
import org.tasktelemetry.matchsimulator.summary.report.MatchAnalysisView

fun offersAnalysis(summary: MatchSummary, controlledSide: MatchSide?): Boolean =
    controlledSide != null && !summary.isSuspended && summary.analysis().isPresent

@Composable
fun AnalysisScreen(
    analysis: MatchAnalysis,
    viewpoint: MatchSide,
    homeName: String,
    awayName: String,
    onBack: () -> Unit,
    indicativeNotice: Boolean = false,
) {
    val backLabel = stringResource(R.string.analysis_back)
    val view = remember(analysis, viewpoint, homeName, awayName) {
        analysisViewOf(analysis, viewpoint, homeName, awayName)
    }
    ScreenColumn {
        TitleBar(view.title(), null)
        if (indicativeNotice) {
            IndicativeNotice()
        }
        AnalysisBoard(view, Modifier.weight(1f))
        RetroTile(backLabel, onBack, Modifier.fillMaxWidth())
    }
}

private fun analysisViewOf(
    analysis: MatchAnalysis,
    viewpoint: MatchSide,
    homeName: String,
    awayName: String,
): MatchAnalysisView {
    val presenter = MatchAnalysisPresenter.italian()
    return presenter.analysisOf(analysis, viewpoint, homeName, awayName)
}

@Composable
private fun AnalysisBoard(view: MatchAnalysisView, modifier: Modifier) {
    RetroBoard(modifier = modifier.fillMaxWidth()) {
        LazyColumn(verticalArrangement = Arrangement.spacedBy(MatchTheme.dimensions.smallSpacing)) {
            analysisHeader(view)
            analysisCauses(view.causes())
            analysisBase(view)
        }
    }
}

private fun LazyListScope.analysisHeader(view: MatchAnalysisView) {
    item { BoardHeading(view.resultLine()) }
    items(view.lineupLines()) { line -> BoardLine(line) }
    item { BoardLine(view.verdictLine()) }
    if (view.shootoutNote().isNotEmpty()) {
        item { BoardLine(view.shootoutNote()) }
    }
}

private fun LazyListScope.analysisCauses(causes: List<MatchAnalysisView.Cause>) {
    items(causes) { cause -> CauseBlock(cause) }
}

private fun LazyListScope.analysisBase(view: MatchAnalysisView) {
    if (view.emptyText().isEmpty()) {
        return
    }
    item { BoardLine(view.emptyText()) }
    items(view.baseLines()) { line -> BoardLine(line) }
}

@Composable
private fun CauseBlock(cause: MatchAnalysisView.Cause) {
    Column(
        verticalArrangement = Arrangement.spacedBy(MatchTheme.dimensions.smallSpacing),
    ) {
        BoardHeading(cause.title())
        cause.figureLines().forEach { line -> BoardLine(line) }
        if (cause.adviceText().isNotEmpty()) {
            BoardLine(cause.adviceText())
        }
    }
}

@Composable
private fun BoardHeading(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.titleSmall,
        fontWeight = FontWeight.Bold,
        color = MatchTheme.colors.tileText,
    )
}

@Composable
private fun BoardLine(text: String) {
    Text(text, style = MaterialTheme.typography.bodyMedium, color = MatchTheme.colors.boardText)
}
