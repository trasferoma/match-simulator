package org.tasktelemetry.matchsimulator.league.market;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import org.junit.jupiter.api.Test;
import org.tasktelemetry.matchsimulator.dugout.StarScale;
import org.tasktelemetry.matchsimulator.engine.team.Player;
import org.tasktelemetry.matchsimulator.league.economy.EconomyProfile;
import org.tasktelemetry.matchsimulator.league.economy.InitialContractGenerator;
import org.tasktelemetry.matchsimulator.league.economy.PlayerValuer;
import org.tasktelemetry.matchsimulator.league.economy.PreferredTermRule;
import org.tasktelemetry.matchsimulator.league.generation.LeagueFactory;
import org.tasktelemetry.matchsimulator.league.generation.LeagueProfile;
import org.tasktelemetry.matchsimulator.league.market.FirstMarketBuilder.FirstMarket;
import org.tasktelemetry.matchsimulator.league.model.League;
import org.tasktelemetry.matchsimulator.league.model.LeagueGroup;
import org.tasktelemetry.matchsimulator.league.model.LeagueTeam;
import org.tasktelemetry.matchsimulator.league.presentation.StarScaleDeriver;

class FirstMarketBuilderTest {

    private static final long LEAGUE_SEED = 31L;
    private static final long MARKET_SEED = 77L;
    private static final int SERIES_COUNT = 3;

    private final MarketProfile profile = MarketProfile.defaults();
    private final FirstMarketBuilder builder = FirstMarketBuilder.of(profile, playerGenerator());
    private final League league = LeagueFactory.standard().generated(LEAGUE_SEED);

    @Test
    void everySeriesGetsTheOpeningNumberOfFreeAgentsOfTheProfile() {
        FirstMarket firstMarket = builder.build(league, MARKET_SEED);

        int perSeries = profile.size().openingFreeAgentsPerSeries();
        assertThat(perSeries).isEqualTo(40);
        assertThat(firstMarket.market().freeAgents()).hasSize(SERIES_COUNT * perSeries);
    }

    @Test
    void theMarketIsOpenWithoutListingsNorTransfers() {
        FirstMarket firstMarket = builder.build(league, MARKET_SEED);

        TransferMarket market = firstMarket.market();
        assertThat(market.isOpen()).isTrue();
        assertThat(market.listings()).isEmpty();
        assertThat(market.lastTransfers()).isEmpty();
    }

    @Test
    void thePlayerIdCounterAdvancesByTheGeneratedPlayersAndNothingElseChanges() {
        FirstMarket firstMarket = builder.build(league, MARKET_SEED);

        League leagueWithCounter = firstMarket.league();
        int generated = firstMarket.market().freeAgents().size();
        assertThat(leagueWithCounter.nextPlayerId()).isEqualTo(league.nextPlayerId() + generated);
        assertThat(leagueWithCounter.groups()).isEqualTo(league.groups());
        assertThat(leagueWithCounter.seed()).isEqualTo(league.seed());
    }

    @Test
    void theFreeAgentIdsFollowTheCounterOfTheLeagueWithoutHoles() {
        FirstMarket firstMarket = builder.build(league, MARKET_SEED);

        List<FreeAgent> freeAgents = firstMarket.market().freeAgents();
        for (int position = 0; position < freeAgents.size(); position++) {
            int expectedId = league.nextPlayerId() + position;
            assertThat(freeAgents.get(position).id().value()).isEqualTo(expectedId);
        }
    }

    @Test
    void theNamesAreUniqueAndNeverUsedByARosterPlayer() {
        FirstMarket firstMarket = builder.build(league, MARKET_SEED);

        Set<String> rosterNames = rosterNamesOf(league);
        Set<String> marketNames = new HashSet<>();
        for (FreeAgent freeAgent : firstMarket.market().freeAgents()) {
            String name = freeAgent.player().name();
            assertThat(rosterNames).doesNotContain(name);
            assertThat(marketNames.add(name)).isTrue();
        }
    }

    @Test
    void theOrderOfTheTeamsInTheGroupsDoesNotChangeTheMarket() {
        League reordered = withTeamsInReverseOrder(league);

        FirstMarket original = builder.build(league, MARKET_SEED);
        FirstMarket fromReordered = builder.build(reordered, MARKET_SEED);

        assertThat(fromReordered.market().freeAgents()).isEqualTo(original.market().freeAgents());
        assertThat(fromReordered.league().nextPlayerId()).isEqualTo(original.league().nextPlayerId());
    }

    @Test
    void theSameSeedGivesTheSameMarketAndAnotherSeedGivesAnother() {
        FirstMarket first = builder.build(league, MARKET_SEED);
        FirstMarket again = builder.build(league, MARKET_SEED);
        FirstMarket other = builder.build(league, MARKET_SEED + 1);

        assertThat(again.market().freeAgents()).isEqualTo(first.market().freeAgents());
        assertThat(other.market().freeAgents()).isNotEqualTo(first.market().freeAgents());
    }

    @Test
    void missingArgumentsAreRefused() {
        assertThatNullPointerException().isThrownBy(() -> builder.build(null, MARKET_SEED))
                .withMessageContaining("league must not be null");
        assertThatNullPointerException().isThrownBy(() -> FirstMarketBuilder.of(null, playerGenerator()))
                .withMessageContaining("market profile must not be null");
        assertThatNullPointerException().isThrownBy(() -> FirstMarketBuilder.of(profile, null))
                .withMessageContaining("market player generator must not be null");
    }

    private static Set<String> rosterNamesOf(League league) {
        Set<String> names = new HashSet<>();
        for (LeagueGroup group : league.groups()) {
            for (LeagueTeam team : group.teams()) {
                for (Player player : team.squad().players()) {
                    names.add(player.name());
                }
            }
        }
        return names;
    }

    private static League withTeamsInReverseOrder(League league) {
        List<LeagueGroup> groups = new ArrayList<>();
        for (LeagueGroup group : league.groups()) {
            List<LeagueTeam> reversed = new ArrayList<>(group.teams());
            Collections.reverse(reversed);
            groups.add(new LeagueGroup(group.division(), group.index(), reversed, group.calendar()));
        }
        return new League(league.seed(), groups, league.userTeamName(), league.nextPlayerId());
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
