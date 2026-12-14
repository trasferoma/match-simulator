package org.tasktelemetry.matchsimulator.league.economy;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;
import static org.tasktelemetry.matchsimulator.league.economy.EconomySeasons.ALPHA;
import static org.tasktelemetry.matchsimulator.league.economy.EconomySeasons.BRAVO;
import static org.tasktelemetry.matchsimulator.league.economy.EconomySeasons.CHARLIE;
import static org.tasktelemetry.matchsimulator.league.economy.EconomySeasons.DELTA;
import static org.tasktelemetry.matchsimulator.league.economy.EconomySeasons.ECHO;
import static org.tasktelemetry.matchsimulator.league.economy.EconomySeasons.FOXTROT;
import static org.tasktelemetry.matchsimulator.league.economy.EconomySeasons.GOLF;
import static org.tasktelemetry.matchsimulator.league.economy.EconomySeasons.HOTEL;
import static org.tasktelemetry.matchsimulator.league.economy.Score.awayWin;
import static org.tasktelemetry.matchsimulator.league.economy.Score.homeWin;

import org.junit.jupiter.api.Test;
import org.tasktelemetry.matchsimulator.league.model.Fixture;
import org.tasktelemetry.matchsimulator.league.model.League;
import org.tasktelemetry.matchsimulator.league.model.Season;

class RivalryRuleTest {

    private static final int ONE_PROMOTED = 1;
    private static final int THIRD_ROUND = 3;

    @Test
    void twoTeamsThreePointsApartBeforeTheMatchAreRivalsEvenIfTheMatchWidensTheGap() {
        Season season = SeasonScript.of(EconomySeasons.twoSeries(null))
                .round(homeWin(ALPHA, BRAVO), homeWin(CHARLIE, DELTA))
                .round()
                .round(Score.of(ALPHA, DELTA, 5, 0))
                .build();
        RivalryRule rule = RivalryRule.of(pointsOnly(3), ONE_PROMOTED);

        boolean isRivalry = rule.isRivalry(season, new Fixture(ALPHA, DELTA), THIRD_ROUND);

        assertThat(isRivalry).isTrue();
    }

    @Test
    void twoTeamsFourPointsApartBeforeTheMatchAreNotRivalsEvenIfTheMatchNarrowsTheGap() {
        Season season = SeasonScript.of(EconomySeasons.twoSeries(null))
                .round(homeWin(ALPHA, BRAVO), homeWin(CHARLIE, DELTA))
                .round(awayWin(DELTA, BRAVO))
                .round(awayWin(ALPHA, DELTA))
                .build();
        RivalryRule rule = RivalryRule.of(pointsOnly(3), ONE_PROMOTED);

        boolean isRivalry = rule.isRivalry(season, new Fixture(ALPHA, DELTA), THIRD_ROUND);

        assertThat(isRivalry).isFalse();
    }

    @Test
    void twoTeamsInTheSamePromotionZoneAreRivalsOnlyInASeriesThatHasPromotion() {
        Season season = seasonWithTheSameTableInBothSeries();
        RivalryRule rule = RivalryRule.of(zonesOnly(1), ONE_PROMOTED);

        boolean secondSeries = rule.isRivalry(season, new Fixture(ECHO, HOTEL), THIRD_ROUND);
        boolean firstSeries = rule.isRivalry(season, new Fixture(ALPHA, DELTA), THIRD_ROUND);

        assertThat(secondSeries).isTrue();
        assertThat(firstSeries).isFalse();
    }

    @Test
    void twoTeamsInTheSameRelegationZoneAreRivalsOnlyInASeriesThatHasRelegation() {
        Season season = seasonWithTheSameTableInBothSeries();
        RivalryRule rule = RivalryRule.of(zonesOnly(1), ONE_PROMOTED);

        boolean firstSeries = rule.isRivalry(season, new Fixture(CHARLIE, BRAVO), THIRD_ROUND);
        boolean secondSeries = rule.isRivalry(season, new Fixture(GOLF, FOXTROT), THIRD_ROUND);

        assertThat(firstSeries).isTrue();
        assertThat(secondSeries).isFalse();
    }

    @Test
    void oneTeamInEachZoneAreNotRivals() {
        Season season = seasonWithTheSameTableInBothSeries();
        RivalryRule rule = RivalryRule.of(zonesOnly(1), ONE_PROMOTED);

        boolean secondSeries = rule.isRivalry(season, new Fixture(ECHO, GOLF), THIRD_ROUND);
        boolean firstSeries = rule.isRivalry(season, new Fixture(ALPHA, CHARLIE), THIRD_ROUND);

        assertThat(secondSeries).isFalse();
        assertThat(firstSeries).isFalse();
    }

    @Test
    void theZoneIsThePromotedPositionsPlusTheExtraOnes() {
        Season season = seasonWithTheSameTableInBothSeries();
        RivalryRule withoutExtra = RivalryRule.of(zonesOnly(0), ONE_PROMOTED);
        RivalryRule withOneExtra = RivalryRule.of(zonesOnly(1), ONE_PROMOTED);
        Fixture secondAndThird = new Fixture(ECHO, HOTEL);

        boolean narrowZone = withoutExtra.isRivalry(season, secondAndThird, THIRD_ROUND);
        boolean wideZone = withOneExtra.isRivalry(season, secondAndThird, THIRD_ROUND);

        assertThat(narrowZone).isFalse();
        assertThat(wideZone).isTrue();
    }

    @Test
    void onlyTheLastRoundsOfTheSeasonCanBeARivalry() {
        Season season = SeasonScript.of(EconomySeasons.twoSeries(null))
                .round()
                .round()
                .round()
                .round()
                .build();
        RivalryRule rule = RivalryRule.of(RevenueProfiles.neutral().withRivalry(20, 2, 0, 0).build(), ONE_PROMOTED);
        Fixture fixture = new Fixture(ALPHA, BRAVO);

        boolean beforeTheWindow = rule.isRivalry(season, fixture, 4);
        boolean firstRoundOfTheWindow = rule.isRivalry(season, fixture, 5);

        assertThat(beforeTheWindow).isFalse();
        assertThat(firstRoundOfTheWindow).isTrue();
    }

    @Test
    void theRuleNeedsAProfileAndAPositivePromotedCount() {
        RevenueProfile revenue = RevenueProfiles.defaults();

        assertThatNullPointerException().isThrownBy(() -> RivalryRule.of(null, ONE_PROMOTED));
        assertThatIllegalArgumentException().isThrownBy(() -> RivalryRule.of(revenue, 0));
    }

    private Season seasonWithTheSameTableInBothSeries() {
        League league = EconomySeasons.twoSeries(null);
        return SeasonScript.of(league)
                .round(homeWin(ALPHA, BRAVO), homeWin(ECHO, FOXTROT))
                .round(homeWin(ALPHA, CHARLIE), homeWin(DELTA, BRAVO), homeWin(ECHO, GOLF), homeWin(HOTEL, FOXTROT))
                .build();
    }

    private RevenueProfile pointsOnly(int pointsGap) {
        return RevenueProfiles.neutral().withRivalry(20, 6, 0, pointsGap).build();
    }

    private RevenueProfile zonesOnly(int extraZonePositions) {
        return RevenueProfiles.neutral().withRivalry(20, 6, extraZonePositions, 0).build();
    }
}
