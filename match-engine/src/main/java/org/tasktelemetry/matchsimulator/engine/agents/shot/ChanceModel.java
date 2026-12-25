package org.tasktelemetry.matchsimulator.engine.agents.shot;

import java.util.Objects;

import org.tasktelemetry.matchsimulator.engine.agents.pitch.PitchGeometry;
import org.tasktelemetry.matchsimulator.engine.config.agents.ChanceConfig;
import org.tasktelemetry.matchsimulator.engine.event.ShotKind;
import org.tasktelemetry.matchsimulator.engine.state.PlayPhase;

public final class ChanceModel {

    public record Situation(double depthToGoalLine, double offCentre, ShotKind kind, PlayPhase phase, int bodies,
            boolean pressed, double shooting) {

        public Situation {
            Objects.requireNonNull(kind, "shot kind must not be null");
            Objects.requireNonNull(phase, "play phase must not be null");
        }
    }

    private final ChanceConfig.Model config;
    private final double goalHalfWidth;

    public ChanceModel(ChanceConfig.Model config, double goalHalfWidth) {
        this.config = config;
        this.goalHalfWidth = goalHalfWidth;
    }

    public double expectedGoals(Situation situation) {
        double depth = situation.depthToGoalLine();
        double offCentre = situation.offCentre();
        double squaredDistance = depth * depth + offCentre * offCentre;
        double distance = Math.sqrt(squaredDistance);
        double openAngle = StrictMath.atan2(2 * goalHalfWidth * depth,
                squaredDistance - goalHalfWidth * goalHalfWidth);
        double opening = Math.min(1, openAngle / config.fullOpening());
        double closeness = StrictMath.exp(-distance / config.fadeDistance());
        double skill = 1 + config.skillGain() * (situation.shooting() - config.neutralSkill());
        double chance = config.scale() * opening * closeness * skill * circumstancesOf(situation);
        return PitchGeometry.clamp(chance, config.minimum(), config.maximum());
    }

    private double circumstancesOf(Situation situation) {
        double factor = situation.pressed() ? config.pressedFactor() : 1;
        for (int body = 0; body < situation.bodies(); body++) {
            factor *= config.blockerFactor();
        }
        if (situation.kind() == ShotKind.HEADER) {
            factor *= config.headerFactor();
        }
        if (situation.phase() == PlayPhase.COUNTER_ATTACK) {
            factor *= config.counterFactor();
        }
        if (situation.phase() == PlayPhase.SET_PIECE) {
            factor *= config.setPieceFactor();
        }
        return factor;
    }
}
