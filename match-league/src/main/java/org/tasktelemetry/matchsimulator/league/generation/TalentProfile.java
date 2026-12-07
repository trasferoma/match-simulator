package org.tasktelemetry.matchsimulator.league.generation;

import java.util.Collections;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

import org.tasktelemetry.matchsimulator.engine.team.Player;
import org.tasktelemetry.matchsimulator.league.model.TeamTier;

public record TalentProfile(Map<TeamTier, TalentRule> rules, List<AgeWeight> ageWeights) {

    private static final TalentRule NO_RULE = TalentRule.none();

    public TalentProfile {
        Objects.requireNonNull(rules, "talent rules must not be null");
        Objects.requireNonNull(ageWeights, "age weights must not be null");
        rules = copyOfRules(rules);
        ageWeights = List.copyOf(ageWeights);
        requireWeightsFromTheYoungestAge(ageWeights);
        requireAscendingAges(ageWeights);
    }

    public static TalentProfile none() {
        AgeWeight sameWeightForEveryAge = new AgeWeight(Player.MIN_AGE, 1.0);
        Map<TeamTier, TalentRule> noRules = new EnumMap<>(TeamTier.class);
        List<AgeWeight> weights = List.of(sameWeightForEveryAge);
        return new TalentProfile(noRules, weights);
    }

    public static TalentProfile defaults() {
        TalentRule weakTeamsRule = new TalentRule(1, 2, 15);
        AgeWeight youth = new AgeWeight(Player.MIN_AGE, 3.0);
        AgeWeight young = new AgeWeight(22, 2.0);
        AgeWeight prime = new AgeWeight(27, 1.0);
        AgeWeight veteran = new AgeWeight(31, 0.5);
        Map<TeamTier, TalentRule> rules = new EnumMap<>(TeamTier.class);
        rules.put(TeamTier.WEAK, weakTeamsRule);
        List<AgeWeight> weights = List.of(youth, young, prime, veteran);
        return new TalentProfile(rules, weights);
    }

    public TalentRule ruleOf(TeamTier tier) {
        return rules.getOrDefault(tier, NO_RULE);
    }

    public double weightOf(int age) {
        double weight = ageWeights.get(0).weight();
        for (AgeWeight candidate : ageWeights) {
            if (candidate.fromAge() <= age) {
                weight = candidate.weight();
            }
        }
        return weight;
    }

    private static Map<TeamTier, TalentRule> copyOfRules(Map<TeamTier, TalentRule> rules) {
        Map<TeamTier, TalentRule> copy = new EnumMap<>(TeamTier.class);
        copy.putAll(rules);
        return Collections.unmodifiableMap(copy);
    }

    private static void requireWeightsFromTheYoungestAge(List<AgeWeight> ageWeights) {
        boolean startsFromTheYoungestAge = !ageWeights.isEmpty() && ageWeights.get(0).fromAge() == Player.MIN_AGE;
        if (!startsFromTheYoungestAge) {
            throw new IllegalArgumentException(
                    "age weights must start from the youngest player age " + Player.MIN_AGE);
        }
    }

    private static void requireAscendingAges(List<AgeWeight> ageWeights) {
        for (int index = 1; index < ageWeights.size(); index++) {
            int previousAge = ageWeights.get(index - 1).fromAge();
            int age = ageWeights.get(index).fromAge();
            if (age <= previousAge) {
                throw new IllegalArgumentException(
                        "age weights must have strictly ascending ages, " + age + " follows " + previousAge);
            }
        }
    }

    public record TalentRule(int minimumTalents, int maximumTalents, int talentBonus) {

        public TalentRule {
            requireNotNegative("minimum talents", minimumTalents);
            requireOrderedCounts(minimumTalents, maximumTalents);
            requireRoomForCompensation(maximumTalents);
            requireBonusForTalents(maximumTalents, talentBonus);
        }

        public static TalentRule none() {
            return new TalentRule(0, 0, 0);
        }

        public boolean hasTalents() {
            return maximumTalents > 0;
        }

        public int maximumCompensation() {
            int othersAtTheMaximum = SquadGenerator.ROSTER_SIZE - maximumTalents;
            int totalBonus = maximumTalents * talentBonus;
            return (totalBonus + othersAtTheMaximum - 1) / othersAtTheMaximum;
        }

        private static void requireNotNegative(String description, int value) {
            if (value < 0) {
                throw new IllegalArgumentException(description + " must not be negative, was " + value);
            }
        }

        private static void requireOrderedCounts(int minimumTalents, int maximumTalents) {
            if (minimumTalents > maximumTalents) {
                throw new IllegalArgumentException("minimum talents " + minimumTalents
                        + " must not exceed maximum talents " + maximumTalents);
            }
        }

        private static void requireRoomForCompensation(int maximumTalents) {
            if (maximumTalents >= SquadGenerator.ROSTER_SIZE) {
                throw new IllegalArgumentException("maximum talents must leave players to compensate, was "
                        + maximumTalents + " in a roster of " + SquadGenerator.ROSTER_SIZE);
            }
        }

        private static void requireBonusForTalents(int maximumTalents, int talentBonus) {
            boolean isValid = maximumTalents == 0 ? talentBonus == 0 : talentBonus >= 1;
            if (!isValid) {
                throw new IllegalArgumentException("talent bonus must be positive when talents are drawn and zero"
                        + " otherwise, was " + talentBonus + " with up to " + maximumTalents + " talents");
            }
        }
    }

    public record AgeWeight(int fromAge, double weight) {

        public AgeWeight {
            if (!(weight > 0.0)) {
                throw new IllegalArgumentException("age weight must be positive, was " + weight);
            }
        }
    }
}
