package org.tasktelemetry.matchsimulator.android.selection

import org.tasktelemetry.matchsimulator.coach.squad.Squad
import org.tasktelemetry.matchsimulator.engine.MatchSide

data class GuidedTeam(val squad: Squad, val side: MatchSide)
