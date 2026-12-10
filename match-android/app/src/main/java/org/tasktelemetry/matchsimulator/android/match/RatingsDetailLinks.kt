package org.tasktelemetry.matchsimulator.android.match

data class RatingsDetailLinks(
    val canOpenPlayer: (String, String) -> Boolean,
    val onTeam: (String) -> Unit,
    val onPlayer: (String, String) -> Unit,
)
