package org.tasktelemetry.matchsimulator.league.generation;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.stream.IntStream;

import org.junit.jupiter.api.Test;
import org.tasktelemetry.matchsimulator.engine.MatchRandom;
import org.tasktelemetry.matchsimulator.engine.team.Player;

class AgeProfileTest {

    private static final int ROSTER_SIZE = 18;
    private static final int RANDOM_ROSTERS = 300;
    private static final double MEAN_SHIFT_BOUND = 0.5;

    private final AgeProfile defaults = AgeProfile.defaults();

    @Test
    void theDefaultsAreTheStartingValuesOfTheSpecification() {
        assertThat(defaults).isEqualTo(new AgeProfile(17, 36, 26, 31, 1, 1));
    }

    @Test
    void inconsistentParametersAreRejected() {
        assertThatIllegalArgumentException().isThrownBy(() -> new AgeProfile(37, 36, 26, 31, 1, 1));
        assertThatIllegalArgumentException().isThrownBy(() -> new AgeProfile(17, 36, 32, 31, 1, 1));
        assertThatIllegalArgumentException().isThrownBy(() -> new AgeProfile(17, 36, 16, 31, 1, 1));
        assertThatIllegalArgumentException().isThrownBy(() -> new AgeProfile(17, 36, 26, 37, 1, 1));
        assertThatIllegalArgumentException().isThrownBy(() -> new AgeProfile(Player.MIN_AGE - 1, 36, 26, 31, 1, 1));
        assertThatIllegalArgumentException().isThrownBy(() -> new AgeProfile(17, Player.MAX_AGE + 1, 26, 31, 1, 1));
        assertThatIllegalArgumentException().isThrownBy(() -> new AgeProfile(17, 36, 26, 31, -1, 1));
        assertThatIllegalArgumentException().isThrownBy(() -> new AgeProfile(17, 36, 26, 31, 1, -1));
    }

    @Test
    void theWholeRangeOfPlayerAgesAndAPeakOfOneYearAreAccepted() {
        AgeProfile widest = new AgeProfile(Player.MIN_AGE, Player.MAX_AGE, 30, 30, 0, 0);

        assertThat(widest.maximumShift()).isZero();
    }

    @Test
    void thePenaltyIsZeroInThePeakAndGrowsByTheRateOfEachSideOutsideIt() {
        AgeProfile uneven = new AgeProfile(17, 36, 26, 31, 2, 3);

        assertThat(IntStream.rangeClosed(26, 31).map(defaults::penaltyOf)).containsOnly(0);
        assertThat(defaults.penaltyOf(25)).isEqualTo(1);
        assertThat(defaults.penaltyOf(17)).isEqualTo(9);
        assertThat(defaults.penaltyOf(32)).isEqualTo(1);
        assertThat(defaults.penaltyOf(36)).isEqualTo(5);
        assertThat(uneven.penaltyOf(24)).isEqualTo(4);
        assertThat(uneven.penaltyOf(33)).isEqualTo(6);
    }

    @Test
    void theMaximumShiftIsTheLargestPenaltyOfTheGenerationRange() {
        AgeProfile doubledYouth = new AgeProfile(17, 36, 26, 31, 2, 1);
        AgeProfile veteransOnly = new AgeProfile(17, 36, 26, 31, 0, 2);

        assertThat(defaults.maximumShift()).isEqualTo(9);
        assertThat(doubledYouth.maximumShift()).isEqualTo(18);
        assertThat(veteransOnly.maximumShift()).isEqualTo(10);
    }

    @Test
    void aRosterOfAllAgesHasTheShiftsOfTheSpecificationRoundedAroundTheMeanPenalty() {
        List<Integer> ages = IntStream.rangeClosed(17, 36).boxed().toList();

        List<Integer> shifts = defaults.shiftsOf(ages);

        assertThat(shifts).containsExactly(-6, -5, -4, -3, -2, -1, 0, 1, 2, 3, 3, 3, 3, 3, 3, 2, 1, 0, -1, -2);
    }

    @Test
    void theExtremeRosterWithOnePlayerInThePeakAndTheOthersAtTheMinimumAgeReachesTheMaximumShift() {
        List<Integer> ages = extremeRoster(defaults);

        List<Integer> shifts = defaults.shiftsOf(ages);

        assertThat(shifts.get(0)).isEqualTo(defaults.maximumShift());
        assertThat(shifts.subList(1, ROSTER_SIZE)).containsOnly(0);
    }

    @Test
    void withAPenaltyOfTwoPerYearTheExtremeRosterStaysUnderTheMaximumShift() {
        AgeProfile doubledPenalties = new AgeProfile(17, 36, 26, 31, 2, 2);
        List<Integer> ages = extremeRoster(doubledPenalties);

        List<Integer> shifts = doubledPenalties.shiftsOf(ages);

        assertThat(doubledPenalties.maximumShift()).isEqualTo(18);
        assertThat(shifts.get(0)).isEqualTo(17);
        assertThat(shifts).allMatch(shift -> Math.abs(shift) <= doubledPenalties.maximumShift());
    }

    @Test
    void inEveryRosterThePlayerInThePeakHasTheHighestShiftAndTheShiftDoesNotGrowAwayFromThePeak() {
        List<Integer> ages = IntStream.rangeClosed(17, 36).boxed().toList();

        List<Integer> shifts = defaults.shiftsOf(ages);

        int highest = Collections.max(shifts);
        for (int age = defaults.peakFromAge(); age <= defaults.peakToAge(); age++) {
            assertThat(shifts.get(ages.indexOf(age))).isEqualTo(highest);
        }
        for (int age = 17; age < defaults.peakFromAge(); age++) {
            assertThat(shifts.get(ages.indexOf(age))).isLessThanOrEqualTo(shifts.get(ages.indexOf(age + 1)));
        }
        for (int age = defaults.peakToAge(); age < 36; age++) {
            assertThat(shifts.get(ages.indexOf(age))).isGreaterThanOrEqualTo(shifts.get(ages.indexOf(age + 1)));
        }
    }

    @Test
    void inRandomRostersTheShiftsStayWithinTheMaximumAndTheirMeanIsAlmostZero() {
        RosterAgeSelector selector = new RosterAgeSelector(defaults);
        for (long seed = 1; seed <= RANDOM_ROSTERS; seed++) {
            List<Integer> ages = selector.select(ROSTER_SIZE, new MatchRandom(seed));

            List<Integer> shifts = defaults.shiftsOf(ages);

            double meanShift = shifts.stream().mapToInt(Integer::intValue).average().orElseThrow();
            assertThat(shifts).allMatch(shift -> Math.abs(shift) <= defaults.maximumShift());
            assertThat(meanShift).isBetween(-MEAN_SHIFT_BOUND, MEAN_SHIFT_BOUND);
        }
    }

    @Test
    void withoutPenaltiesTheAgeMovesNoValue() {
        AgeProfile noAgeEffect = new AgeProfile(17, 36, 26, 31, 0, 0);
        List<Integer> ages = IntStream.rangeClosed(17, 36).boxed().toList();

        assertThat(noAgeEffect.shiftsOf(ages)).containsOnly(0);
        assertThat(noAgeEffect.maximumShift()).isZero();
    }

    @Test
    void anEmptyOrMissingRosterOfAgesIsRejected() {
        assertThatIllegalArgumentException().isThrownBy(() -> defaults.shiftsOf(List.of()));
        assertThatNullPointerException().isThrownBy(() -> defaults.shiftsOf(null));
    }

    @Test
    void theShiftsOfARosterAreTheSameEveryTimeTheyAreComputed() {
        List<Integer> ages = List.of(18, 22, 27, 29, 31, 33, 35, 36, 17, 25);

        assertThat(defaults.shiftsOf(ages)).isEqualTo(defaults.shiftsOf(ages));
    }

    private List<Integer> extremeRoster(AgeProfile profile) {
        List<Integer> ages = new ArrayList<>();
        ages.add(profile.peakFromAge());
        for (int position = 1; position < ROSTER_SIZE; position++) {
            ages.add(profile.minimumAge());
        }
        return ages;
    }
}
