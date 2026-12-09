package org.tasktelemetry.matchsimulator.calibration.league;

import java.util.List;
import java.util.Objects;

public record EvolutionStopCriteria(double maximumStrengthShift, double maximumClippedShare) {

    private static final String STRENGTH_SHIFT = "spostamento massimo della forza media di una serie fra la prima"
            + " e l'ultima stagione";
    private static final String CLIPPED_SHARE = "quota massima di attributi a 1 o 100 in una stagione";

    public EvolutionStopCriteria {
        requirePositive("maximum strength shift", maximumStrengthShift);
        requirePositive("maximum clipped share", maximumClippedShare);
    }

    public static EvolutionStopCriteria defaults() {
        double maximumStrengthShift = 3.0;
        double maximumClippedShare = 0.02;
        return new EvolutionStopCriteria(maximumStrengthShift, maximumClippedShare);
    }

    public List<CriterionOutcome> evaluate(List<SeasonChain> chains) {
        Objects.requireNonNull(chains, "chains must not be null");
        List<SeasonChain> measuredChains = chains.stream()
                .filter(SeasonChain::hasEvolutionMeasures)
                .toList();
        if (measuredChains.isEmpty()) {
            return List.of();
        }
        double strengthShift = largestStrengthShift(measuredChains);
        double clippedShare = largestClippedShare(measuredChains);
        CriterionOutcome shiftOutcome = new CriterionOutcome(STRENGTH_SHIFT, strengthShift, maximumStrengthShift);
        CriterionOutcome clippedOutcome = new CriterionOutcome(CLIPPED_SHARE, clippedShare, maximumClippedShare);
        return List.of(shiftOutcome, clippedOutcome);
    }

    private double largestStrengthShift(List<SeasonChain> chains) {
        return chains.stream()
                .mapToDouble(this::largestStrengthShiftOf)
                .max()
                .orElseThrow();
    }

    private double largestStrengthShiftOf(SeasonChain chain) {
        List<SeasonSummary> seasons = chain.seasons();
        SeasonSummary first = seasons.get(0);
        int lastIndex = seasons.size() - 1;
        SeasonSummary last = seasons.get(lastIndex);
        return first.divisionStrengths().stream()
                .mapToDouble(firstStrength -> shiftBetween(firstStrength, last))
                .max()
                .orElseThrow();
    }

    private double shiftBetween(DivisionStrength firstStrength, SeasonSummary last) {
        double lastStrength = strengthOf(last, firstStrength.division());
        double firstValue = firstStrength.strength();
        return Math.abs(lastStrength - firstValue);
    }

    private double strengthOf(SeasonSummary season, String division) {
        return season.divisionStrengths().stream()
                .filter(strength -> strength.division().equals(division))
                .mapToDouble(DivisionStrength::strength)
                .findFirst()
                .orElseThrow();
    }

    private double largestClippedShare(List<SeasonChain> chains) {
        return chains.stream()
                .flatMap(chain -> chain.evolutions().stream())
                .mapToDouble(EvolutionMeasure::clippedShare)
                .max()
                .orElseThrow();
    }

    private static void requirePositive(String field, double value) {
        if (value <= 0.0) {
            throw new IllegalArgumentException(field + " must be positive, was " + value);
        }
    }
}
