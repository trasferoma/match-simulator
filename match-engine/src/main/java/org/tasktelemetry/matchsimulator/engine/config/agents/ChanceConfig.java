package org.tasktelemetry.matchsimulator.engine.config.agents;

import java.util.Objects;

public record ChanceConfig(Model model, Shooting shooting, Keeper keeper) {

    public ChanceConfig {
        Objects.requireNonNull(model, "chance model configuration must not be null");
        Objects.requireNonNull(shooting, "shooting configuration must not be null");
        Objects.requireNonNull(keeper, "keeper configuration must not be null");
    }

    public record Model(
            double scale,
            double fadeDistance,
            double fullOpening,
            double skillGain,
            double neutralSkill,
            double pressureRadius,
            double pressedFactor,
            double blockerGap,
            double blockerFactor,
            double headerFactor,
            double counterFactor,
            double setPieceFactor,
            double minimum,
            double maximum) {
    }

    public record Shooting(
            double goalHalfWidth,
            double range,
            double minimumChance,
            double weight,
            double footSpeed,
            double headerSpeed,
            double aimShare,
            double wideMargin,
            double wideSpread,
            double netDepth,
            double missApex,
            double blockShare) {
    }

    public record Keeper(
            double advanceShare,
            double minimumAdvance,
            double maximumAdvance,
            double angleGain,
            double maximumOffset,
            double jogSpeed,
            double diveSpeed) {
    }

    public static ChanceConfig defaults() {
        Model model = new Model(0.8, 22, 0.7, 0.2, 0.65, 3, 0.65, 1.3, 0.75, 0.6, 1.2, 0.9, 0.01, 0.9);
        Shooting shooting = new Shooting(3.66, 30, 0.047, 0.7, 25, 17, 0.9, 1, 3, 1, 4, 0.2);
        Keeper keeper = new Keeper(0.1, 1, 6, 1.2, 3.2, 4, 7);
        return new ChanceConfig(model, shooting, keeper);
    }
}
