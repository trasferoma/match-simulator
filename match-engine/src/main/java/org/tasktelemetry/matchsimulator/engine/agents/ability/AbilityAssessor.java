package org.tasktelemetry.matchsimulator.engine.agents.ability;

import java.util.Objects;

import org.tasktelemetry.matchsimulator.engine.MatchSide;
import org.tasktelemetry.matchsimulator.engine.agents.pitch.PitchAgents;
import org.tasktelemetry.matchsimulator.engine.resolution.OutOfPositionPenalty;
import org.tasktelemetry.matchsimulator.engine.resolution.fatigue.FatiguePenalty;
import org.tasktelemetry.matchsimulator.engine.state.TeamOnPitch;

public final class AbilityAssessor {

    private final AbilitySheet sheet;
    private final double homeVenueFactor;
    private final OutOfPositionPenalty outOfPosition;
    private final FatiguePenalty fatigue;

    public AbilityAssessor(AbilitySheet sheet, double homeVenueFactor, OutOfPositionPenalty outOfPosition,
            FatiguePenalty fatigue) {
        this.sheet = Objects.requireNonNull(sheet, "ability sheet must not be null");
        this.homeVenueFactor = homeVenueFactor;
        this.outOfPosition = Objects.requireNonNull(outOfPosition, "out-of-position penalty must not be null");
        this.fatigue = Objects.requireNonNull(fatigue, "fatigue penalty must not be null");
    }

    public void assess(PitchAgents.Agent agent, TeamOnPitch team) {
        double venueFactor = agent.side() == MatchSide.HOME ? homeVenueFactor : 1;
        EffectiveAbilities fresh = EffectiveAbilities.of(agent.player(), team, venueFactor, outOfPosition);
        double freshness = fatigue.factorOf(team, agent.player());
        EffectiveAbilities current = fresh.tiredTo(freshness);
        sheet.enter(agent, current);
    }
}
