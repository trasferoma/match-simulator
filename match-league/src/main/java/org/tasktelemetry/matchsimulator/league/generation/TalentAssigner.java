package org.tasktelemetry.matchsimulator.league.generation;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

import org.tasktelemetry.matchsimulator.engine.MatchRandom;
import org.tasktelemetry.matchsimulator.league.generation.TalentProfile.TalentRule;

public final class TalentAssigner {

    private final TalentProfile profile;

    public TalentAssigner(TalentProfile profile) {
        this.profile = Objects.requireNonNull(profile, "talent profile must not be null");
    }

    public List<Integer> deviationsOf(TalentRule rule, List<Integer> ages, MatchRandom random) {
        if (!rule.hasTalents()) {
            return Collections.nCopies(ages.size(), 0);
        }
        requireRoomForCompensation(rule, ages.size());
        int talentCount = drawTalentCount(rule, random);
        List<Integer> talentPositions = drawTalentPositions(talentCount, ages, random);
        return spreadDeviations(rule.talentBonus(), talentPositions, ages.size());
    }

    private static void requireRoomForCompensation(TalentRule rule, int rosterSize) {
        if (rule.maximumTalents() >= rosterSize) {
            throw new IllegalArgumentException("a roster of " + rosterSize + " players cannot compensate up to "
                    + rule.maximumTalents() + " talents");
        }
    }

    private static int drawTalentCount(TalentRule rule, MatchRandom random) {
        return random.nextIntInclusive(rule.minimumTalents(), rule.maximumTalents());
    }

    private List<Integer> drawTalentPositions(int talentCount, List<Integer> ages, MatchRandom random) {
        List<Integer> candidates = allPositionsOf(ages);
        List<Integer> talentPositions = new ArrayList<>();
        for (int drawn = 0; drawn < talentCount; drawn++) {
            Integer position = drawWeightedPosition(candidates, ages, random);
            talentPositions.add(position);
            candidates.remove(position);
        }
        return talentPositions;
    }

    private static List<Integer> allPositionsOf(List<Integer> ages) {
        return IntStream.range(0, ages.size())
                .boxed()
                .collect(Collectors.toCollection(ArrayList::new));
    }

    private int drawWeightedPosition(List<Integer> candidates, List<Integer> ages, MatchRandom random) {
        double totalWeight = totalWeightOf(candidates, ages);
        double target = random.nextDouble() * totalWeight;
        double cumulativeWeight = 0.0;
        for (int candidate : candidates) {
            cumulativeWeight += weightOfPosition(candidate, ages);
            if (target < cumulativeWeight) {
                return candidate;
            }
        }
        return candidates.get(candidates.size() - 1);
    }

    private double totalWeightOf(List<Integer> candidates, List<Integer> ages) {
        double totalWeight = 0.0;
        for (int candidate : candidates) {
            totalWeight += weightOfPosition(candidate, ages);
        }
        return totalWeight;
    }

    private double weightOfPosition(int position, List<Integer> ages) {
        int age = ages.get(position);
        return profile.weightOf(age);
    }

    private static List<Integer> spreadDeviations(int talentBonus, List<Integer> talentPositions, int rosterSize) {
        int totalBonus = talentPositions.size() * talentBonus;
        int others = rosterSize - talentPositions.size();
        int baseDrop = totalBonus / others;
        int playersDroppingOneMore = totalBonus % others;
        List<Integer> deviations = new ArrayList<>();
        int othersSeen = 0;
        for (int position = 0; position < rosterSize; position++) {
            if (talentPositions.contains(position)) {
                deviations.add(talentBonus);
                continue;
            }
            int extraDrop = othersSeen < playersDroppingOneMore ? 1 : 0;
            deviations.add(-(baseDrop + extraDrop));
            othersSeen++;
        }
        return deviations;
    }
}
