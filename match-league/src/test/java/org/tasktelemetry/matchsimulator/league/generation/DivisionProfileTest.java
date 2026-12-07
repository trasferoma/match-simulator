package org.tasktelemetry.matchsimulator.league.generation;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

import java.util.List;
import java.util.stream.IntStream;

import org.junit.jupiter.api.Test;
import org.tasktelemetry.matchsimulator.league.model.TeamTier;

class DivisionProfileTest {

    private static final AgeProfile AGE_PROFILE = AgeProfile.defaults();

    @Test
    void aBandWithOneTeamTakesTheMeanOfTheExtremesRoundedUp() {
        TierBand evenSum = new TierBand(TeamTier.MEDIUM, 1, 60, 66);
        TierBand oddSum = new TierBand(TeamTier.MEDIUM, 1, 60, 65);

        assertThat(evenSum.strengthOf(0)).isEqualTo(63);
        assertThat(oddSum.strengthOf(0)).isEqualTo(63);
    }

    @Test
    void aBandWithTwoTeamsTakesTheExtremes() {
        TierBand band = new TierBand(TeamTier.WEAK, 2, 52, 59);

        assertThat(band.strengthOf(0)).isEqualTo(52);
        assertThat(band.strengthOf(1)).isEqualTo(59);
    }

    @Test
    void theStrengthsOfABandRiseFromTheWeakestToTheStrongestExtreme() {
        TierBand band = new TierBand(TeamTier.STRONG, 7, 60, 75);

        List<Integer> strengths = IntStream.range(0, band.count())
                .boxed()
                .map(band::strengthOf)
                .toList();

        assertThat(strengths).isSorted();
        assertThat(strengths.get(0)).isEqualTo(60);
        assertThat(strengths.get(strengths.size() - 1)).isEqualTo(75);
    }

    @Test
    void aBandNeedsAtLeastOneTeamAndOrderedExtremes() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> new TierBand(TeamTier.WEAK, 0, 50, 60))
                .withMessageContaining("WEAK");
        assertThatIllegalArgumentException()
                .isThrownBy(() -> new TierBand(TeamTier.WEAK, 3, 61, 60))
                .withMessageContaining("61");
    }

    @Test
    void aLowerDivisionKeepsTheGroupCountAndTheBandsOfTheReferenceAndAddsTheShift() {
        DivisionProfile reference = referenceDivision();

        DivisionProfile lower = DivisionProfile.lowerThan(reference, "B", -7);

        assertThat(lower.code()).isEqualTo("B");
        assertThat(lower.groupCount()).isEqualTo(reference.groupCount());
        assertThat(lower.bands()).isEqualTo(reference.bands());
        assertThat(lower.levelShift()).isEqualTo(-7);
        for (TierBand band : reference.bands()) {
            for (int index = 0; index < band.count(); index++) {
                assertThat(lower.strengthOf(band, index)).isEqualTo(reference.strengthOf(band, index) - 7);
            }
        }
    }

    @Test
    void aLowerDivisionNeedsAShiftOtherThanZero() {
        DivisionProfile reference = referenceDivision();

        assertThatIllegalArgumentException()
                .isThrownBy(() -> DivisionProfile.lowerThan(reference, "B", 0))
                .withMessageContaining("B");
    }

    @Test
    void aDivisionNeedsAnEvenNumberOfTeamsPerGroup() {
        TierBand odd = new TierBand(TeamTier.MEDIUM, 3, 60, 70);

        assertThatIllegalArgumentException()
                .isThrownBy(() -> new DivisionProfile("X", 1, List.of(odd), 0))
                .withMessageContaining("even");
    }

    @Test
    void aDivisionNeedsAtLeastOneGroupAndOneBand() {
        TierBand band = new TierBand(TeamTier.MEDIUM, 2, 60, 70);

        assertThatIllegalArgumentException().isThrownBy(() -> new DivisionProfile("X", 0, List.of(band), 0));
        assertThatIllegalArgumentException().isThrownBy(() -> new DivisionProfile("X", 1, List.of(), 0));
    }

    @Test
    void theDefaultsDeriveTheLowerDivisionsFromTheBandsOfTheFirst() {
        List<DivisionProfile> divisions = LeagueProfile.defaults().divisions();
        DivisionProfile first = divisions.get(0);

        for (DivisionProfile lower : divisions.subList(1, divisions.size())) {
            assertThat(lower.bands()).isEqualTo(first.bands());
            assertThat(lower.groupCount()).isEqualTo(first.groupCount());
            assertThat(lower.levelShift()).isNotZero();
            assertThat(lower.strengthOf(first.bands().get(0), 0))
                    .isEqualTo(first.strengthOf(first.bands().get(0), 0) + lower.levelShift());
        }
    }

    @Test
    void theDefaultsHavePositiveCountsAndStrengthsRisingFromWeakToStrongBands() {
        DivisionProfile first = LeagueProfile.defaults().divisions().get(0);
        TierBand strong = bandOf(first, TeamTier.STRONG);
        TierBand medium = bandOf(first, TeamTier.MEDIUM);
        TierBand weak = bandOf(first, TeamTier.WEAK);

        assertThat(first.bands()).allMatch(band -> band.count() > 0);
        assertThat(weak.strongestStrength()).isLessThanOrEqualTo(medium.weakestStrength());
        assertThat(medium.strongestStrength()).isLessThanOrEqualTo(strong.weakestStrength());
    }

    @Test
    void aProfileRejectsAStrengthOutOfTheScaleNamingDivisionBandAndValue() {
        TierBand tooStrong = new TierBand(TeamTier.STRONG, 2, 75, 81);
        DivisionProfile division = new DivisionProfile("A", 1, List.of(tooStrong), 0);

        assertThatIllegalArgumentException()
                .isThrownBy(() -> new LeagueProfile(List.of(division), 3, 40, 70, AGE_PROFILE))
                .withMessageContaining("division A")
                .withMessageContaining("STRONG")
                .withMessageContaining("strength 81");
    }

    @Test
    void aProfileRejectsAShiftThatPushesTheStrengthBelowTheScale() {
        DivisionProfile first = referenceDivision();
        DivisionProfile tooLow = DivisionProfile.lowerThan(first, "B", -60);

        assertThatIllegalArgumentException()
                .isThrownBy(() -> new LeagueProfile(List.of(first, tooLow), 3, 40, 70, AGE_PROFILE))
                .withMessageContaining("division B");
    }

    @Test
    void aProfileRejectsAZeroShiftOnTheSecondDivision() {
        DivisionProfile first = referenceDivision();
        DivisionProfile unshifted = new DivisionProfile("B", 1, first.bands(), 0);

        assertThatIllegalArgumentException()
                .isThrownBy(() -> new LeagueProfile(List.of(first, unshifted), 3, 40, 70, AGE_PROFILE))
                .withMessageContaining("division B");
    }

    @Test
    void aProfileRejectsAnInvalidCoachReadingRange() {
        DivisionProfile first = referenceDivision();
        List<DivisionProfile> divisions = List.of(first);

        assertThatIllegalArgumentException().isThrownBy(() -> new LeagueProfile(divisions, 3, 70, 40, AGE_PROFILE));
        assertThatIllegalArgumentException().isThrownBy(() -> new LeagueProfile(divisions, 3, 0, 40, AGE_PROFILE));
        assertThatIllegalArgumentException().isThrownBy(() -> new LeagueProfile(divisions, 3, 40, 101, AGE_PROFILE));
    }

    @Test
    void aProfileRejectsDivisionsWithDifferentTeamCountsPerGroup() {
        DivisionProfile first = referenceDivision();
        TierBand smaller = new TierBand(TeamTier.MEDIUM, 2, 60, 70);
        DivisionProfile other = new DivisionProfile("B", 1, List.of(smaller), -5);

        assertThatIllegalArgumentException()
                .isThrownBy(() -> new LeagueProfile(List.of(first, other), 3, 40, 70, AGE_PROFILE))
                .withMessageContaining("division B");
    }

    private DivisionProfile referenceDivision() {
        TierBand strong = new TierBand(TeamTier.STRONG, 2, 70, 76);
        TierBand medium = new TierBand(TeamTier.MEDIUM, 3, 62, 68);
        TierBand weak = new TierBand(TeamTier.WEAK, 1, 55, 59);
        return new DivisionProfile("A", 1, List.of(strong, medium, weak), 0);
    }

    private TierBand bandOf(DivisionProfile division, TeamTier tier) {
        return division.bands().stream()
                .filter(band -> band.tier() == tier)
                .findFirst()
                .orElseThrow();
    }
}
