package org.tasktelemetry.matchsimulator.league.generation;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.tasktelemetry.matchsimulator.engine.MatchRandom;

class RosterAgeSelectorTest {

    private static final int ROSTER_SIZE = 18;
    private static final long SEED = 7L;

    private final AgeProfile profile = AgeProfile.defaults();
    private final RosterAgeSelector selector = new RosterAgeSelector(profile);

    @Test
    void everyAgeIsBetweenTheMinimumAndTheMaximumOfTheProfile() {
        for (long seed = 1; seed <= 50; seed++) {
            List<Integer> ages = selector.select(ROSTER_SIZE, new MatchRandom(seed));

            assertThat(ages).hasSize(ROSTER_SIZE);
            assertThat(ages).allMatch(age -> age >= profile.minimumAge() && age <= profile.maximumAge());
        }
    }

    @Test
    void theAgesAreTheDrawsOfTheGeneratorInTheOrderOfTheRoster() {
        MatchRandom replay = new MatchRandom(SEED);
        List<Integer> expected = new ArrayList<>();
        for (int position = 0; position < ROSTER_SIZE; position++) {
            expected.add(replay.nextIntInclusive(profile.minimumAge(), profile.maximumAge()));
        }

        List<Integer> ages = selector.select(ROSTER_SIZE, new MatchRandom(SEED));

        assertThat(ages).isEqualTo(expected);
    }

    @Test
    void theSelectionConsumesOneDrawPerPlayerAndNothingMore() {
        MatchRandom afterSelection = new MatchRandom(SEED);
        selector.select(ROSTER_SIZE, afterSelection);
        MatchRandom afterReplay = new MatchRandom(SEED);
        for (int position = 0; position < ROSTER_SIZE; position++) {
            afterReplay.nextIntInclusive(profile.minimumAge(), profile.maximumAge());
        }

        assertThat(afterSelection.nextDouble()).isEqualTo(afterReplay.nextDouble());
    }

    @Test
    void theSameSeedGivesTheSameAgesAndAnotherSeedOtherAges() {
        List<Integer> first = selector.select(ROSTER_SIZE, new MatchRandom(SEED));
        List<Integer> again = selector.select(ROSTER_SIZE, new MatchRandom(SEED));
        List<Integer> other = selector.select(ROSTER_SIZE, new MatchRandom(SEED + 1));

        assertThat(again).isEqualTo(first);
        assertThat(other).isNotEqualTo(first);
    }
}
