package org.tasktelemetry.matchsimulator.engine.agents.rules;

import java.util.Objects;
import java.util.Optional;

import org.tasktelemetry.matchsimulator.engine.MatchSide;
import org.tasktelemetry.matchsimulator.engine.agents.ability.EffectiveAbilities;
import org.tasktelemetry.matchsimulator.engine.agents.ball.OutOfPlayRule;
import org.tasktelemetry.matchsimulator.engine.agents.decision.DecisionContext;
import org.tasktelemetry.matchsimulator.engine.agents.duel.TakeOnResolver;
import org.tasktelemetry.matchsimulator.engine.agents.event.ZoneLocator;
import org.tasktelemetry.matchsimulator.engine.agents.pitch.PitchAgents;
import org.tasktelemetry.matchsimulator.engine.agents.pitch.PitchGeometry;
import org.tasktelemetry.matchsimulator.engine.agents.tactics.GamePlan;
import org.tasktelemetry.matchsimulator.engine.config.agents.FoulConfig;
import org.tasktelemetry.matchsimulator.engine.config.agents.RestartConfig;
import org.tasktelemetry.matchsimulator.engine.event.EventType;
import org.tasktelemetry.matchsimulator.engine.event.FoulSeverity;

public final class FoulJudge {

    private final FoulConfig config;
    private final RestartConfig.Spots spots;
    private final DecisionContext context;
    private final ZoneLocator locator;

    public FoulJudge(FoulConfig config, RestartConfig.Spots spots, DecisionContext context, ZoneLocator locator) {
        this.config = Objects.requireNonNull(config, "foul configuration must not be null");
        this.spots = Objects.requireNonNull(spots, "restart spots must not be null");
        this.context = Objects.requireNonNull(context, "decision context must not be null");
        this.locator = Objects.requireNonNull(locator, "zone locator must not be null");
    }

    public boolean isFoul(PitchAgents.Agent offender, PitchAgents.Agent victim, TakeOnResolver.Result challenge) {
        double probability = foulProbability(offender, victim, challenge);
        return context.random().occurs(probability);
    }

    public double foulProbability(PitchAgents.Agent offender, PitchAgents.Agent victim,
            TakeOnResolver.Result challenge) {
        double base = switch (challenge) {
            case BALL_WON -> config.challenge().ballWon();
            case BEATEN -> config.challenge().beaten();
            case HELD_OFF -> config.challenge().heldOff();
        };
        GamePlan plan = context.plans().planOf(offender.side());
        double area = isInOwnArea(offender.side(), victim.x(), victim.y()) ? config.penaltyAreaFactor() : 1;
        double probability = base * clumsinessOf(offender) * plan.discipline().foulRisk() * area;
        return Math.min(1, probability);
    }

    public FoulSeverity drawSeverity() {
        double draw = context.random().nextDouble();
        FoulConfig.Severity severity = config.severity();
        if (draw < severity.lightShare()) {
            return FoulSeverity.LIGHT;
        }
        if (draw < severity.lightShare() + severity.hardShare()) {
            return FoulSeverity.HARD;
        }
        return FoulSeverity.RECKLESS;
    }

    public Optional<EventType> drawCard(FoulSeverity severity, boolean alreadyCautioned) {
        FoulConfig.Card card = switch (severity) {
            case LIGHT -> config.cards().light();
            case HARD -> config.cards().hard();
            case RECKLESS -> config.cards().reckless();
        };
        double draw = context.random().nextDouble();
        if (draw < card.red()) {
            return Optional.of(EventType.RED_CARD);
        }
        if (draw < card.red() + card.yellow()) {
            EventType yellow = alreadyCautioned ? EventType.SECOND_YELLOW_CARD : EventType.YELLOW_CARD;
            return Optional.of(yellow);
        }
        return Optional.empty();
    }

    public OutOfPlayRule.Restart restartFor(PitchAgents.Agent offender, PitchAgents.Agent victim) {
        PitchGeometry geometry = context.geometry();
        if (isInOwnArea(offender.side(), victim.x(), victim.y())) {
            double spotX = geometry.xAtDepth(offender.side(), spots.penaltyDepth());
            return new OutOfPlayRule.Restart(OutOfPlayRule.RestartKind.PENALTY, victim.side(), spotX,
                    geometry.centreY());
        }
        double spotX = PitchGeometry.clamp(victim.x(), 0, geometry.length());
        double spotY = PitchGeometry.clamp(victim.y(), 0, geometry.width());
        return new OutOfPlayRule.Restart(OutOfPlayRule.RestartKind.FREE_KICK, victim.side(), spotX, spotY);
    }

    private boolean isInOwnArea(MatchSide side, double x, double y) {
        double depth = context.geometry().depthOf(side, x);
        return locator.isInsideArea(depth, y);
    }

    private double clumsinessOf(PitchAgents.Agent offender) {
        FoulConfig.Tackling tackling = config.tackling();
        EffectiveAbilities abilities = context.abilities().of(offender);
        double factor = 1 + tackling.slope() * (tackling.neutral() - abilities.tackling());
        return PitchGeometry.clamp(factor, tackling.lowestFactor(), tackling.highestFactor());
    }
}
