package org.tasktelemetry.matchsimulator.league.transition;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.tasktelemetry.matchsimulator.league.economy.ClubAccount;
import org.tasktelemetry.matchsimulator.league.economy.LeagueEconomy;
import org.tasktelemetry.matchsimulator.league.generation.LeagueFactory;
import org.tasktelemetry.matchsimulator.league.management.ExpectedPositionRanker;
import org.tasktelemetry.matchsimulator.league.management.ExpectedPositions;
import org.tasktelemetry.matchsimulator.league.market.MarketProfile;
import org.tasktelemetry.matchsimulator.league.market.TransferMarket;
import org.tasktelemetry.matchsimulator.league.model.League;
import org.tasktelemetry.matchsimulator.league.model.LeagueGroup;
import org.tasktelemetry.matchsimulator.league.model.Season;

class FirstSeasonStarterTest {

    private static final long LEAGUE_SEED = 31L;

    private final FirstSeasonStarter starter = FirstSeasonStarter.standard();

    @Test
    void theFirstSeasonStartsWithTheEconomyOpenAndTheNumberOne() {
        League league = leagueWithUserTeam();

        Season season = starter.start(league);

        LeagueEconomy economy = season.economy();
        assertThat(season.seasonNumber()).isEqualTo(1);
        assertThat(economy.isOpen()).isTrue();
        assertThat(economy.accounts()).hasSize(teamCountOf(league));
        assertThat(economy.account(league.userTeamName()).movements()).hasSize(2);
    }

    @Test
    void theFirstSeasonStartsWithTheMarketOpenAndThePlayerIdCounterAdvanced() {
        League league = leagueWithUserTeam();
        int openingFreeAgents = MarketProfile.defaults().size().openingFreeAgentsPerSeries();
        int expectedFreeAgents = seriesCountOf(league) * openingFreeAgents;

        Season season = starter.start(league);

        TransferMarket market = season.market();
        assertThat(market.isOpen()).isTrue();
        assertThat(market.freeAgents()).hasSize(expectedFreeAgents);
        assertThat(market.listings()).isEmpty();
        assertThat(season.league().nextPlayerId()).isEqualTo(league.nextPlayerId() + expectedFreeAgents);
    }

    @Test
    void theStarterWithoutMarketGivesTheEconomyAndNoMarket() {
        League league = leagueWithUserTeam();
        Season withMarket = starter.start(league);

        Season withoutMarket = FirstSeasonStarter.standardWithoutMarket().start(league);

        assertThat(withoutMarket.market().isOpen()).isFalse();
        assertThat(withoutMarket.economy().isOpen()).isTrue();
        assertThat(withoutMarket.economy()).isEqualTo(withMarket.economy());
        assertThat(withoutMarket.league()).isSameAs(league);
    }

    @ParameterizedTest
    @ValueSource(booleans = {true, false})
    void theFirstSeasonStartsWithTheExpectedPositionsOfTheLeagueItStartsWith(boolean withMarket) {
        League league = leagueWithUserTeam();
        FirstSeasonStarter chosen = withMarket ? starter : FirstSeasonStarter.standardWithoutMarket();

        Season season = chosen.start(league);

        ExpectedPositions expected = ExpectedPositionRanker.standard().expectedPositionsOf(season.league());
        assertThat(season.expectedPositions().positionByTeam()).hasSize(teamCountOf(league));
        assertThat(season.expectedPositions()).isEqualTo(expected);
    }

    @Test
    void aLeagueWithoutUserTeamOpensTheEconomyWithoutAnyLog() {
        League league = LeagueFactory.standard().generated(LEAGUE_SEED);

        Season season = starter.start(league);

        LeagueEconomy economy = season.economy();
        assertThat(economy.isOpen()).isTrue();
        for (ClubAccount account : economy.accounts().values()) {
            assertThat(account.movements()).isEmpty();
        }
    }

    @Test
    void theSameLeagueGivesTheSameEconomy() {
        League league = leagueWithUserTeam();

        Season first = starter.start(league);
        Season again = starter.start(league);

        assertThat(again.economy()).isEqualTo(first.economy());
    }

    @Test
    void theSeasonStartedWithoutTheStarterHasNoEconomy() {
        League league = leagueWithUserTeam();

        Season season = Season.started(league);

        assertThat(season.economy().isOpen()).isFalse();
    }

    @Test
    void aMissingLeagueIsRefused() {
        assertThatNullPointerException().isThrownBy(() -> starter.start(null));
        assertThatNullPointerException().isThrownBy(() -> new FirstSeasonStarter(null));
        assertThatNullPointerException().isThrownBy(() -> new FirstSeasonStarter(null, null));
    }

    private League leagueWithUserTeam() {
        League league = LeagueFactory.standard().generated(LEAGUE_SEED);
        String firstTeam = league.groups().get(0).teams().get(0).name();
        return league.withUserTeam(firstTeam);
    }

    private int seriesCountOf(League league) {
        return (int) league.groups().stream()
                .map(LeagueGroup::division)
                .distinct()
                .count();
    }

    private int teamCountOf(League league) {
        return league.groups().stream()
                .mapToInt(group -> group.teams().size())
                .sum();
    }
}
