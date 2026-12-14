package org.tasktelemetry.matchsimulator.league.economy;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalStateException;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;
import static org.tasktelemetry.matchsimulator.league.economy.EconomySeasons.ALPHA;
import static org.tasktelemetry.matchsimulator.league.economy.EconomySeasons.BRAVO;
import static org.tasktelemetry.matchsimulator.league.economy.EconomySeasons.CHARLIE;
import static org.tasktelemetry.matchsimulator.league.economy.EconomySeasons.PROMOTED_PER_BOUNDARY;
import static org.tasktelemetry.matchsimulator.league.economy.Score.homeWin;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.tasktelemetry.matchsimulator.league.model.Fixture;
import org.tasktelemetry.matchsimulator.league.model.League;
import org.tasktelemetry.matchsimulator.league.model.LeagueGroup;
import org.tasktelemetry.matchsimulator.league.model.MatchResult;
import org.tasktelemetry.matchsimulator.league.model.Season;

class EconomyUpdaterTest {

    private static final EconomyProfile PROFILE = EconomyProfile.defaults();

    private final EconomyUpdater updater = EconomyUpdater.of(PROFILE, PROMOTED_PER_BOUNDARY);
    private final MatchRevenueRule revenueRule = EconomySeasons.revenueRuleOf(PROFILE);

    @Test
    void everyHomeClubEarnsItsRevenueOnceAndNobodyElseEarns() {
        Season season = seasonAfterTheFirstRound();
        LeagueEconomy before = season.economy();

        LeagueEconomy after = updater.afterRound(season);

        List<Fixture> fixtures = fixturesOfRound(season.league(), 1);
        for (Fixture fixture : fixtures) {
            int revenue = revenueRule.revenueOf(season, fixture, 1);
            int homeBefore = before.account(fixture.home()).balanceThousands();
            int homeAfter = after.account(fixture.home()).balanceThousands();
            int awayBefore = before.account(fixture.away()).balanceThousands();
            int awayAfter = after.account(fixture.away()).balanceThousands();
            assertThat(homeAfter - homeBefore).as(fixture.home()).isEqualTo(revenue);
            assertThat(awayAfter).as(fixture.away()).isEqualTo(awayBefore);
        }
    }

    @Test
    void theUserRegistryGetsTheRevenueWithTheOpponentAndTheTotalMultiplier() {
        Season season = seasonAfterTheFirstRound();
        ClubAccount before = season.economy().account(ALPHA);
        Fixture userFixture = new Fixture(ALPHA, BRAVO);
        int revenue = revenueRule.revenueOf(season, userFixture, 1);
        double multiplier = revenueRule.totalMultiplierOf(season, userFixture, 1);
        String multiplierHundredths = String.valueOf(Math.round(multiplier * 100));

        ClubAccount after = updater.afterRound(season).account(ALPHA);

        FinancialMovement last = after.movements().getLast();
        assertThat(after.movements()).hasSize(before.movements().size() + 1);
        assertThat(last.cause()).isEqualTo(MovementCause.MATCH_REVENUE);
        assertThat(last.amountThousands()).isEqualTo(revenue);
        assertThat(last.balanceAfterThousands()).isEqualTo(before.balanceThousands() + revenue);
        assertThat(after.balanceThousands()).isEqualTo(last.balanceAfterThousands());
        assertThat(last.closedRounds()).isEqualTo(1);
        assertThat(last.arguments()).containsExactly(BRAVO, multiplierHundredths);
    }

    @Test
    void theClubsOfTheComputerKeepNoRegistry() {
        Season season = seasonAfterTheFirstRound();

        LeagueEconomy after = updater.afterRound(season);

        after.accounts().forEach((team, account) -> {
            if (!team.equals(ALPHA)) {
                assertThat(account.movements()).as(team).isEmpty();
            }
        });
        assertThat(after.account(CHARLIE).balanceThousands())
                .isGreaterThan(season.economy().account(CHARLIE).balanceThousands());
    }

    @Test
    void theRegistryOfTheUserChainsTheBalancesOverTwoRounds() {
        Season season = seasonAfterTheFirstRound();
        League league = season.league();
        season.recordEconomy(updater.afterRound(season));
        season.closeRound(SeasonScript.resultsOfRound(league, 2));

        LeagueEconomy after = updater.afterRound(season);

        List<FinancialMovement> movements = after.account(ALPHA).movements();
        List<FinancialMovement> revenues = movements.stream()
                .filter(movement -> movement.cause() == MovementCause.MATCH_REVENUE)
                .toList();
        assertThat(revenues).extracting(FinancialMovement::closedRounds).containsExactly(1, 2);
        FinancialMovement first = revenues.get(0);
        FinancialMovement second = revenues.get(1);
        assertThat(second.balanceAfterThousands()).isEqualTo(first.balanceAfterThousands() + second.amountThousands());
    }

    @Test
    void theClubsThatEarnAreTheHomeClubsOfTheLastClosedRound() {
        Season season = seasonAfterTheFirstRound();
        League league = season.league();
        season.recordEconomy(updater.afterRound(season));
        season.closeRound(SeasonScript.resultsOfRound(league, 2));
        LeagueEconomy before = season.economy();

        LeagueEconomy after = updater.afterRound(season);

        for (Fixture fixture : fixturesOfRound(league, 2)) {
            int revenue = revenueRule.revenueOf(season, fixture, 2);
            int homeGain = after.account(fixture.home()).balanceThousands()
                    - before.account(fixture.home()).balanceThousands();
            int awayGain = after.account(fixture.away()).balanceThousands()
                    - before.account(fixture.away()).balanceThousands();
            assertThat(homeGain).as(fixture.home()).isEqualTo(revenue);
            assertThat(awayGain).as(fixture.away()).isZero();
        }
    }

    @Test
    void withoutAnOpenEconomyTheResultIsNoEconomyAndNoError() {
        Season season = SeasonScript.of(EconomySeasons.twoSeries(ALPHA)).round().build();

        LeagueEconomy after = updater.afterRound(season);

        assertThat(after).isEqualTo(LeagueEconomy.none());
        assertThat(after.isOpen()).isFalse();
    }

    @Test
    void withoutAClosedRoundTheUpdateIsRefused() {
        Season season = SeasonScript.of(EconomySeasons.twoSeries(ALPHA)).buildWithEconomy();

        assertThatIllegalStateException().isThrownBy(() -> updater.afterRound(season))
                .withMessageContaining("closed round");
    }

    @Test
    void theSeasonIsNotModified() {
        Season season = seasonAfterTheFirstRound();
        LeagueEconomy before = season.economy();

        updater.afterRound(season);

        assertThat(season.economy()).isEqualTo(before);
        assertThat(season.closedRoundCount()).isEqualTo(1);
    }

    @Test
    void theSameInputGivesTheSameEconomy() {
        Season season = seasonAfterTheFirstRound();

        LeagueEconomy first = updater.afterRound(season);
        LeagueEconomy second = updater.afterRound(season);

        assertThat(first).isEqualTo(second);
    }

    @Test
    void theUpdaterNeedsItsProfileAndTheSeason() {
        assertThatNullPointerException().isThrownBy(() -> EconomyUpdater.of(null, PROMOTED_PER_BOUNDARY));
        assertThatNullPointerException().isThrownBy(() -> updater.afterRound(null));
    }

    private Season seasonAfterTheFirstRound() {
        return SeasonScript.of(EconomySeasons.twoSeries(ALPHA))
                .round(homeWin(ALPHA, BRAVO), homeWin(CHARLIE, EconomySeasons.DELTA))
                .buildWithEconomy();
    }

    private List<Fixture> fixturesOfRound(League league, int round) {
        return league.groups().stream()
                .map(LeagueGroup::calendar)
                .flatMap(calendar -> calendar.fixturesOf(round).stream())
                .toList();
    }
}
