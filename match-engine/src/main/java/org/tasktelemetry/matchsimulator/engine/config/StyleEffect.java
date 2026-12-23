package org.tasktelemetry.matchsimulator.engine.config;

public record StyleEffect(
        double attack,
        double midfield,
        double defence,
        double counterAttackStart,
        double counterAttackAdvance,
        double crossPropensity,
        double energyCost,
        double sanctionRisk,
        double chanceInjuryRisk,
        double foulInjuryRisk) {

    private static final double NEUTRAL = 1.0;

    public StyleEffect {
        requirePositiveAndFinite("attack multiplier", attack);
        requirePositiveAndFinite("midfield multiplier", midfield);
        requirePositiveAndFinite("defence multiplier", defence);
        requirePositiveAndFinite("counter-attack start multiplier", counterAttackStart);
        requirePositiveAndFinite("counter-attack advance multiplier", counterAttackAdvance);
        requirePositiveAndFinite("cross propensity multiplier", crossPropensity);
        requirePositiveAndFinite("energy cost multiplier", energyCost);
        requirePositiveAndFinite("sanction risk multiplier", sanctionRisk);
        requirePositiveAndFinite("chance injury risk multiplier", chanceInjuryRisk);
        requirePositiveAndFinite("foul injury risk multiplier", foulInjuryRisk);
    }

    public static StyleEffect neutral() {
        return new StyleEffect(NEUTRAL, NEUTRAL, NEUTRAL, NEUTRAL, NEUTRAL, NEUTRAL, NEUTRAL, NEUTRAL, NEUTRAL,
                NEUTRAL);
    }

    public StyleEffect withAttack(double multiplier) {
        return new StyleEffect(multiplier, midfield, defence, counterAttackStart, counterAttackAdvance,
                crossPropensity, energyCost, sanctionRisk, chanceInjuryRisk, foulInjuryRisk);
    }

    public StyleEffect withMidfield(double multiplier) {
        return new StyleEffect(attack, multiplier, defence, counterAttackStart, counterAttackAdvance,
                crossPropensity, energyCost, sanctionRisk, chanceInjuryRisk, foulInjuryRisk);
    }

    public StyleEffect withDefence(double multiplier) {
        return new StyleEffect(attack, midfield, multiplier, counterAttackStart, counterAttackAdvance,
                crossPropensity, energyCost, sanctionRisk, chanceInjuryRisk, foulInjuryRisk);
    }

    public StyleEffect withCounterAttackStart(double multiplier) {
        return new StyleEffect(attack, midfield, defence, multiplier, counterAttackAdvance, crossPropensity,
                energyCost, sanctionRisk, chanceInjuryRisk, foulInjuryRisk);
    }

    public StyleEffect withCounterAttackAdvance(double multiplier) {
        return new StyleEffect(attack, midfield, defence, counterAttackStart, multiplier, crossPropensity,
                energyCost, sanctionRisk, chanceInjuryRisk, foulInjuryRisk);
    }

    public StyleEffect withCrossPropensity(double multiplier) {
        return new StyleEffect(attack, midfield, defence, counterAttackStart, counterAttackAdvance, multiplier,
                energyCost, sanctionRisk, chanceInjuryRisk, foulInjuryRisk);
    }

    public StyleEffect withEnergyCost(double multiplier) {
        return new StyleEffect(attack, midfield, defence, counterAttackStart, counterAttackAdvance,
                crossPropensity, multiplier, sanctionRisk, chanceInjuryRisk, foulInjuryRisk);
    }

    public StyleEffect withSanctionRisk(double multiplier) {
        return new StyleEffect(attack, midfield, defence, counterAttackStart, counterAttackAdvance,
                crossPropensity, energyCost, multiplier, chanceInjuryRisk, foulInjuryRisk);
    }

    public StyleEffect withChanceInjuryRisk(double multiplier) {
        return new StyleEffect(attack, midfield, defence, counterAttackStart, counterAttackAdvance,
                crossPropensity, energyCost, sanctionRisk, multiplier, foulInjuryRisk);
    }

    public StyleEffect withFoulInjuryRisk(double multiplier) {
        return new StyleEffect(attack, midfield, defence, counterAttackStart, counterAttackAdvance,
                crossPropensity, energyCost, sanctionRisk, chanceInjuryRisk, multiplier);
    }

    private static void requirePositiveAndFinite(String name, double value) {
        boolean isPositiveAndFinite = value > 0.0 && !Double.isInfinite(value);
        if (!isPositiveAndFinite) {
            throw new IllegalArgumentException(name + " must be positive and finite, was " + value);
        }
    }
}
