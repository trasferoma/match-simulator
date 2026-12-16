package org.tasktelemetry.matchsimulator.league.market;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;

import org.tasktelemetry.matchsimulator.engine.team.Player;
import org.tasktelemetry.matchsimulator.league.model.League;
import org.tasktelemetry.matchsimulator.league.model.LeagueGroup;
import org.tasktelemetry.matchsimulator.league.model.LeagueTeam;
import org.tasktelemetry.matchsimulator.league.model.PlayerId;

public final class FirstMarketBuilder {

    private static final int FIRST_RANK = 1;

    private final MarketProfile profile;
    private final MarketPlayerGenerator generator;

    private FirstMarketBuilder(MarketProfile profile, MarketPlayerGenerator generator) {
        this.profile = profile;
        this.generator = generator;
    }

    public static FirstMarketBuilder of(MarketProfile profile, MarketPlayerGenerator generator) {
        Objects.requireNonNull(profile, "market profile must not be null");
        Objects.requireNonNull(generator, "market player generator must not be null");
        return new FirstMarketBuilder(profile, generator);
    }

    public FirstMarket build(League league, long seed) {
        Objects.requireNonNull(league, "league must not be null");
        int perSeries = profile.size().openingFreeAgentsPerSeries();
        int seriesCount = seriesCountOf(league);
        Set<String> unavailableNames = namesOfTheRosters(league);
        List<FreeAgent> freeAgents = new ArrayList<>();
        int nextId = league.nextPlayerId();
        for (int rank = FIRST_RANK; rank <= seriesCount; rank++) {
            PlayerId firstId = PlayerId.of(nextId);
            List<FreeAgent> ofTheSeries = generator.generate(rank, perSeries, firstId, unavailableNames, seed);
            addNamesOf(ofTheSeries, unavailableNames);
            freeAgents.addAll(ofTheSeries);
            nextId += perSeries;
        }
        League leagueWithCounter = league.withNextPlayerId(nextId);
        List<SaleListing> noListings = List.of();
        List<Transfer> noTransfers = List.of();
        TransferMarket market = TransferMarket.of(freeAgents, noListings, noTransfers);
        return new FirstMarket(leagueWithCounter, market);
    }

    private static int seriesCountOf(League league) {
        long seriesCount = league.groups().stream()
                .map(LeagueGroup::division)
                .distinct()
                .count();
        return Math.toIntExact(seriesCount);
    }

    private static Set<String> namesOfTheRosters(League league) {
        Set<String> names = new LinkedHashSet<>();
        for (LeagueGroup group : league.groups()) {
            for (LeagueTeam team : group.teams()) {
                for (Player player : team.squad().players()) {
                    names.add(player.name());
                }
            }
        }
        return names;
    }

    private static void addNamesOf(List<FreeAgent> freeAgents, Set<String> names) {
        for (FreeAgent freeAgent : freeAgents) {
            names.add(freeAgent.player().name());
        }
    }

    public record FirstMarket(League league, TransferMarket market) {

        public FirstMarket {
            Objects.requireNonNull(league, "first market league must not be null");
            Objects.requireNonNull(market, "first market market must not be null");
        }
    }
}
