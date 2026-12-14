package org.tasktelemetry.matchsimulator.league.economy;

import java.util.Collection;
import java.util.Collections;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.TreeMap;

import org.tasktelemetry.matchsimulator.engine.team.Player;

public record ValueProfile(
        int minimumThousands,
        int maximumThousands,
        Map<Integer, Integer> youthPremiumByAge,
        Map<Integer, Integer> ageDiscountByAge,
        int talentWeight) {

    public ValueProfile {
        Objects.requireNonNull(youthPremiumByAge, "youth premium by age must not be null");
        Objects.requireNonNull(ageDiscountByAge, "age discount by age must not be null");
        ProfileValueUtility.requirePositive("minimum value", minimumThousands);
        requireMaximumAboveMinimum(minimumThousands, maximumThousands);
        ProfileValueUtility.requirePositive("talent weight", talentWeight);
        youthPremiumByAge = orderedCopy(youthPremiumByAge);
        ageDiscountByAge = orderedCopy(ageDiscountByAge);
        requireNotEmptyWithPlayerAges("youth premium by age", youthPremiumByAge);
        requireNotEmptyWithPlayerAges("age discount by age", ageDiscountByAge);
        Collection<Integer> premiums = youthPremiumByAge.values();
        ProfileValueUtility.requireAllPositive("youth premium percent", premiums);
        requireDiscountsBetweenMinus99AndMinus1(ageDiscountByAge);
    }

    private static Map<Integer, Integer> orderedCopy(Map<Integer, Integer> percentByAge) {
        Map<Integer, Integer> sorted = new TreeMap<>(percentByAge);
        return Collections.unmodifiableMap(sorted);
    }

    private static void requireMaximumAboveMinimum(int minimumThousands, int maximumThousands) {
        if (maximumThousands <= minimumThousands) {
            throw new IllegalArgumentException("maximum value must be above the minimum " + minimumThousands
                    + ", found " + maximumThousands);
        }
    }

    private static void requireNotEmptyWithPlayerAges(String name, Map<Integer, Integer> percentByAge) {
        Set<Integer> ages = percentByAge.keySet();
        ProfileValueUtility.requireNotEmpty(name, ages);
        for (int age : ages) {
            boolean isPlayerAge = age >= Player.MIN_AGE && age <= Player.MAX_AGE;
            if (!isPlayerAge) {
                throw new IllegalArgumentException(name + " has the age " + age + ", outside "
                        + Player.MIN_AGE + " to " + Player.MAX_AGE);
            }
        }
    }

    private static void requireDiscountsBetweenMinus99AndMinus1(Map<Integer, Integer> discountByAge) {
        for (Map.Entry<Integer, Integer> entry : discountByAge.entrySet()) {
            int percent = entry.getValue();
            boolean isDiscount = percent < 0 && percent > -100;
            if (!isDiscount) {
                throw new IllegalArgumentException("age discount percent at age " + entry.getKey()
                        + " must be between -99 and -1, found " + percent);
            }
        }
    }
}
