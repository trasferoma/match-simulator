package org.tasktelemetry.matchsimulator.league.economy;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;
import static org.assertj.core.api.Assertions.offset;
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

import java.util.List;

import org.junit.jupiter.api.Test;
import org.tasktelemetry.matchsimulator.league.TestSquads;
import org.tasktelemetry.matchsimulator.league.model.Fixture;
import org.tasktelemetry.matchsimulator.league.model.League;
import org.tasktelemetry.matchsimulator.league.model.LeagueGroup;
import org.tasktelemetry.matchsimulator.league.model.Season;
import org.tasktelemetry.matchsimulator.league.model.TeamTier;

class MatchRevenueRuleTest {

    private static final int FIRST_SERIES_BASE = 330;
    private static final int SECOND_SERIES_BASE = 130;

    @Test
    void theSpecExampleIsLimitedByTheTotalCapToFourHundredSixtyTwo() {
        Season season = charlieWinsFourInARow();
        Fixture fixture = new Fixture(CHARLIE, ALPHA);
        MatchRevenueRule rule = EconomySeasons.revenueRuleWith(RevenueProfiles.defaults());
        RevenueProfile uncapped = RevenueProfiles.neutral()
                .withPosition(15)
                .withStreak(2.5, 10)
                .withRivalry(20, 6, 2, 3)
                .withTotalCap(100)
                .build();
        MatchRevenueRule uncappedRule = EconomySeasons.revenueRuleWith(uncapped);

        int revenue = rule.revenueOf(season, fixture, 5);
        int uncappedRevenue = uncappedRule.revenueOf(season, fixture, 5);
        double multiplier = rule.totalMultiplierOf(season, fixture, 5);

        assertThat(revenue).isEqualTo(462);
        assertThat(uncappedRevenue).isEqualTo(501);
        assertThat(multiplier).isCloseTo(1.40, offset(1e-9));
    }

    @Test
    void everyNeutralFactorLeavesTheBaseOfTheSeriesOfTheHomeClub() {
        Season season = charlieWinsFourInARow();
        MatchRevenueRule rule = EconomySeasons.revenueRuleWith(RevenueProfiles.neutral().build());

        int firstSeries = rule.revenueOf(season, new Fixture(CHARLIE, ALPHA), 5);
        int secondSeries = rule.revenueOf(season, new Fixture(ECHO, FOXTROT), 5);

        assertThat(firstSeries).isEqualTo(FIRST_SERIES_BASE);
        assertThat(secondSeries).isEqualTo(SECOND_SERIES_BASE);
    }

    @Test
    void twoGroupsOfTheSameSeriesShareTheBaseOfTheSeries() {
        LeagueGroup firstGroup = TestSquads.groupOfFour("A", 1, ALPHA, BRAVO, CHARLIE, DELTA);
        LeagueGroup secondGroup = TestSquads.groupOfFour("A", 2, "India", "Juliet", "Kilo", "Lima");
        LeagueGroup lowerGroup = TestSquads.groupOfFour("B", 1, ECHO, FOXTROT, GOLF, HOTEL);
        League league = new League(21L, List.of(firstGroup, secondGroup, lowerGroup), null);
        Season season = SeasonScript.of(league).buildWithEconomy();
        MatchRevenueRule rule = EconomySeasons.revenueRuleWith(RevenueProfiles.neutral().build());

        int inTheFirstGroup = rule.revenueOf(season, new Fixture(ALPHA, BRAVO), 1);
        int inTheSecondGroup = rule.revenueOf(season, new Fixture("India", "Juliet"), 1);
        int inTheLowerSeries = rule.revenueOf(season, new Fixture(ECHO, FOXTROT), 1);

        assertThat(inTheFirstGroup).isEqualTo(FIRST_SERIES_BASE);
        assertThat(inTheSecondGroup).isEqualTo(FIRST_SERIES_BASE);
        assertThat(inTheLowerSeries).isEqualTo(SECOND_SERIES_BASE);
    }

    @Test
    void theSizeOfTheHomeClubMultipliesTheBase() {
        League league = EconomySeasons.twoSeries(null, TeamTier.STRONG, TeamTier.WEAK);
        Season season = SeasonScript.of(league).buildWithEconomy();
        MatchRevenueRule rule = EconomySeasons.revenueRuleWith(RevenueProfiles.neutral().build());

        int large = rule.revenueOf(season, new Fixture(ALPHA, BRAVO), 1);
        int small = rule.revenueOf(season, new Fixture(BRAVO, ALPHA), 1);
        int medium = rule.revenueOf(season, new Fixture(CHARLIE, ALPHA), 1);

        assertThat(large).isEqualTo(627);
        assertThat(small).isEqualTo(165);
        assertThat(medium).isEqualTo(FIRST_SERIES_BASE);
    }

    @Test
    void theTotalCapLimitsOnlyTheMatchFactorsAndNotTheSizeOfTheClub() {
        League league = EconomySeasons.twoSeries(null, TeamTier.STRONG, TeamTier.WEAK);
        Season season = SeasonScript.of(league)
                .round(homeWin(ALPHA, BRAVO))
                .round(homeWin(ALPHA, CHARLIE))
                .round(homeWin(ALPHA, DELTA))
                .round(awayWin(BRAVO, ALPHA))
                .buildWithEconomy();
        MatchRevenueRule rule = EconomySeasons.revenueRuleWith(RevenueProfiles.defaults());

        int revenue = rule.revenueOf(season, new Fixture(ALPHA, CHARLIE), 5);

        assertThat(revenue).isEqualTo(878);
    }

    @Test
    void theStandingsDoNotWeighOnTheFirstRound() {
        League league = EconomySeasons.twoSeries(null);
        Season season = SeasonScript.of(league).buildWithEconomy();
        MatchRevenueRule rule = EconomySeasons.revenueRuleWith(RevenueProfiles.neutral().withPosition(10).build());

        List<Fixture> fixtures = List.of(new Fixture(ALPHA, BRAVO), new Fixture(BRAVO, CHARLIE),
                new Fixture(CHARLIE, DELTA), new Fixture(DELTA, ALPHA));
        for (Fixture fixture : fixtures) {
            int revenue = rule.revenueOf(season, fixture, 1);
            assertThat(revenue).as(fixture.toString()).isEqualTo(FIRST_SERIES_BASE);
        }
    }

    @Test
    void thePositionFactorIsLinearFromTheLeaderToTheLastOfTheGroupBeforeTheMatch() {
        Season season = SeasonScript.of(EconomySeasons.twoSeries(null))
                .round(Score.of(ALPHA, BRAVO, 3, 0), Score.of(CHARLIE, DELTA, 1, 0))
                .buildWithEconomy();
        MatchRevenueRule rule = EconomySeasons.revenueRuleWith(RevenueProfiles.neutral().withPosition(10).build());

        int leader = rule.revenueOf(season, new Fixture(ALPHA, BRAVO), 2);
        int second = rule.revenueOf(season, new Fixture(CHARLIE, DELTA), 2);
        int third = rule.revenueOf(season, new Fixture(DELTA, ALPHA), 2);
        int last = rule.revenueOf(season, new Fixture(BRAVO, CHARLIE), 2);

        assertThat(leader).isEqualTo(363);
        assertThat(second).isEqualTo(352);
        assertThat(third).isEqualTo(341);
        assertThat(last).isEqualTo(FIRST_SERIES_BASE);
    }

    @Test
    void theSameFixtureWithAnotherRoundReadsAnotherPast() {
        Season season = SeasonScript.of(EconomySeasons.twoSeries(null))
                .round(Score.of(ALPHA, BRAVO, 3, 0), Score.of(CHARLIE, DELTA, 1, 0))
                .round(Score.of(ALPHA, CHARLIE, 0, 3))
                .buildWithEconomy();
        MatchRevenueRule rule = EconomySeasons.revenueRuleWith(RevenueProfiles.neutral().withPosition(10).build());
        Fixture fixture = new Fixture(ALPHA, DELTA);

        int afterOneRound = rule.revenueOf(season, fixture, 2);
        int afterTwoRounds = rule.revenueOf(season, fixture, 3);

        assertThat(afterOneRound).isEqualTo(363);
        assertThat(afterTwoRounds).isEqualTo(352);
    }

    @Test
    void theStreakGrowsByTwoAndAHalfPercentPerWinAndCountsOnlyThePreviousRounds() {
        Season season = SeasonScript.of(EconomySeasons.twoSeries(null))
                .round(homeWin(ALPHA, BRAVO))
                .round(homeWin(ALPHA, CHARLIE))
                .round(homeWin(ALPHA, DELTA))
                .buildWithEconomy();
        MatchRevenueRule rule = streakRule();
        Fixture fixture = new Fixture(ALPHA, BRAVO);

        int threeWins = rule.revenueOf(season, fixture, 4);
        int twoWinsBeforeTheMatchThatIsAWin = rule.revenueOf(season, fixture, 3);

        assertThat(threeWins).isEqualTo(355);
        assertThat(twoWinsBeforeTheMatchThatIsAWin).isBetween(346, 347);
    }

    @Test
    void theStreakStopsGrowingAtTenPercentAndCountsAwayWins() {
        Season season = SeasonScript.of(EconomySeasons.twoSeries(null))
                .round(homeWin(ALPHA, BRAVO))
                .round(homeWin(ALPHA, CHARLIE))
                .round(homeWin(ALPHA, DELTA))
                .round(awayWin(BRAVO, ALPHA))
                .round(awayWin(CHARLIE, ALPHA))
                .buildWithEconomy();
        MatchRevenueRule rule = streakRule();
        Fixture fixture = new Fixture(ALPHA, BRAVO);

        int fourWins = rule.revenueOf(season, fixture, 5);
        int fiveWins = rule.revenueOf(season, fixture, 6);

        assertThat(fourWins).isEqualTo(363);
        assertThat(fiveWins).isEqualTo(363);
    }

    @Test
    void aDrawBreaksTheStreakAndTheCountRestartsFromTheLastResults() {
        Season season = SeasonScript.of(EconomySeasons.twoSeries(null))
                .round(homeWin(ALPHA, BRAVO))
                .round(homeWin(ALPHA, CHARLIE))
                .round()
                .round(awayWin(BRAVO, ALPHA))
                .buildWithEconomy();
        MatchRevenueRule rule = streakRule();

        int revenue = rule.revenueOf(season, new Fixture(ALPHA, BRAVO), 5);

        assertThat(revenue).isEqualTo(338);
    }

    @Test
    void aDefeatResetsTheStreak() {
        Season season = SeasonScript.of(EconomySeasons.twoSeries(null))
                .round(homeWin(ALPHA, BRAVO))
                .round(homeWin(ALPHA, CHARLIE))
                .round(awayWin(ALPHA, DELTA))
                .buildWithEconomy();
        MatchRevenueRule rule = streakRule();

        int revenue = rule.revenueOf(season, new Fixture(ALPHA, BRAVO), 4);

        assertThat(revenue).isEqualTo(FIRST_SERIES_BASE);
    }

    @Test
    void theRivalryRaisesTheRevenueOnlyWhenTheRuleSaysSo() {
        Season season = SeasonScript.of(EconomySeasons.twoSeries(null))
                .round(homeWin(ALPHA, BRAVO))
                .round(homeWin(ALPHA, CHARLIE))
                .round(homeWin(ALPHA, DELTA))
                .buildWithEconomy();
        RevenueProfile revenue = RevenueProfiles.neutral().withRivalry(20, 6, 0, 3).build();
        MatchRevenueRule rule = EconomySeasons.revenueRuleWith(revenue);

        int farApart = rule.revenueOf(season, new Fixture(ALPHA, DELTA), 4);
        int closeTogether = rule.revenueOf(season, new Fixture(BRAVO, CHARLIE), 4);

        assertThat(farApart).isEqualTo(FIRST_SERIES_BASE);
        assertThat(closeTogether).isEqualTo(396);
    }

    @Test
    void theSameInputGivesTheSameRevenue() {
        Season season = charlieWinsFourInARow();
        MatchRevenueRule rule = EconomySeasons.revenueRuleWith(RevenueProfiles.defaults());
        Fixture fixture = new Fixture(CHARLIE, ALPHA);

        int first = rule.revenueOf(season, fixture, 5);
        int second = rule.revenueOf(season, fixture, 5);

        assertThat(first).isEqualTo(second);
    }

    @Test
    void theRuleNeedsItsProfileAndItsRivalryRule() {
        EconomyProfile profile = EconomyProfile.defaults();
        ClubFinanceProfile clubs = profile.clubs();
        RevenueProfile revenue = profile.revenue();
        RivalryRule rivalryRule = RivalryRule.of(revenue, EconomySeasons.PROMOTED_PER_BOUNDARY);

        assertThatNullPointerException().isThrownBy(() -> MatchRevenueRule.of(null, revenue, rivalryRule));
        assertThatNullPointerException().isThrownBy(() -> MatchRevenueRule.of(clubs, null, rivalryRule));
        assertThatNullPointerException().isThrownBy(() -> MatchRevenueRule.of(clubs, revenue, null));
    }

    private Season charlieWinsFourInARow() {
        return SeasonScript.of(EconomySeasons.twoSeries(null))
                .round(homeWin(CHARLIE, DELTA))
                .round(awayWin(ALPHA, CHARLIE))
                .round(awayWin(BRAVO, CHARLIE))
                .round(awayWin(DELTA, CHARLIE))
                .buildWithEconomy();
    }

    private MatchRevenueRule streakRule() {
        RevenueProfile revenue = RevenueProfiles.neutral().withStreak(2.5, 10).build();
        return EconomySeasons.revenueRuleWith(revenue);
    }
}
