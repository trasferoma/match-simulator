package org.tasktelemetry.matchsimulator.android.dugout

import org.tasktelemetry.matchsimulator.coach.human.DugoutSession
import org.tasktelemetry.matchsimulator.engine.MatchSide

class HumanControl(
    val side: MatchSide,
    val sessionFor: (coachName: String, alignChronicle: () -> Unit) -> DugoutSession,
)
