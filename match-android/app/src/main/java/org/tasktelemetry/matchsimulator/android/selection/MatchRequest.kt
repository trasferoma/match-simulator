package org.tasktelemetry.matchsimulator.android.selection

data class MatchRequest(val home: BundledTeam.Valid, val away: BundledTeam.Valid, val seed: Long)
