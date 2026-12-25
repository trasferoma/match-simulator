package org.tasktelemetry.matchsimulator.engine.agents.tactics;

import java.util.Objects;

import org.tasktelemetry.matchsimulator.engine.config.agents.GamePlanConfig;
import org.tasktelemetry.matchsimulator.engine.team.PlayStyle;

public final class GamePlanCatalog {

    private final GamePlanConfig config;

    public GamePlanCatalog(GamePlanConfig config) {
        this.config = Objects.requireNonNull(config, "game plan configuration must not be null");
    }

    public GamePlan planOf(PlayStyle style) {
        return switch (style) {
            case BALANCED -> config.balanced();
            case ATTACKING -> config.attacking();
            case DEFENSIVE -> config.defensive();
            case POSSESSION -> config.possession();
            case COUNTER_ATTACK -> config.counterAttack();
            case PRECAUTION -> config.precaution();
        };
    }
}
