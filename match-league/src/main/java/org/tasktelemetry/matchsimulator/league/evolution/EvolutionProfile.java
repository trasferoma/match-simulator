package org.tasktelemetry.matchsimulator.league.evolution;

import java.util.List;
import java.util.Objects;

import org.tasktelemetry.matchsimulator.engine.team.DevelopmentTraits;
import org.tasktelemetry.matchsimulator.engine.team.Player;

public record EvolutionProfile(
        AgeCurve physical,
        AgeCurve technical,
        AgeCurve experience,
        TraitScale talentScale,
        TraitScale resilienceScale,
        ResultsRule results,
        RetirementCurve retirement) {

    public EvolutionProfile {
        Objects.requireNonNull(physical, "physical curve must not be null");
        Objects.requireNonNull(technical, "technical curve must not be null");
        Objects.requireNonNull(experience, "experience curve must not be null");
        Objects.requireNonNull(talentScale, "talent scale must not be null");
        Objects.requireNonNull(resilienceScale, "resilience scale must not be null");
        Objects.requireNonNull(results, "results rule must not be null");
        Objects.requireNonNull(retirement, "retirement curve must not be null");
    }

    public static EvolutionProfile defaults() {
        AgeCurve physical = new AgeCurve(24, 28, 1, 2);
        AgeCurve technical = new AgeCurve(26, 31, 1, 1);
        AgeCurve experience = new AgeCurve(27, 32, 1, 1);
        TraitScale talentScale = new TraitScale(400, 1600);
        TraitScale resilienceScale = new TraitScale(1600, 400);
        ResultsRule results = new ResultsRule(900, 2, 2);
        List<Integer> retirementPerMille = List.of(150, 350);
        RetirementCurve retirement = new RetirementCurve(33, 35, retirementPerMille, 30, 250);
        return new EvolutionProfile(physical, technical, experience, talentScale, resilienceScale, results,
                retirement);
    }

    public record AgeCurve(int growthEndsAtAge, int declineStartsAtAge, int growthPerYear, int declinePerYear) {

        public AgeCurve {
            requireOrderedAges(growthEndsAtAge, declineStartsAtAge);
            requireNotNegative("growth per year", growthPerYear);
            requireNotNegative("decline per year", declinePerYear);
        }

        public int baseStepAt(int age) {
            if (age < growthEndsAtAge) {
                return growthPerYear;
            }
            if (age >= declineStartsAtAge) {
                return -declinePerYear;
            }
            return 0;
        }

        private static void requireOrderedAges(int growthEndsAtAge, int declineStartsAtAge) {
            if (growthEndsAtAge > declineStartsAtAge) {
                throw new IllegalArgumentException("growth must end before the decline starts, was "
                        + growthEndsAtAge + " and " + declineStartsAtAge);
            }
        }

        private static void requireNotNegative(String description, int value) {
            if (value < 0) {
                throw new IllegalArgumentException(description + " must not be negative, was " + value);
            }
        }
    }

    public record TraitScale(int perMilleAtMinimumTrait, int perMilleAtMaximumTrait) {

        public static final int NEUTRAL_PER_MILLE = 1000;

        public TraitScale {
            requirePositive("scale at the minimum trait", perMilleAtMinimumTrait);
            requirePositive("scale at the maximum trait", perMilleAtMaximumTrait);
        }

        public int perMilleOf(int trait) {
            if (trait <= DevelopmentTraits.NEUTRAL_VALUE) {
                int stepsFromMinimum = trait - DevelopmentTraits.MIN_VALUE;
                int stepsToNeutral = DevelopmentTraits.NEUTRAL_VALUE - DevelopmentTraits.MIN_VALUE;
                return interpolate(perMilleAtMinimumTrait, NEUTRAL_PER_MILLE, stepsFromMinimum, stepsToNeutral);
            }
            int stepsFromNeutral = trait - DevelopmentTraits.NEUTRAL_VALUE;
            int stepsToMaximum = DevelopmentTraits.MAX_VALUE - DevelopmentTraits.NEUTRAL_VALUE;
            return interpolate(NEUTRAL_PER_MILLE, perMilleAtMaximumTrait, stepsFromNeutral, stepsToMaximum);
        }

        private static int interpolate(int from, int to, int steps, int totalSteps) {
            double distance = (double) (to - from) * steps / totalSteps;
            return (int) Math.round(from + distance);
        }

        private static void requirePositive(String description, int value) {
            if (value < 1) {
                throw new IllegalArgumentException(description + " must be positive, was " + value);
            }
        }
    }

    public record ResultsRule(int minimumSeasonMinutes, int stepPerRatingPoint, int maximumStep) {

        public ResultsRule {
            requireAtLeast("minimum season minutes", 1, minimumSeasonMinutes);
            requireAtLeast("step per rating point", 0, stepPerRatingPoint);
            requireAtLeast("maximum results step", 0, maximumStep);
        }

        private static void requireAtLeast(String description, int minimum, int value) {
            if (value < minimum) {
                throw new IllegalArgumentException(
                        description + " must be at least " + minimum + ", was " + value);
            }
        }
    }

    public record RetirementCurve(
            int startAge,
            int certainAge,
            List<Integer> perMilleByAge,
            int perMillePerPhysicalPoint,
            int maximumPhysicalPerMille) {

        private static final int CERTAIN_PER_MILLE = 1000;

        public RetirementCurve {
            requireAgesInOrder(startAge, certainAge);
            Objects.requireNonNull(perMilleByAge, "retirement probabilities must not be null");
            perMilleByAge = List.copyOf(perMilleByAge);
            requireOneProbabilityPerUncertainAge(startAge, certainAge, perMilleByAge);
            requireProbabilitiesInRange(perMilleByAge);
            requireNotNegative("physical points weight", perMillePerPhysicalPoint);
            requireNotNegative("maximum physical contribution", maximumPhysicalPerMille);
        }

        public int perMilleAt(int age) {
            return perMilleByAge.get(age - startAge);
        }

        private static void requireAgesInOrder(int startAge, int certainAge) {
            boolean isInOrder = startAge >= Player.MIN_AGE && startAge <= certainAge
                    && certainAge <= Player.MAX_AGE;
            if (!isInOrder) {
                throw new IllegalArgumentException("retirement ages must satisfy " + Player.MIN_AGE
                        + " <= start <= certain <= " + Player.MAX_AGE + ", was " + startAge + " and "
                        + certainAge);
            }
        }

        private static void requireOneProbabilityPerUncertainAge(int startAge, int certainAge,
                List<Integer> perMilleByAge) {
            int uncertainAges = certainAge - startAge;
            if (perMilleByAge.size() != uncertainAges) {
                throw new IllegalArgumentException("retirement needs one probability for each of the "
                        + uncertainAges + " ages before the certain age, was " + perMilleByAge.size());
            }
        }

        private static void requireProbabilitiesInRange(List<Integer> perMilleByAge) {
            boolean isInRange = perMilleByAge.stream()
                    .allMatch(perMille -> perMille >= 0 && perMille <= CERTAIN_PER_MILLE);
            if (!isInRange) {
                throw new IllegalArgumentException(
                        "retirement probabilities must be between 0 and 1000 per mille, was " + perMilleByAge);
            }
        }

        private static void requireNotNegative(String description, int value) {
            if (value < 0) {
                throw new IllegalArgumentException(description + " must not be negative, was " + value);
            }
        }
    }
}
