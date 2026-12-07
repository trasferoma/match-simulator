package org.tasktelemetry.matchsimulator.android.match

import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import org.tasktelemetry.matchsimulator.android.R
import org.tasktelemetry.matchsimulator.android.selection.MatchRequest
import org.tasktelemetry.matchsimulator.android.theme.MatchTheme
import org.tasktelemetry.matchsimulator.android.theme.ScreenColumn
import org.tasktelemetry.matchsimulator.engine.state.Score

@Composable
fun ResultScreen(
    request: MatchRequest,
    result: MatchResult,
    @StringRes actionLabel: Int,
    @StringRes pendingNotice: Int?,
    onAction: () -> Unit,
) {
    val summary = result.summary
    val fieldScoreLabel = stringResource(R.string.field_score_label)
    val fieldScore = formatted(summary.fieldScore())
    val seedLabel = stringResource(R.string.seed_result_label)
    val seed = result.seed.toString()
    val officialScore = summary.officialScore()
    val seedNotEnough = stringResource(R.string.seed_not_enough)
    val actionText = stringResource(actionLabel)
    ScreenColumn {
        if (summary.isSuspended) {
            SuspendedResult(request, officialScore, fieldScoreLabel, fieldScore)
        } else {
            OfficialResult(request, officialScore, R.string.result_label)
        }
        LabelledValue(seedLabel, seed)
        if (result.controlled) {
            Text(seedNotEnough, style = MaterialTheme.typography.bodySmall, color = MatchTheme.colors.mutedText)
        }
        pendingNotice?.let { PendingNotice(it) }
        Button(onClick = onAction, enabled = pendingNotice == null, modifier = Modifier.fillMaxWidth()) {
            Text(actionText)
        }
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
        Text(scoreText, style = MaterialTheme.typography.displayMedium, fontWeight = FontWeight.Bold)
    }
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
