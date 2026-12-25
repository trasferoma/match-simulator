package org.tasktelemetry.matchsimulator.engine.config.agents;

import java.util.Objects;

import org.tasktelemetry.matchsimulator.engine.agents.tactics.GamePlan;

public record GamePlanConfig(GamePlan balanced, GamePlan attacking, GamePlan defensive, GamePlan possession,
        GamePlan counterAttack, GamePlan precaution) {

    public GamePlanConfig {
        Objects.requireNonNull(balanced, "balanced plan must not be null");
        Objects.requireNonNull(attacking, "attacking plan must not be null");
        Objects.requireNonNull(defensive, "defensive plan must not be null");
        Objects.requireNonNull(possession, "possession plan must not be null");
        Objects.requireNonNull(counterAttack, "counter-attack plan must not be null");
        Objects.requireNonNull(precaution, "precaution plan must not be null");
    }

    public static GamePlanConfig defaults() {
        GamePlan balanced = balancedPlan();
        GamePlan attacking = attackingPlan();
        GamePlan defensive = defensivePlan();
        GamePlan possession = possessionPlan();
        GamePlan counterAttack = counterAttackPlan();
        GamePlan precaution = precautionPlan();
        return new GamePlanConfig(balanced, attacking, defensive, possession, counterAttack, precaution);
    }

    private static GamePlan balancedPlan() {
        GamePlan.Height height = new GamePlan.Height(0, 0);
        GamePlan.Pressing pressing = new GamePlan.Pressing(0, 0);
        GamePlan.Width width = new GamePlan.Width(0, 0);
        GamePlan.Commitment commitment = new GamePlan.Commitment(GamePlan.ForwardRunners.FORWARDS,
                GamePlan.Outlets.FAR_SIDE_FORWARDS);
        GamePlan.Verticality verticality = new GamePlan.Verticality(0, 0);
        GamePlan.Discipline discipline = new GamePlan.Discipline(1);
        GamePlan.Exertion exertion = new GamePlan.Exertion(1, 1);
        return new GamePlan(height, pressing, width, commitment, verticality, discipline, exertion);
    }

    private static GamePlan attackingPlan() {
        GamePlan.Height height = new GamePlan.Height(2, 1);
        GamePlan.Pressing pressing = new GamePlan.Pressing(1.5, 16);
        GamePlan.Width width = new GamePlan.Width(4, 2);
        GamePlan.Commitment commitment = new GamePlan.Commitment(GamePlan.ForwardRunners.FORWARDS_AND_WIDE_MIDFIELDERS,
                GamePlan.Outlets.ALL_FORWARDS);
        GamePlan.Verticality verticality = new GamePlan.Verticality(0.004, 1);
        GamePlan.Discipline discipline = new GamePlan.Discipline(1);
        GamePlan.Exertion exertion = new GamePlan.Exertion(1, 1);
        return new GamePlan(height, pressing, width, commitment, verticality, discipline, exertion);
    }

    private static GamePlan defensivePlan() {
        GamePlan.Height height = new GamePlan.Height(-3, -2);
        GamePlan.Pressing pressing = new GamePlan.Pressing(-0.5, -11);
        GamePlan.Width width = new GamePlan.Width(-4, -5);
        GamePlan.Commitment commitment = new GamePlan.Commitment(GamePlan.ForwardRunners.NOBODY,
                GamePlan.Outlets.FAR_SIDE_FORWARDS);
        GamePlan.Verticality verticality = new GamePlan.Verticality(0.004, 0);
        GamePlan.Discipline discipline = new GamePlan.Discipline(1);
        GamePlan.Exertion exertion = new GamePlan.Exertion(1, 1);
        return new GamePlan(height, pressing, width, commitment, verticality, discipline, exertion);
    }

    private static GamePlan possessionPlan() {
        GamePlan.Height height = new GamePlan.Height(1, 1);
        GamePlan.Pressing pressing = new GamePlan.Pressing(1, 5);
        GamePlan.Width width = new GamePlan.Width(2, 0);
        GamePlan.Commitment commitment = new GamePlan.Commitment(GamePlan.ForwardRunners.FORWARDS,
                GamePlan.Outlets.FAR_SIDE_FORWARDS);
        GamePlan.Verticality verticality = new GamePlan.Verticality(-0.002, -1);
        GamePlan.Discipline discipline = new GamePlan.Discipline(1);
        GamePlan.Exertion exertion = new GamePlan.Exertion(1, 1);
        return new GamePlan(height, pressing, width, commitment, verticality, discipline, exertion);
    }

    private static GamePlan counterAttackPlan() {
        GamePlan.Height height = new GamePlan.Height(-1, -2);
        GamePlan.Pressing pressing = new GamePlan.Pressing(-0.5, -3);
        GamePlan.Width width = new GamePlan.Width(0, -3);
        GamePlan.Commitment commitment = new GamePlan.Commitment(GamePlan.ForwardRunners.FORWARDS_AND_WIDE_MIDFIELDERS,
                GamePlan.Outlets.ALL_FORWARDS);
        GamePlan.Verticality verticality = new GamePlan.Verticality(0.012, 2.5);
        GamePlan.Discipline discipline = new GamePlan.Discipline(1);
        GamePlan.Exertion exertion = new GamePlan.Exertion(1, 1);
        return new GamePlan(height, pressing, width, commitment, verticality, discipline, exertion);
    }

    private static GamePlan precautionPlan() {
        GamePlan.Height height = new GamePlan.Height(-1, -1.5);
        GamePlan.Pressing pressing = new GamePlan.Pressing(-2, -15);
        GamePlan.Width width = new GamePlan.Width(-2, -2);
        GamePlan.Commitment commitment = new GamePlan.Commitment(GamePlan.ForwardRunners.NOBODY,
                GamePlan.Outlets.FAR_SIDE_FORWARDS);
        GamePlan.Verticality verticality = new GamePlan.Verticality(-0.002, -1);
        GamePlan.Discipline discipline = new GamePlan.Discipline(0.6);
        GamePlan.Exertion exertion = new GamePlan.Exertion(0.8, 0.6);
        return new GamePlan(height, pressing, width, commitment, verticality, discipline, exertion);
    }
}
