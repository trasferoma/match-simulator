package org.tasktelemetry.matchsimulator.engine.agents.duel;

public record SkillCurve(double steepness, double floor, double ceiling) {

    public SkillCurve {
        if (steepness < 0) {
            throw new IllegalArgumentException("curve steepness must not be negative, was " + steepness);
        }
        if (floor < 0 || ceiling > 1 || floor > ceiling) {
            throw new IllegalArgumentException(
                    "curve bounds must be ordered probabilities, were " + floor + " and " + ceiling);
        }
    }

    public double probability(double advantage) {
        double scaled = steepness * advantage;
        double share = (1 + scaled / (1 + Math.abs(scaled))) / 2;
        return floor + (ceiling - floor) * share;
    }
}
