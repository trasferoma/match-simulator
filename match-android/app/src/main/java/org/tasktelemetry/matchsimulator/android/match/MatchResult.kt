package org.tasktelemetry.matchsimulator.android.match

import org.tasktelemetry.matchsimulator.summary.MatchSummary

data class MatchResult(val summary: MatchSummary, val seed: Long, val controlled: Boolean = false)
