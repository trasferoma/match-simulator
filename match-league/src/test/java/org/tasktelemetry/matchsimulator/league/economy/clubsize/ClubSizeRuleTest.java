package org.tasktelemetry.matchsimulator.league.economy.clubsize;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.tasktelemetry.matchsimulator.league.economy.ClubSize;
import org.tasktelemetry.matchsimulator.league.economy.ClubSizeTrack;

class ClubSizeRuleTest {

    private static final int MARGIN = 2;
    private static final int SMALL_MEDIUM_GROWTH = 4;
    private static final int SMALL_MEDIUM_DESCENT = 3;
    private static final int MEDIUM_LARGE_GROWTH = 6;
    private static final int MEDIUM_LARGE_DESCENT = 5;
    private static final int BELOW_SEASONS = 2;
    private static final int LOWEST_SERIES_SEASONS = 3;
    private static final int PROMOTION_PLACES = 2;
    private static final int MID_TABLE = 10;

    private static final ClubSizeProfile PROFILE = new ClubSizeProfile(MARGIN,
            new ClubSizeStepThresholds(SMALL_MEDIUM_GROWTH, SMALL_MEDIUM_DESCENT),
            new ClubSizeStepThresholds(MEDIUM_LARGE_GROWTH, MEDIUM_LARGE_DESCENT), BELOW_SEASONS,
            LOWEST_SERIES_SEASONS);
    private static final ClubSizeRule RULE = ClubSizeRule.of(PROFILE);

    private static ClubSeasonOutcome promoted(int expected, int finalPosition) {
        return new ClubSeasonOutcome(expected, finalPosition, PROMOTION_PLACES, true, false);
    }

    private static ClubSeasonOutcome notPromoted(int expected, int finalPosition) {
        return new ClubSeasonOutcome(expected, finalPosition, PROMOTION_PLACES, false, false);
    }

    private static ClubSeasonOutcome farAbove() {
        return notPromoted(MID_TABLE, MID_TABLE - MEDIUM_LARGE_GROWTH);
    }

    private static ClubSeasonOutcome farBelow() {
        return notPromoted(MID_TABLE, MID_TABLE + MEDIUM_LARGE_DESCENT);
    }

    private static ClubSeasonOutcome lowestSeries(int expected, int finalPosition) {
        return new ClubSeasonOutcome(expected, finalPosition, PROMOTION_PLACES, false, true);
    }

    @ParameterizedTest
    @CsvSource({"-1,false", "0,true"})
    void aPromotionGrowsTheClubFromTheMarginUp(int offsetFromMargin, boolean grows) {
        int expected = PROMOTION_PLACES + MARGIN + offsetFromMargin;
        ClubSeasonOutcome outcome = promoted(expected, 1);

        ClubSizeVerdict verdict = RULE.verdictOf(ClubSize.SMALL, ClubSizeTrack.none(), outcome);

        assertThat(verdict.isChange()).isEqualTo(grows);
        assertThat(verdict.reason()).isEqualTo(grows
                ? ClubSizeChangeReason.UNEXPECTED_PROMOTION : ClubSizeChangeReason.UNCHANGED);
    }

    @ParameterizedTest
    @CsvSource({"-1,false", "0,true"})
    void finishingFarAboveTheExpectationGrowsTheClubFromNPositionsUp(int offsetFromFar, boolean grows) {
        ClubSeasonOutcome outcome = notPromoted(MID_TABLE, MID_TABLE - MEDIUM_LARGE_GROWTH - offsetFromFar);

        ClubSizeVerdict verdict = RULE.verdictOf(ClubSize.MEDIUM, ClubSizeTrack.none(), outcome);

        assertThat(verdict.isChange()).isEqualTo(grows);
        assertThat(verdict.reason()).isEqualTo(grows
                ? ClubSizeChangeReason.FAR_ABOVE_EXPECTATIONS : ClubSizeChangeReason.UNCHANGED);
    }

    @ParameterizedTest
    @CsvSource({"SMALL,MEDIUM", "MEDIUM,LARGE", "LARGE,LARGE"})
    void aClubGrowsAtMostOneStepAndALargeClubDoesNotGrow(ClubSize size, ClubSize expected) {
        ClubSizeVerdict verdict = RULE.verdictOf(size, ClubSizeTrack.none(), farAbove());

        assertThat(verdict.size()).isEqualTo(expected);
        assertThat(verdict.previousSize()).isEqualTo(size);
    }

    @Test
    void aFirstSeasonFarBelowTheExpectationOnlyCountsAndDoesNotDescend() {
        ClubSizeVerdict verdict = RULE.verdictOf(ClubSize.LARGE, ClubSizeTrack.none(), farBelow());

        assertThat(verdict.isChange()).isFalse();
        assertThat(verdict.track()).isEqualTo(new ClubSizeTrack(1, 0));
    }

    @ParameterizedTest
    @CsvSource({"LARGE,MEDIUM", "MEDIUM,SMALL"})
    void theSecondConsecutiveSeasonFarBelowTheExpectationDescendsOneStep(ClubSize size, ClubSize expected) {
        ClubSizeTrack track = new ClubSizeTrack(BELOW_SEASONS - 1, 0);

        ClubSizeVerdict verdict = RULE.verdictOf(size, track, farBelow());

        assertThat(verdict.size()).isEqualTo(expected);
        assertThat(verdict.reason()).isEqualTo(ClubSizeChangeReason.FAR_BELOW_EXPECTATIONS);
        assertThat(verdict.track()).isEqualTo(ClubSizeTrack.none());
    }

    @Test
    void aSmallClubDoesNotDescendAndItsFarBelowCounterStaysAtZero() {
        ClubSizeTrack track = new ClubSizeTrack(BELOW_SEASONS - 1, 0);

        ClubSizeVerdict verdict = RULE.verdictOf(ClubSize.SMALL, track, farBelow());

        assertThat(verdict.size()).isEqualTo(ClubSize.SMALL);
        assertThat(verdict.track()).isEqualTo(ClubSizeTrack.none());
    }

    @ParameterizedTest
    @CsvSource({"SMALL,3,false", "SMALL,4,true", "MEDIUM,4,false"})
    void eachStepGrowsTheClubFromItsOwnDistance(ClubSize size, int positionsAbove, boolean grows) {
        ClubSeasonOutcome outcome = notPromoted(MID_TABLE, MID_TABLE - positionsAbove);

        ClubSizeVerdict verdict = RULE.verdictOf(size, ClubSizeTrack.none(), outcome);

        assertThat(verdict.isChange()).isEqualTo(grows);
    }

    @ParameterizedTest
    @CsvSource({"MEDIUM,2,false", "MEDIUM,3,true", "LARGE,3,false", "LARGE,4,false", "LARGE,5,true"})
    void eachStepDescendsTheClubFromItsOwnDistanceAfterTheSeasonsBelow(ClubSize size, int positionsBelow,
            boolean descends) {
        ClubSizeTrack track = new ClubSizeTrack(BELOW_SEASONS - 1, 0);
        ClubSeasonOutcome outcome = notPromoted(MID_TABLE, MID_TABLE + positionsBelow);

        ClubSizeVerdict verdict = RULE.verdictOf(size, track, outcome);

        assertThat(verdict.isChange()).isEqualTo(descends);
    }

    @ParameterizedTest
    @CsvSource({"true", "false"})
    void aSeasonNotFarBelowOrWithoutExpectationResetsTheCounter(boolean withExpectation) {
        ClubSizeTrack track = new ClubSizeTrack(BELOW_SEASONS - 1, 0);
        ClubSeasonOutcome outcome = withExpectation
                ? notPromoted(MID_TABLE, MID_TABLE + MEDIUM_LARGE_DESCENT - 1)
                : ClubSeasonOutcome.withoutExpectation(MID_TABLE + MEDIUM_LARGE_DESCENT, PROMOTION_PLACES, false, false);

        ClubSizeVerdict verdict = RULE.verdictOf(ClubSize.LARGE, track, outcome);

        assertThat(verdict.isChange()).isFalse();
        assertThat(verdict.track()).isEqualTo(ClubSizeTrack.none());
    }

    @Test
    void theThirdConsecutiveSeasonAsALargeClubInTheLowestSeriesDescendsEvenIfItGoesWell() {
        ClubSizeTrack track = new ClubSizeTrack(0, LOWEST_SERIES_SEASONS - 1);

        ClubSizeVerdict verdict = RULE.verdictOf(ClubSize.LARGE, track, lowestSeries(1, 1));

        assertThat(verdict.size()).isEqualTo(ClubSize.MEDIUM);
        assertThat(verdict.reason()).isEqualTo(ClubSizeChangeReason.LONG_STAY_IN_LOWEST_SERIES);
        assertThat(verdict.track()).isEqualTo(ClubSizeTrack.none());
    }

    @Test
    void theSecondSeasonAsALargeClubInTheLowestSeriesOnlyCounts() {
        ClubSizeTrack track = new ClubSizeTrack(0, LOWEST_SERIES_SEASONS - 2);

        ClubSizeVerdict verdict = RULE.verdictOf(ClubSize.LARGE, track, lowestSeries(1, 1));

        assertThat(verdict.isChange()).isFalse();
        assertThat(verdict.track()).isEqualTo(new ClubSizeTrack(0, LOWEST_SERIES_SEASONS - 1));
    }

    @ParameterizedTest
    @CsvSource({"LARGE,true", "MEDIUM,false"})
    void aPromotionOrAClubThatIsNotLargeResetsTheLowestSeriesCounter(ClubSize size, boolean promotedClub) {
        ClubSizeTrack track = new ClubSizeTrack(0, LOWEST_SERIES_SEASONS - 1);
        ClubSeasonOutcome outcome = promotedClub ? promoted(1, 1) : lowestSeries(MID_TABLE, MID_TABLE);

        ClubSizeVerdict verdict = RULE.verdictOf(size, track, outcome);

        assertThat(verdict.isChange()).isFalse();
        assertThat(verdict.track().seasonsLargeInLowestSeries()).isZero();
    }

    @Test
    void aLargeClubStayingInTheLowestSeriesCountsEvenWithoutExpectation() {
        ClubSeasonOutcome outcome = ClubSeasonOutcome.withoutExpectation(MID_TABLE, PROMOTION_PLACES, false, true);

        ClubSizeVerdict verdict = RULE.verdictOf(ClubSize.LARGE, ClubSizeTrack.none(), outcome);

        assertThat(verdict.track()).isEqualTo(new ClubSizeTrack(0, 1));
    }

    @Test
    void withoutExpectationNothingGrowsEvenWithAPromotion() {
        ClubSeasonOutcome outcome = ClubSeasonOutcome.withoutExpectation(1, PROMOTION_PLACES, true, false);

        ClubSizeVerdict verdict = RULE.verdictOf(ClubSize.SMALL, ClubSizeTrack.none(), outcome);

        assertThat(verdict.isChange()).isFalse();
    }

    @Test
    void aLargeClubDoesNotGrowAndItsFarBelowCounterIsResetByAGoodSeason() {
        ClubSizeTrack track = new ClubSizeTrack(1, 1);
        ClubSeasonOutcome outcome = lowestSeries(MID_TABLE, MID_TABLE - MEDIUM_LARGE_GROWTH);

        ClubSizeVerdict verdict = RULE.verdictOf(ClubSize.LARGE, track, outcome);

        assertThat(verdict.size()).isEqualTo(ClubSize.LARGE);
        assertThat(verdict.track()).isEqualTo(new ClubSizeTrack(0, 2));
    }

    @Test
    void anUnexpectedPromotionWinsOverFinishingFarAbove() {
        ClubSeasonOutcome outcome = promoted(MID_TABLE, 1);

        ClubSizeVerdict verdict = RULE.verdictOf(ClubSize.SMALL, ClubSizeTrack.none(), outcome);

        assertThat(verdict.reason()).isEqualTo(ClubSizeChangeReason.UNEXPECTED_PROMOTION);
    }

    @Test
    void descendingForPerformanceWinsOverDescendingForTheLowestSeries() {
        ClubSizeTrack track = new ClubSizeTrack(BELOW_SEASONS - 1, LOWEST_SERIES_SEASONS - 1);
        ClubSeasonOutcome outcome = lowestSeries(MID_TABLE, MID_TABLE + MEDIUM_LARGE_DESCENT);

        ClubSizeVerdict verdict = RULE.verdictOf(ClubSize.LARGE, track, outcome);

        assertThat(verdict.reason()).isEqualTo(ClubSizeChangeReason.FAR_BELOW_EXPECTATIONS);
    }

    @Test
    void theInputsAreRequired() {
        ClubSeasonOutcome outcome = farBelow();

        assertThatNullPointerException().isThrownBy(
                () -> RULE.verdictOf(null, ClubSizeTrack.none(), outcome));
        assertThatNullPointerException().isThrownBy(() -> RULE.verdictOf(ClubSize.SMALL, null, outcome));
        assertThatNullPointerException().isThrownBy(
                () -> RULE.verdictOf(ClubSize.SMALL, ClubSizeTrack.none(), null));
        assertThatNullPointerException().isThrownBy(() -> ClubSizeRule.of(null));
    }
}
