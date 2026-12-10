package org.tasktelemetry.matchsimulator.league.generation;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.tasktelemetry.matchsimulator.engine.MatchRandom;
import org.tasktelemetry.matchsimulator.league.generation.TalentProfile.TalentRule;

class TalentAssignerTest {

    private static final int BONUS = 15;
    private static final int SEEDS = 2000;
    private static final int YOUTH_AGE = 19;
    private static final int PRIME_AGE = 28;
    private static final int HALF_ROSTER = SquadGenerator.ROSTER_SIZE / 2;

    private final TalentAssigner assigner = new TalentAssigner(TalentProfile.defaults());
    private final TalentRule oneOrTwoTalents = new TalentRule(1, 2, BONUS);
    private final List<Integer> mixedAges = mixedAges();

    @Test
    void everyRosterGetsOneOrTwoTalentsEachAboveTheCenterByTheBonus() {
        for (long seed = 1; seed <= SEEDS; seed++) {
            List<Integer> deviations = assigner.deviationsOf(oneOrTwoTalents, mixedAges, new MatchRandom(seed));

            long talents = deviations.stream()
                    .filter(deviation -> deviation > 0)
                    .count();
            assertThat(deviations).hasSize(SquadGenerator.ROSTER_SIZE);
            assertThat(talents).isBetween(1L, 2L);
            assertThat(deviations).filteredOn(deviation -> deviation > 0).containsOnly(BONUS);
        }
    }

    @Test
    void bothTalentCountsOfTheRuleAreDrawnOverManySeeds() {
        List<Long> talentCounts = new ArrayList<>();
        for (long seed = 1; seed <= SEEDS; seed++) {
            List<Integer> deviations = assigner.deviationsOf(oneOrTwoTalents, mixedAges, new MatchRandom(seed));
            long talents = deviations.stream()
                    .filter(deviation -> deviation > 0)
                    .count();
            talentCounts.add(talents);
        }

        assertThat(talentCounts).contains(1L, 2L);
    }

    @Test
    void theDeviationsSumToZeroSoTheMeanOfTheRosterDoesNotMove() {
        for (long seed = 1; seed <= SEEDS; seed++) {
            List<Integer> deviations = assigner.deviationsOf(oneOrTwoTalents, mixedAges, new MatchRandom(seed));

            int sum = deviations.stream()
                    .mapToInt(Integer::intValue)
                    .sum();
            assertThat(sum).isZero();
        }
    }

    @Test
    void theOthersDropByTheSameAmountWithOnePointOfDifferenceAtMostAndNeverRise() {
        for (long seed = 1; seed <= SEEDS; seed++) {
            List<Integer> deviations = assigner.deviationsOf(oneOrTwoTalents, mixedAges, new MatchRandom(seed));

            List<Integer> drops = deviations.stream()
                    .filter(deviation -> deviation <= 0)
                    .toList();
            int largestDrop = -Collections.min(drops);
            int smallestDrop = -Collections.max(drops);
            assertThat(largestDrop - smallestDrop).isLessThanOrEqualTo(1);
            assertThat(largestDrop).isLessThanOrEqualTo(oneOrTwoTalents.maximumCompensation());
        }
    }

    @Test
    void aSingleTalentLeavesFifteenPlayersOnePointLowerAndFiveUnchanged() {
        TalentRule exactlyOne = new TalentRule(1, 1, BONUS);

        List<Integer> deviations = assigner.deviationsOf(exactlyOne, mixedAges, new MatchRandom(5L));

        assertThat(deviations).containsOnlyOnce(BONUS);
        assertThat(deviations.stream().filter(deviation -> deviation == -1).count()).isEqualTo(15L);
        assertThat(deviations.stream().filter(deviation -> deviation == 0).count()).isEqualTo(5L);
    }

    @Test
    void theSameSeedGivesTheSameDeviationsAndDifferentSeedsDiffer() {
        List<Integer> first = assigner.deviationsOf(oneOrTwoTalents, mixedAges, new MatchRandom(11L));
        List<Integer> again = assigner.deviationsOf(oneOrTwoTalents, mixedAges, new MatchRandom(11L));

        List<List<Integer>> others = new ArrayList<>();
        for (long seed = 12; seed < 40; seed++) {
            others.add(assigner.deviationsOf(oneOrTwoTalents, mixedAges, new MatchRandom(seed)));
        }
        assertThat(again).isEqualTo(first);
        assertThat(others).anyMatch(other -> !other.equals(first));
    }

    @Test
    void withoutARuleEveryDeviationIsZeroAndNothingIsDrawn() {
        MatchRandom used = new MatchRandom(9L);
        MatchRandom untouched = new MatchRandom(9L);

        List<Integer> deviations = assigner.deviationsOf(TalentRule.none(), mixedAges, used);

        assertThat(deviations).hasSize(SquadGenerator.ROSTER_SIZE).containsOnly(0);
        assertThat(used.nextDouble()).isEqualTo(untouched.nextDouble());
    }

    @Test
    void aYoungPlayerIsATalentMoreOftenThanAPlayerInThePrime() {
        TalentRule exactlyOne = new TalentRule(1, 1, BONUS);
        int youngTalents = 0;
        int primeTalents = 0;
        for (long seed = 1; seed <= SEEDS; seed++) {
            List<Integer> deviations = assigner.deviationsOf(exactlyOne, youthAndPrimeAges(), new MatchRandom(seed));
            int talentPosition = deviations.indexOf(BONUS);
            if (talentPosition < HALF_ROSTER) {
                youngTalents++;
            } else {
                primeTalents++;
            }
        }

        assertThat(youngTalents).isGreaterThan(2 * primeTalents);
    }

    @Test
    void aRuleThatTheRosterCannotCompensateIsRefused() {
        List<Integer> threeAges = List.of(20, 25, 30);
        MatchRandom random = new MatchRandom(1L);

        assertThatIllegalArgumentException()
                .isThrownBy(() -> assigner.deviationsOf(new TalentRule(3, 3, BONUS), threeAges, random))
                .withMessageContaining("cannot compensate");
    }

    @Test
    void theAssignerNeedsItsTalentProfile() {
        assertThatNullPointerException().isThrownBy(() -> new TalentAssigner(null));
    }

    private static List<Integer> mixedAges() {
        List<Integer> ages = new ArrayList<>();
        for (int position = 0; position < SquadGenerator.ROSTER_SIZE; position++) {
            ages.add(17 + position);
        }
        return ages;
    }

    private static List<Integer> youthAndPrimeAges() {
        List<Integer> ages = new ArrayList<>();
        for (int position = 0; position < SquadGenerator.ROSTER_SIZE; position++) {
            int age = position < HALF_ROSTER ? YOUTH_AGE : PRIME_AGE;
            ages.add(age);
        }
        return ages;
    }
}
