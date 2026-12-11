package org.tasktelemetry.matchsimulator.league.management;

import java.util.List;
import java.util.Objects;
import java.util.OptionalInt;

public record LeadersImpactProfile(List<Integer> scorerBonusTenths, List<Integer> goalkeeperBonusTenths) {

    public LeadersImpactProfile {
        Objects.requireNonNull(scorerBonusTenths, "scorer bonuses must not be null");
        Objects.requireNonNull(goalkeeperBonusTenths, "goalkeeper bonuses must not be null");
        scorerBonusTenths = List.copyOf(scorerBonusTenths);
        goalkeeperBonusTenths = List.copyOf(goalkeeperBonusTenths);
        requireValidBonuses("scorer", scorerBonusTenths);
        requireValidBonuses("goalkeeper", goalkeeperBonusTenths);
    }

    public OptionalInt scorerBonusTenthsOf(int position) {
        return bonusAt(scorerBonusTenths, position);
    }

    public OptionalInt goalkeeperBonusTenthsOf(int position) {
        return bonusAt(goalkeeperBonusTenths, position);
    }

    private static OptionalInt bonusAt(List<Integer> bonuses, int position) {
        boolean hasBonus = position >= 1 && position <= bonuses.size();
        if (!hasBonus) {
            return OptionalInt.empty();
        }
        int bonusTenths = bonuses.get(position - 1);
        return OptionalInt.of(bonusTenths);
    }

    private static void requireValidBonuses(String ranking, List<Integer> bonuses) {
        if (bonuses.isEmpty()) {
            throw new IllegalArgumentException(ranking + " bonuses must not be empty");
        }
        int previous = Integer.MAX_VALUE;
        for (int bonus : bonuses) {
            requirePositive(ranking, bonus);
            requireNotAbove(ranking, bonus, previous);
            previous = bonus;
        }
    }

    private static void requirePositive(String ranking, int bonus) {
        if (bonus <= 0) {
            throw new IllegalArgumentException(ranking + " bonus must be positive, found " + bonus);
        }
    }

    private static void requireNotAbove(String ranking, int bonus, int previous) {
        if (bonus > previous) {
            throw new IllegalArgumentException(ranking + " bonuses must not grow with the position, found "
                    + bonus + " after " + previous);
        }
    }
}
