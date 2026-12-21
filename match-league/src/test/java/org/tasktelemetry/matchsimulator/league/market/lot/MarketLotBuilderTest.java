package org.tasktelemetry.matchsimulator.league.market.lot;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.IntStream;

import org.junit.jupiter.api.Test;
import org.tasktelemetry.matchsimulator.dugout.StarScale;
import org.tasktelemetry.matchsimulator.engine.team.Player;
import org.tasktelemetry.matchsimulator.engine.team.Role;
import org.tasktelemetry.matchsimulator.league.economy.EconomyProfile;
import org.tasktelemetry.matchsimulator.league.economy.InitialContractGenerator;
import org.tasktelemetry.matchsimulator.league.economy.PlayerValuer;
import org.tasktelemetry.matchsimulator.league.economy.PreferredTermRule;
import org.tasktelemetry.matchsimulator.league.generation.LeagueFactory;
import org.tasktelemetry.matchsimulator.league.generation.LeagueProfile;
import org.tasktelemetry.matchsimulator.league.market.FreeAgent;
import org.tasktelemetry.matchsimulator.league.market.MarketPlayerGenerator;
import org.tasktelemetry.matchsimulator.league.market.MarketProfile;
import org.tasktelemetry.matchsimulator.league.market.MarketSizeProfile;
import org.tasktelemetry.matchsimulator.league.model.League;
import org.tasktelemetry.matchsimulator.league.model.LeagueGroup;
import org.tasktelemetry.matchsimulator.league.model.LeagueTeam;
import org.tasktelemetry.matchsimulator.league.model.PlayerId;
import org.tasktelemetry.matchsimulator.league.model.Season;
import org.tasktelemetry.matchsimulator.league.presentation.StarScaleDeriver;
import org.tasktelemetry.matchsimulator.league.simulation.LeagueSimulator;
import org.tasktelemetry.matchsimulator.league.transition.FirstSeasonStarter;

class MarketLotBuilderTest {

    private static final long LEAGUE_SEED = 31L;
    private static final int SERIES_COUNT = 3;
    private static final int FIRST_LOT_ROUND = 6;
    private static final int SECOND_LOT_ROUND = 12;
    private static final int PLAYERS_PER_SERIES = 5;
    private static final int TALENTS_PER_SERIES = 1;

    private final MarketSizeProfile size = MarketProfile.defaults().size();
    private final MarketLotProfile lotProfile = new MarketLotProfile(FIRST_LOT_ROUND, PLAYERS_PER_SERIES);
    private final MarketLotBuilder builder = MarketLotBuilder.of(MarketLotSchedule.of(lotProfile), playerGenerator());

    @Test
    void theFirstLotBringsTheProfilePlayersForEverySeriesWithConsecutiveIdsFromTheCounter() {
        Season season = seasonAfter(FIRST_LOT_ROUND);
        int firstId = season.league().nextPlayerId();
        int sizeBefore = season.market().freeAgents().size();
        Set<String> namesBefore = namesOfRostersAndMarket(season);

        builder.afterRound(season);

        int lotSize = SERIES_COUNT * PLAYERS_PER_SERIES;
        assertThat(season.market().freeAgents()).hasSize(sizeBefore + lotSize);
        assertThat(season.league().nextPlayerId()).isEqualTo(firstId + lotSize);
        List<FreeAgent> lot = lotFrom(season, firstId, lotSize);
        assertThat(lot).allSatisfy(freeAgent -> assertThat(freeAgent.unsoldSeasons()).isZero());
        assertThat(lot).extracting(freeAgent -> freeAgent.player().name())
                .doesNotContainAnyElementsOf(namesBefore)
                .doesNotHaveDuplicates();
        for (int series = 0; series < SERIES_COUNT; series++) {
            List<FreeAgent> ofTheSeries = lot.subList(series * PLAYERS_PER_SERIES, (series + 1) * PLAYERS_PER_SERIES);
            assertThat(talentsOf(ofTheSeries)).isEqualTo(TALENTS_PER_SERIES);
        }
    }

    @Test
    void theSecondLotContinuesTheCycleOfTheRolesFromTheFifthPlace() {
        Season season = seasonAfter(SECOND_LOT_ROUND);
        int firstId = season.league().nextPlayerId();

        builder.afterRound(season);

        List<FreeAgent> lot = lotFrom(season, firstId, SERIES_COUNT * PLAYERS_PER_SERIES);
        List<FreeAgent> firstSeries = lot.subList(0, PLAYERS_PER_SERIES);
        List<Role> roles = firstSeries.stream()
                .map(freeAgent -> freeAgent.player().role())
                .toList();
        assertThat(roles).containsExactly(Role.FORWARD, Role.DEFENDER, Role.MIDFIELDER, Role.FORWARD, Role.DEFENDER);
    }

    private List<FreeAgent> lotFrom(Season season, int firstId, int count) {
        return IntStream.range(firstId, firstId + count)
                .mapToObj(PlayerId::of)
                .map(id -> season.market().freeAgentOf(id).orElseThrow())
                .toList();
    }

    private long talentsOf(List<FreeAgent> freeAgents) {
        return freeAgents.stream()
                .filter(freeAgent -> freeAgent.player().traits().growth() >= size.talentMinimumGrowth())
                .count();
    }

    private Set<String> namesOfRostersAndMarket(Season season) {
        Set<String> names = new HashSet<>();
        for (LeagueGroup group : season.league().groups()) {
            for (LeagueTeam team : group.teams()) {
                for (Player player : team.squad().players()) {
                    names.add(player.name());
                }
            }
        }
        for (FreeAgent freeAgent : season.market().freeAgents()) {
            names.add(freeAgent.player().name());
        }
        return names;
    }

    private Season seasonAfter(int closedRounds) {
        League league = LeagueFactory.standard().generated(LEAGUE_SEED);
        Season season = FirstSeasonStarter.standard().start(league);
        LeagueSimulator simulatorWithoutLots = simulatorWithoutLots();
        for (int round = 1; round <= closedRounds; round++) {
            simulatorWithoutLots.simulateRound(season);
        }
        return season;
    }

    private static LeagueSimulator simulatorWithoutLots() {
        MarketProfile defaults = MarketProfile.defaults();
        MarketLotProfile noLots = new MarketLotProfile(FIRST_LOT_ROUND, 0);
        MarketProfile withoutLots = new MarketProfile(defaults.price(), defaults.size(), defaults.computer(),
                defaults.roster(), noLots);
        return LeagueSimulator.standard(withoutLots);
    }

    private static MarketPlayerGenerator playerGenerator() {
        EconomyProfile economyProfile = EconomyProfile.defaults();
        StarScale scale = StarScaleDeriver.standard().derive(LeagueProfile.defaults());
        PlayerValuer valuer = PlayerValuer.of(economyProfile.value(), scale);
        PreferredTermRule termRule = PreferredTermRule.of(economyProfile.term(), valuer);
        InitialContractGenerator contractGenerator = InitialContractGenerator.of(economyProfile, valuer, termRule);
        return MarketPlayerGenerator.of(MarketProfile.defaults().size(), LeagueProfile.defaults(), contractGenerator);
    }
}
