package org.tasktelemetry.matchsimulator.league.evolution;

import java.util.Objects;
import java.util.stream.IntStream;

import org.tasktelemetry.matchsimulator.engine.MatchRandom;
import org.tasktelemetry.matchsimulator.engine.team.Player;
import org.tasktelemetry.matchsimulator.engine.team.PlayerAttributes;
import org.tasktelemetry.matchsimulator.league.evolution.EvolutionProfile.RetirementCurve;
import org.tasktelemetry.matchsimulator.league.evolution.EvolutionProfile.TraitScale;

public final class RetirementRule {

    private static final int PER_MILLE = 1000;

    private final RetirementCurve curve;
    private final TraitScale resilienceScale;

    public RetirementRule(EvolutionProfile profile) {
        Objects.requireNonNull(profile, "evolution profile must not be null");
        this.curve = profile.retirement();
        this.resilienceScale = profile.resilienceScale();
    }

    public boolean retires(Player player, MatchRandom random) {
        int age = player.age();
        if (isBeforeRetirementWindow(age)) {
            return false;
        }
        if (isCertainToRetire(age)) {
            return true;
        }
        double probability = retirementProbabilityOf(player);
        return random.occurs(probability);
    }

    private boolean isBeforeRetirementWindow(int age) {
        return age < curve.startAge();
    }

    private boolean isCertainToRetire(int age) {
        return age >= curve.certainAge();
    }

    private double retirementProbabilityOf(Player player) {
        int ageProbabilityPerMille = curve.perMilleAt(player.age());
        int resiliencePerMille = resilienceScale.perMilleOf(player.traits().resilience());
        double scaledPerMille = (double) ageProbabilityPerMille * resiliencePerMille / PER_MILLE;
        double physicalPerMille = physicalDeclineContributionPerMille(player.attributes());
        double totalPerMille = Math.clamp(scaledPerMille + physicalPerMille, 0.0, PER_MILLE);
        return totalPerMille / PER_MILLE;
    }

    private double physicalDeclineContributionPerMille(PlayerAttributes attributes) {
        double allValuesMean = meanOfAllValues(attributes);
        double physicalMean = (attributes.stamina() + attributes.pace()) / 2.0;
        double physicalDeclinePoints = allValuesMean - physicalMean;
        double contribution = physicalDeclinePoints * curve.perMillePerPhysicalPoint();
        double limit = curve.maximumPhysicalPerMille();
        return Math.clamp(contribution, -limit, limit);
    }

    private static double meanOfAllValues(PlayerAttributes attributes) {
        return IntStream.of(
                attributes.passing(),
                attributes.dribbling(),
                attributes.shooting(),
                attributes.tackling(),
                attributes.positioning(),
                attributes.pace(),
                attributes.aerial(),
                attributes.goalkeeping(),
                attributes.stamina())
                .average()
                .orElseThrow();
    }
}
