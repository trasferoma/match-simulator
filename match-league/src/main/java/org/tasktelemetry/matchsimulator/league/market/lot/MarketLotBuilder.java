package org.tasktelemetry.matchsimulator.league.market.lot;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Objects;
import java.util.OptionalInt;
import java.util.Set;

import org.tasktelemetry.matchsimulator.engine.team.Player;
import org.tasktelemetry.matchsimulator.league.market.FreeAgent;
import org.tasktelemetry.matchsimulator.league.market.MarketChange;
import org.tasktelemetry.matchsimulator.league.market.MarketPlayerGenerator;
import org.tasktelemetry.matchsimulator.league.market.Transfer;
import org.tasktelemetry.matchsimulator.league.market.TransferMarket;
import org.tasktelemetry.matchsimulator.league.model.League;
import org.tasktelemetry.matchsimulator.league.model.LeagueGroup;
import org.tasktelemetry.matchsimulator.league.model.LeagueTeam;
import org.tasktelemetry.matchsimulator.league.model.PlayerId;
import org.tasktelemetry.matchsimulator.league.model.Season;
import org.tasktelemetry.matchsimulator.league.seed.SeedMixer;

public final class MarketLotBuilder {

    private static final String LOT_STREAM = "market lot";
    private static final int FIRST_RANK = 1;
    private static final List<Transfer> NO_TRANSFERS = List.of();

    private final MarketLotSchedule schedule;
    private final MarketPlayerGenerator generator;

    private MarketLotBuilder(MarketLotSchedule schedule, MarketPlayerGenerator generator) {
        this.schedule = schedule;
        this.generator = generator;
    }

    public static MarketLotBuilder of(MarketLotSchedule schedule, MarketPlayerGenerator generator) {
        Objects.requireNonNull(schedule, "market lot schedule must not be null");
        Objects.requireNonNull(generator, "market player generator must not be null");
        return new MarketLotBuilder(schedule, generator);
    }

    public MarketChange afterRound(Season season) {
        Objects.requireNonNull(season, "season must not be null");
        OptionalInt lotNumber = lotNumberAfterTheRound(season);
        if (lotNumber.isPresent()) {
            addLot(season, lotNumber.getAsInt());
        }
        return changeOf(season);
    }

    private OptionalInt lotNumberAfterTheRound(Season season) {
        if (!hasOpenMarket(season)) {
            return OptionalInt.empty();
        }
        int closedRounds = season.closedRoundCount();
        int roundCount = roundCountOf(season);
        return schedule.lotNumberAfter(closedRounds, roundCount);
    }

    private void addLot(Season season, int lotNumber) {
        League league = season.league();
        TransferMarket market = season.market();
        GeneratedLot lot = generateLot(season, lotNumber);
        TransferMarket withLot = withFreeAgents(market, lot.freeAgents());
        League leagueWithCounter = league.withNextPlayerId(lot.nextPlayerId());
        MarketChange change = new MarketChange(leagueWithCounter, season.economy(), withLot, season.negotiations(),
                season.missedRounds(), NO_TRANSFERS);
        season.recordMarketChange(change);
    }

    private GeneratedLot generateLot(Season season, int lotNumber) {
        League league = season.league();
        int perSeries = schedule.playersPerSeries();
        int roleCycleStart = (lotNumber - 1) * perSeries;
        long lotSeed = lotSeedOf(league, season.closedRoundCount());
        Set<String> takenNames = namesInUse(league, season.market());
        int seriesCount = seriesCountOf(league);
        int nextId = league.nextPlayerId();
        List<FreeAgent> generated = new ArrayList<>();
        for (int rank = FIRST_RANK; rank <= seriesCount; rank++) {
            PlayerId firstId = PlayerId.of(nextId);
            List<FreeAgent> ofTheSeries = generator.generate(rank, perSeries, firstId, roleCycleStart, takenNames,
                    lotSeed);
            addNamesOf(ofTheSeries, takenNames);
            generated.addAll(ofTheSeries);
            nextId += perSeries;
        }
        return new GeneratedLot(generated, nextId);
    }

    private static TransferMarket withFreeAgents(TransferMarket market, List<FreeAgent> freeAgents) {
        TransferMarket withLot = market;
        for (FreeAgent freeAgent : freeAgents) {
            withLot = withLot.withFreeAgent(freeAgent);
        }
        return withLot;
    }

    private static long lotSeedOf(League league, int closedRounds) {
        long streamId = SeedMixer.ofText(LOT_STREAM);
        long streamSeed = SeedMixer.mix(league.seed(), streamId);
        return SeedMixer.mix(streamSeed, closedRounds);
    }

    private static Set<String> namesInUse(League league, TransferMarket market) {
        Set<String> names = new LinkedHashSet<>();
        for (LeagueGroup group : league.groups()) {
            for (LeagueTeam team : group.teams()) {
                for (Player player : team.squad().players()) {
                    names.add(player.name());
                }
            }
        }
        addNamesOf(market.freeAgents(), names);
        return names;
    }

    private static void addNamesOf(List<FreeAgent> freeAgents, Set<String> names) {
        for (FreeAgent freeAgent : freeAgents) {
            names.add(freeAgent.player().name());
        }
    }

    private static int seriesCountOf(League league) {
        long seriesCount = league.groups().stream()
                .map(LeagueGroup::division)
                .distinct()
                .count();
        return Math.toIntExact(seriesCount);
    }

    private static int roundCountOf(Season season) {
        return season.league().groups().get(0).calendar().roundCount();
    }

    private static boolean hasOpenMarket(Season season) {
        boolean marketIsOpen = season.market().isOpen();
        boolean economyIsOpen = season.economy().isOpen();
        return marketIsOpen && economyIsOpen;
    }

    private static MarketChange changeOf(Season season) {
        return new MarketChange(season.league(), season.economy(), season.market(), season.negotiations(),
                season.missedRounds(), NO_TRANSFERS);
    }

    private record GeneratedLot(List<FreeAgent> freeAgents, int nextPlayerId) {
    }
}
