package org.tasktelemetry.matchsimulator.engine.config.agents;

import java.util.Objects;

public record AgentEngineConfig(
        double stepSeconds,
        int clockPace,
        double pitchLength,
        double pitchWidth,
        MovementConfig movement,
        BlockConfig block,
        DefenceConfig defence,
        BallConfig ball,
        DecisionConfig decision,
        CarryConfig carry,
        TakeOnConfig takeOn,
        ChanceConfig chance,
        GamePlanConfig plans,
        FoulConfig fouls,
        RestartConfig restart,
        EnergyConfig energy,
        InjuryRiskConfig injuries) {

    public AgentEngineConfig {
        Objects.requireNonNull(movement, "movement configuration must not be null");
        Objects.requireNonNull(block, "block configuration must not be null");
        Objects.requireNonNull(defence, "defence configuration must not be null");
        Objects.requireNonNull(ball, "ball configuration must not be null");
        Objects.requireNonNull(decision, "decision configuration must not be null");
        Objects.requireNonNull(carry, "carry configuration must not be null");
        Objects.requireNonNull(takeOn, "take-on configuration must not be null");
        Objects.requireNonNull(chance, "chance configuration must not be null");
        Objects.requireNonNull(plans, "game plan configuration must not be null");
        Objects.requireNonNull(fouls, "foul configuration must not be null");
        Objects.requireNonNull(restart, "restart configuration must not be null");
        Objects.requireNonNull(energy, "energy configuration must not be null");
        Objects.requireNonNull(injuries, "injury risk configuration must not be null");
        if (stepSeconds <= 0) {
            throw new IllegalArgumentException("step seconds must be positive, was " + stepSeconds);
        }
        if (clockPace < 1) {
            throw new IllegalArgumentException("clock pace must be at least 1, was " + clockPace);
        }
    }

    public static AgentEngineConfig defaults() {
        MovementConfig movement = MovementConfig.defaults();
        BlockConfig block = BlockConfig.defaults();
        DefenceConfig defence = DefenceConfig.defaults();
        BallConfig ball = BallConfig.defaults();
        DecisionConfig decision = DecisionConfig.defaults();
        CarryConfig carry = CarryConfig.defaults();
        TakeOnConfig takeOn = TakeOnConfig.defaults();
        ChanceConfig chance = ChanceConfig.defaults();
        GamePlanConfig plans = GamePlanConfig.defaults();
        FoulConfig fouls = FoulConfig.defaults();
        RestartConfig restart = RestartConfig.defaults();
        EnergyConfig energy = EnergyConfig.defaults();
        InjuryRiskConfig injuries = InjuryRiskConfig.defaults();
        return new AgentEngineConfig(0.1, 4, 105, 68, movement, block, defence, ball, decision, carry, takeOn,
                chance, plans, fouls, restart, energy, injuries);
    }
}
