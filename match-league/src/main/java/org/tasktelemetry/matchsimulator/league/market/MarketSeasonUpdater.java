package org.tasktelemetry.matchsimulator.league.market;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.Set;

import org.tasktelemetry.matchsimulator.engine.MatchRandom;
import org.tasktelemetry.matchsimulator.engine.team.Player;
import org.tasktelemetry.matchsimulator.league.evolution.EvolutionProfile;
import org.tasktelemetry.matchsimulator.league.evolution.PlayerEvolution;
import org.tasktelemetry.matchsimulator.league.evolution.PlayerEvolver;
import org.tasktelemetry.matchsimulator.league.evolution.RetirementRule;
import org.tasktelemetry.matchsimulator.league.model.League;
import org.tasktelemetry.matchsimulator.league.model.LeagueGroup;
import org.tasktelemetry.matchsimulator.league.model.LeagueTeam;
import org.tasktelemetry.matchsimulator.league.model.PlayerId;
import org.tasktelemetry.matchsimulator.league.rating.RatingLedger;
import org.tasktelemetry.matchsimulator.league.rating.SeasonPerformance;
import org.tasktelemetry.matchsimulator.league.seed.SeedMixer;

public final class MarketSeasonUpdater {

    private static final String RETIREMENT_STREAM = "market retirement";
    private static final String EVOLUTION_STREAM = "market evolution";
    private static final String NEW_PLAYERS_STREAM = "market new players";
    private static final int NO_UNSOLD_SEASONS = 0;
    private static final int ONE_MORE_UNSOLD_SEASON = 1;
    private static final int FIRST_RANK = 1;
    private static final List<Transfer> NO_TRANSFERS = List.of();
    private static final Comparator<FreeAgent> OLDEST_FIRST = Comparator
            .comparingInt((FreeAgent freeAgent) -> freeAgent.player().age())
            .reversed()
            .thenComparing(FreeAgent::id);

    private final MarketSizeProfile size;
    private final PlayerEvolver playerEvolver;
    private final RetirementRule retirementRule;
    private final MarketPlayerGenerator generator;
    private final int minimumTeamMinutes;

    private MarketSeasonUpdater(MarketSizeProfile size, PlayerEvolver playerEvolver,
            RetirementRule retirementRule, MarketPlayerGenerator generator, int minimumTeamMinutes) {
        this.size = size;
        this.playerEvolver = playerEvolver;
        this.retirementRule = retirementRule;
        this.generator = generator;
        this.minimumTeamMinutes = minimumTeamMinutes;
    }

    public static MarketSeasonUpdater of(MarketSizeProfile size, PlayerEvolver playerEvolver,
            RetirementRule retirementRule, MarketPlayerGenerator generator) {
        EvolutionProfile defaults = EvolutionProfile.defaults();
        int minimumMinutes = defaults.results().minimumSeasonMinutes();
        return of(size, playerEvolver, retirementRule, generator, minimumMinutes);
    }

    public static MarketSeasonUpdater of(MarketSizeProfile size, PlayerEvolver playerEvolver,
            RetirementRule retirementRule, MarketPlayerGenerator generator, int minimumTeamMinutes) {
        Objects.requireNonNull(size, "market size profile must not be null");
        Objects.requireNonNull(playerEvolver, "player evolver must not be null");
        Objects.requireNonNull(retirementRule, "retirement rule must not be null");
        Objects.requireNonNull(generator, "market player generator must not be null");
        if (minimumTeamMinutes < 1) {
            throw new IllegalArgumentException("minimum team minutes must be positive, found " + minimumTeamMinutes);
        }
        return new MarketSeasonUpdater(size, playerEvolver, retirementRule, generator, minimumTeamMinutes);
    }

    public MarketUpdate update(TransferMarket market, List<ReleasedPlayer> released, RatingLedger finishedRatings,
            League next, long seed) {
        Objects.requireNonNull(market, "market must not be null");
        Objects.requireNonNull(released, "released players must not be null");
        Objects.requireNonNull(finishedRatings, "finished ratings must not be null");
        Objects.requireNonNull(next, "next league must not be null");
        requireOpen(market);
        OnTheMarket onTheMarket = evolveFreeAgents(market.freeAgents(), seed);
        List<FreeAgent> exiting = chooseExits(onTheMarket);
        List<FreeAgent> staying = withoutThe(onTheMarket.staying(), exiting);
        List<FreeAgent> enteringReleased = evolveReleased(released, finishedRatings, seed);
        List<SaleListing> listings = listingsOfPlayersStillInTheRosters(market, next);
        Set<String> takenNames = namesInUse(next, staying, enteringReleased);
        NewPlayers newPlayers = generateNewPlayers(next, takenNames, seed);
        List<FreeAgent> entered = enteredPlayers(enteringReleased, newPlayers.freeAgents());
        List<FreeAgent> freeAgents = freeAgentsOf(staying, entered);
        TransferMarket updated = TransferMarket.of(freeAgents, listings, NO_TRANSFERS);
        return new MarketUpdate(updated, newPlayers.nextPlayerId(), onTheMarket.retired(), entered);
    }

    private static void requireOpen(TransferMarket market) {
        if (!market.isOpen()) {
            throw new IllegalArgumentException("the market to update must be open");
        }
    }

    private OnTheMarket evolveFreeAgents(List<FreeAgent> freeAgents, long seed) {
        List<FreeAgent> retired = new ArrayList<>();
        List<FreeAgent> staying = new ArrayList<>();
        for (FreeAgent freeAgent : freeAgents) {
            if (retires(freeAgent, seed)) {
                retired.add(freeAgent);
            } else {
                FreeAgent evolved = evolvedOnTheMarket(freeAgent, seed);
                staying.add(evolved);
            }
        }
        return new OnTheMarket(retired, staying);
    }

    private boolean retires(FreeAgent freeAgent, long seed) {
        MatchRandom random = randomOf(RETIREMENT_STREAM, seed, freeAgent.id());
        return retirementRule.retires(freeAgent.player(), random);
    }

    private FreeAgent evolvedOnTheMarket(FreeAgent freeAgent, long seed) {
        MatchRandom random = randomOf(EVOLUTION_STREAM, seed, freeAgent.id());
        PlayerEvolution evolution = playerEvolver.evolveWithoutResults(freeAgent.player(), random);
        int unsoldSeasons = freeAgent.unsoldSeasons() + ONE_MORE_UNSOLD_SEASON;
        return new FreeAgent(freeAgent.id(), evolution.after(), freeAgent.referenceSalaryThousands(),
                unsoldSeasons);
    }

    private List<FreeAgent> chooseExits(OnTheMarket onTheMarket) {
        int retiredCount = onTheMarket.retired().size();
        int exitsLeft = Math.max(0, size.exitsPerSeason() - retiredCount);
        List<FreeAgent> staying = onTheMarket.staying();
        List<FreeAgent> unsoldTooLong = staying.stream()
                .filter(this::isUnsoldTooLong)
                .sorted(OLDEST_FIRST)
                .toList();
        List<FreeAgent> others = staying.stream()
                .filter(freeAgent -> !isUnsoldTooLong(freeAgent))
                .sorted(OLDEST_FIRST)
                .toList();
        List<FreeAgent> candidates = new ArrayList<>(unsoldTooLong);
        candidates.addAll(others);
        return candidates.stream()
                .limit(exitsLeft)
                .toList();
    }

    private boolean isUnsoldTooLong(FreeAgent freeAgent) {
        return freeAgent.unsoldSeasons() >= size.unsoldSeasonsBeforeExit();
    }

    private static List<FreeAgent> withoutThe(List<FreeAgent> freeAgents, List<FreeAgent> exiting) {
        return freeAgents.stream()
                .filter(freeAgent -> !exiting.contains(freeAgent))
                .toList();
    }

    private List<FreeAgent> evolveReleased(List<ReleasedPlayer> released, RatingLedger ratings, long seed) {
        List<FreeAgent> entering = new ArrayList<>();
        for (ReleasedPlayer releasedPlayer : released) {
            Player evolved = evolvedAsIfStaying(releasedPlayer, ratings, seed);
            FreeAgent freeAgent = new FreeAgent(releasedPlayer.id(), evolved, releasedPlayer.lastSalaryThousands(),
                    NO_UNSOLD_SEASONS);
            entering.add(freeAgent);
        }
        return entering;
    }

    private Player evolvedAsIfStaying(ReleasedPlayer released, RatingLedger ratings, long seed) {
        MatchRandom random = randomOf(EVOLUTION_STREAM, seed, released.id());
        Optional<SeasonPerformance> performance = ratings.performanceOf(released.id());
        OptionalInt teamMeanTenths = ratings.teamMeanTenths(released.formerTeamPlayerIds(), minimumTeamMinutes);
        if (performance.isEmpty() || teamMeanTenths.isEmpty()) {
            return playerEvolver.evolveWithoutResults(released.player(), random).after();
        }
        SeasonPerformance seasonPerformance = performance.get();
        int teamMean = teamMeanTenths.getAsInt();
        return playerEvolver.evolve(released.player(), seasonPerformance, teamMean, random).after();
    }

    private static List<SaleListing> listingsOfPlayersStillInTheRosters(TransferMarket market, League next) {
        return market.listings().stream()
                .filter(listing -> next.teamNameOf(listing.id()).isPresent())
                .toList();
    }

    private static Set<String> namesInUse(League next, List<FreeAgent> staying, List<FreeAgent> entering) {
        Set<String> names = new LinkedHashSet<>();
        for (LeagueGroup group : next.groups()) {
            for (LeagueTeam team : group.teams()) {
                team.squad().players().forEach(player -> names.add(player.name()));
            }
        }
        staying.forEach(freeAgent -> names.add(freeAgent.player().name()));
        entering.forEach(freeAgent -> names.add(freeAgent.player().name()));
        return names;
    }

    private NewPlayers generateNewPlayers(League next, Set<String> takenNames, long seed) {
        long newPlayersSeed = streamSeed(seed, NEW_PLAYERS_STREAM);
        int seriesCount = seriesCountOf(next);
        int perSeries = size.seasonStartPlayersPerSeries();
        int nextId = next.nextPlayerId();
        List<FreeAgent> generated = new ArrayList<>();
        for (int rank = FIRST_RANK; rank <= seriesCount; rank++) {
            PlayerId firstId = PlayerId.of(nextId);
            List<FreeAgent> ofTheSeries = generator.generate(rank, perSeries, firstId, takenNames, newPlayersSeed);
            ofTheSeries.forEach(freeAgent -> takenNames.add(freeAgent.player().name()));
            generated.addAll(ofTheSeries);
            nextId += perSeries;
        }
        return new NewPlayers(generated, nextId);
    }

    private static int seriesCountOf(League next) {
        long seriesCount = next.groups().stream()
                .map(LeagueGroup::division)
                .distinct()
                .count();
        return Math.toIntExact(seriesCount);
    }

    private static List<FreeAgent> enteredPlayers(List<FreeAgent> enteringReleased, List<FreeAgent> generated) {
        List<FreeAgent> entered = new ArrayList<>(enteringReleased);
        entered.addAll(generated);
        return entered;
    }

    private static List<FreeAgent> freeAgentsOf(List<FreeAgent> staying, List<FreeAgent> entered) {
        List<FreeAgent> freeAgents = new ArrayList<>(staying);
        freeAgents.addAll(entered);
        return freeAgents;
    }

    private static MatchRandom randomOf(String stream, long seed, PlayerId id) {
        long streamSeed = streamSeed(seed, stream);
        long playerSeed = SeedMixer.mix(streamSeed, id.value());
        return new MatchRandom(playerSeed);
    }

    private static long streamSeed(long seed, String stream) {
        long streamId = SeedMixer.ofText(stream);
        return SeedMixer.mix(seed, streamId);
    }

    private record OnTheMarket(List<FreeAgent> retired, List<FreeAgent> staying) {
    }

    private record NewPlayers(List<FreeAgent> freeAgents, int nextPlayerId) {
    }

    public record ReleasedPlayer(PlayerId id, Player player, int lastSalaryThousands,
            List<PlayerId> formerTeamPlayerIds) {

        public ReleasedPlayer {
            Objects.requireNonNull(id, "released player id must not be null");
            Objects.requireNonNull(player, "released player must not be null");
            Objects.requireNonNull(formerTeamPlayerIds, "former team player ids must not be null");
            formerTeamPlayerIds = List.copyOf(formerTeamPlayerIds);
        }
    }

    public record MarketUpdate(TransferMarket market, int nextPlayerId, List<FreeAgent> retired,
            List<FreeAgent> entered) {

        public MarketUpdate {
            Objects.requireNonNull(market, "market update market must not be null");
            Objects.requireNonNull(retired, "market update retired players must not be null");
            Objects.requireNonNull(entered, "market update entered players must not be null");
            retired = List.copyOf(retired);
            entered = List.copyOf(entered);
        }
    }
}
