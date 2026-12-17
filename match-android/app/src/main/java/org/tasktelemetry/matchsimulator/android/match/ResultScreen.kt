package org.tasktelemetry.matchsimulator.android.match

import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import org.tasktelemetry.matchsimulator.android.R
import org.tasktelemetry.matchsimulator.android.selection.MatchRequest
import org.tasktelemetry.matchsimulator.android.theme.MatchTheme
import org.tasktelemetry.matchsimulator.android.theme.RetroBoard
import org.tasktelemetry.matchsimulator.android.theme.RetroText
import org.tasktelemetry.matchsimulator.android.theme.ScreenColumn
import org.tasktelemetry.matchsimulator.engine.state.Score
import org.tasktelemetry.matchsimulator.summary.MatchSummary
import org.tasktelemetry.matchsimulator.summary.report.MatchReportPresenter
import org.tasktelemetry.matchsimulator.summary.report.MatchReportView
import org.tasktelemetry.matchsimulator.summary.report.ReportSection

data class ResultDetailActions(val onShowRatings: (() -> Unit)?, val onShowAnalysis: (() -> Unit)?)

@Composable
fun ResultScreen(
    request: MatchRequest,
    result: MatchResult,
    @StringRes actionLabel: Int,
    @StringRes pendingNotice: Int?,
    detailActions: ResultDetailActions,
    onAction: () -> Unit,
) {
    val summary = result.summary
    val fieldScoreLabel = stringResource(R.string.field_score_label)
    val fieldScore = formatted(summary.fieldScore())
    val seedLabel = stringResource(R.string.seed_result_label)
    val seed = result.seed.toString()
    val officialScore = summary.officialScore()
    val shootoutScore = summary.shootoutScore().orElse(null)
    val seedNotEnough = stringResource(R.string.seed_not_enough)
    val actionText = stringResource(actionLabel)
    val report = remember(summary, request) { reportOf(request, summary) }
    ScreenColumn {
        if (summary.isSuspended) {
            SuspendedResult(request, officialScore, fieldScoreLabel, fieldScore)
        } else {
            OfficialResult(request, officialScore, R.string.result_label)
            shootoutScore?.let { ShootoutResult(it) }
        }
        MatchReport(report, Modifier.weight(1f))
        LabelledValue(seedLabel, seed)
        if (result.controlled) {
            Text(seedNotEnough, style = MaterialTheme.typography.bodySmall, color = MatchTheme.colors.mutedText)
        }
        pendingNotice?.let { PendingNotice(it) }
        detailActions.onShowRatings?.let { RatingsButton(it) }
        detailActions.onShowAnalysis?.let { AnalysisButton(it) }
        Button(onClick = onAction, enabled = pendingNotice == null, modifier = Modifier.fillMaxWidth()) {
            Text(actionText)
        }
    }
}

@Composable
private fun RatingsButton(onShowRatings: () -> Unit) {
    val ratingsLabel = stringResource(R.string.result_ratings)
    Button(onClick = onShowRatings, modifier = Modifier.fillMaxWidth()) {
        Text(ratingsLabel)
    }
}

@Composable
private fun AnalysisButton(onShowAnalysis: () -> Unit) {
    val analysisLabel = stringResource(R.string.result_analysis)
    Button(onClick = onShowAnalysis, modifier = Modifier.fillMaxWidth()) {
        Text(analysisLabel)
    }
}

private fun reportOf(request: MatchRequest, summary: MatchSummary): MatchReportView {
    val presenter = MatchReportPresenter.italian()
    val homeName = request.home.name()
    val awayName = request.away.name()
    return presenter.reportOf(summary, homeName, awayName)
}

@Composable
private fun MatchReport(report: MatchReportView, modifier: Modifier) {
    RetroBoard(modifier = modifier.fillMaxWidth()) {
        LazyColumn(verticalArrangement = Arrangement.spacedBy(MatchTheme.dimensions.smallSpacing)) {
            report.sections().forEach { section -> reportSection(section) }
        }
    }
}

private fun LazyListScope.reportSection(section: ReportSection) {
    item {
        Text(
            section.title(),
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold,
            color = MatchTheme.colors.tileText,
        )
    }
    items(section.lines()) { line ->
        Text(line, style = MaterialTheme.typography.bodyMedium, color = MatchTheme.colors.boardText)
    }
}

@Composable
private fun PendingNotice(@StringRes noticeResource: Int) {
    val notice = stringResource(noticeResource)
    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(MatchTheme.dimensions.spacing),
    ) {
        CircularProgressIndicator()
        Text(notice, style = MaterialTheme.typography.bodySmall, color = MatchTheme.colors.mutedText)
    }
}

@Composable
private fun SuspendedResult(request: MatchRequest, officialScore: Score, fieldScoreLabel: String, fieldScore: String) {
    val dimensions = MatchTheme.dimensions
    val shape = RoundedCornerShape(dimensions.cornerRadius)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(MatchTheme.colors.suspensionBackground, shape)
            .padding(dimensions.spacing),
        verticalArrangement = Arrangement.spacedBy(dimensions.spacing),
    ) {
        OfficialResult(request, officialScore, R.string.official_result_label)
        LabelledValue(fieldScoreLabel, fieldScore)
    }
}

@Composable
private fun OfficialResult(request: MatchRequest, score: Score, @StringRes labelResource: Int) {
    val label = stringResource(labelResource)
    val scoreText = formatted(score)
    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(MatchTheme.dimensions.spacing),
    ) {
        Text(label, style = MaterialTheme.typography.labelLarge, color = MatchTheme.colors.mutedText)
        TeamNames(request)
        RetroText(scoreText, style = MaterialTheme.typography.displayMedium)
    }
}

@Composable
private fun ShootoutResult(score: Score) {
    val text = stringResource(R.string.result_shootout, score.home(), score.away())
    Text(
        text,
        style = MaterialTheme.typography.titleMedium,
        color = MatchTheme.colors.mutedText,
        textAlign = TextAlign.Center,
        modifier = Modifier.fillMaxWidth(),
    )
}

@Composable
private fun TeamNames(request: MatchRequest) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(request.home.name(), fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
        Text(
            request.away.name(),
            fontWeight = FontWeight.SemiBold,
            textAlign = TextAlign.End,
            modifier = Modifier.weight(1f),
        )
    }
}

@Composable
private fun LabelledValue(label: String, value: String) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, color = MatchTheme.colors.mutedText)
        Text(value)
    }
}

@Composable
private fun formatted(score: Score): String = stringResource(R.string.score, score.home(), score.away())
