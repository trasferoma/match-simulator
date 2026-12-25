package org.tasktelemetry.matchsimulator.engine.agents.rules;

import java.util.List;
import java.util.Objects;

import org.tasktelemetry.matchsimulator.engine.agents.ability.AbilitySheet;
import org.tasktelemetry.matchsimulator.engine.agents.ability.EffectiveAbilities;
import org.tasktelemetry.matchsimulator.engine.agents.ball.OutOfPlayRule;
import org.tasktelemetry.matchsimulator.engine.agents.movement.ProximityRanking;
import org.tasktelemetry.matchsimulator.engine.agents.pitch.PitchAgents;
import org.tasktelemetry.matchsimulator.engine.agents.pitch.PitchGeometry;
import org.tasktelemetry.matchsimulator.engine.team.Role;

public final class RestartTakerPicker {

    private final PitchGeometry geometry;
    private final ProximityRanking ranking;
    private final AbilitySheet abilities;

    public RestartTakerPicker(PitchGeometry geometry, ProximityRanking ranking, AbilitySheet abilities) {
        this.geometry = Objects.requireNonNull(geometry, "pitch geometry must not be null");
        this.ranking = Objects.requireNonNull(ranking, "proximity ranking must not be null");
        this.abilities = Objects.requireNonNull(abilities, "ability sheet must not be null");
    }

    public PitchAgents.Agent takerFor(PitchAgents agents, OutOfPlayRule.Restart restart) {
        List<PitchAgents.Agent> takers = agents.onSide(restart.side());
        return ranking.closest(takers, candidate -> costOf(candidate, restart)).orElseThrow();
    }

    private double costOf(PitchAgents.Agent candidate, OutOfPlayRule.Restart restart) {
        boolean keeperKicks = restart.kind() == OutOfPlayRule.RestartKind.GOAL_KICK;
        boolean eligible = candidate.isGoalkeeper() == keeperKicks;
        if (!eligible) {
            return Double.POSITIVE_INFINITY;
        }
        return switch (restart.kind()) {
            case PENALTY -> shortfallInShooting(candidate);
            case KICK_OFF, KICK_OFF_AFTER_GOAL -> distanceForAKickOff(candidate, restart);
            case THROW_IN, GOAL_KICK, CORNER, FREE_KICK, OFFSIDE_FREE_KICK -> distanceTo(candidate, restart);
        };
    }

    private double shortfallInShooting(PitchAgents.Agent candidate) {
        EffectiveAbilities effective = abilities.of(candidate);
        return -effective.shooting() * geometry.length();
    }

    private double distanceForAKickOff(PitchAgents.Agent candidate, OutOfPlayRule.Restart restart) {
        double penalty = candidate.sector() == Role.FORWARD ? 0 : geometry.length();
        return distanceTo(candidate, restart) + penalty;
    }

    private double distanceTo(PitchAgents.Agent candidate, OutOfPlayRule.Restart restart) {
        return PitchGeometry.distance(candidate.x(), candidate.y(), restart.x(), restart.y());
    }
}
