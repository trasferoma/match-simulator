package org.tasktelemetry.matchsimulator.calibration.evolution;

import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.TreeMap;

import org.tasktelemetry.matchsimulator.calibration.evolution.RoundVoteReader.RoundVote;
import org.tasktelemetry.matchsimulator.dugout.StarRater;
import org.tasktelemetry.matchsimulator.engine.team.Player;
import org.tasktelemetry.matchsimulator.league.generation.LeagueFactory;
import org.tasktelemetry.matchsimulator.league.generation.LeagueProfile;
import org.tasktelemetry.matchsimulator.league.model.League;
import org.tasktelemetry.matchsimulator.league.model.LeagueGroup;
import org.tasktelemetry.matchsimulator.league.model.LeagueTeam;
import org.tasktelemetry.matchsimulator.league.model.Season;
import org.tasktelemetry.matchsimulator.league.model.PlayerId;
import org.tasktelemetry.matchsimulator.league.rating.PlayerKey;
import org.tasktelemetry.matchsimulator.league.rating.RatingLedger;
import org.tasktelemetry.matchsimulator.league.rating.SeasonPerformance;
import org.tasktelemetry.matchsimulator.league.simulation.LeagueSimulator;
import org.tasktelemetry.matchsimulator.summary.MatchRatingCalculator;
import org.tasktelemetry.matchsimulator.summary.MatchSummaryCalculator;

public final class RatingsBench {

    private final RatingsBenchConfig config;
    private final LeagueFactory factory;
    private final LeagueProfile profile;
    private final LeagueSimulator simulator;
    private final RoundVoteReader voteReader;
    private final StarRater levelRater;
    private final RoleContributionCollector contributionCollector;

    public RatingsBench(RatingsBenchConfig config, LeagueFactory factory, LeagueProfile profile,
            LeagueSimulator simulator, RoundVoteReader voteReader, StarRater levelRater,
            RoleContributionCollector contributionCollector) {
        this.config = Objects.requireNonNull(config, "config must not be null");
        this.factory = Objects.requireNonNull(factory, "league factory must not be null");
        this.profile = Objects.requireNonNull(profile, "league profile must not be null");
        this.simulator = Objects.requireNonNull(simulator, "simulator must not be null");
        this.voteReader = Objects.requireNonNull(voteReader, "vote reader must not be null");
        this.levelRater = Objects.requireNonNull(levelRater, "level rater must not be null");
        this.contributionCollector = Objects.requireNonNull(contributionCollector,
                "contribution collector must not be null");
    }

    public static RatingsBench standard(RatingsBenchConfig config) {
        LeagueProfile profile = LeagueProfile.defaults();
        return standard(config, profile);
    }

    public static RatingsBench standard(RatingsBenchConfig config, LeagueProfile profile) {
        LeagueFactory factory = LeagueFactory.standard();
        RoleContributionCollector contributionCollector = new RoleContributionCollector();
        MatchRatingCalculator ratingCalculator = MatchRatingCalculator.standardObservedBy(contributionCollector);
        MatchSummaryCalculator summaryCalculator = new MatchSummaryCalculator(ratingCalculator);
        LeagueSimulator simulator = LeagueSimulator.standard(summaryCalculator);
        RoundVoteReader voteReader = new RoundVoteReader();
        StarRater levelRater = new StarRater();
        return new RatingsBench(config, factory, profile, simulator, voteReader, levelRater,
                contributionCollector);
    }

    public static void main(String[] arguments) {
        RatingsBenchConfig config = readConfig(arguments);
        RatingsBench bench = standard(config);
        RatingsReport report = bench.run();
        PrintStream output = new PrintStream(System.out, true, StandardCharsets.UTF_8);
        String text = report.render();
        output.print(text);
    }

    public RatingsReport run() {
        RoleRatingCollector collector = new RoleRatingCollector(config);
        for (long seed : config.seeds()) {
            playSeasonInto(seed, collector);
        }
        List<RoleRatingStatistics> statistics = collector.statistics();
        int seasons = config.seeds().size();
        List<RoleContributions> contributions = contributionCollector.averages();
        return new RatingsReport(seasons, statistics, config.targets(), contributions);
    }

    private void playSeasonInto(long seed, RoleRatingCollector collector) {
        League league = factory.create(profile, seed);
        Season season = Season.started(league);
        Map<PlayerKey, PlayerId> savedOrder = playerIdsByKey(league);
        Map<PlayerId, Player> players = playersById(league);
        RatingLedger before = season.ratings();
        while (!season.isOver()) {
            simulator.simulateRound(season);
            RatingLedger after = season.ratings();
            collectRoundVotes(before, after, players, collector);
            before = after;
        }
        collectSeasonAverages(season.ratings(), savedOrder, players, collector);
    }

    private Map<PlayerKey, PlayerId> playerIdsByKey(League league) {
        Map<PlayerKey, PlayerId> ids = new TreeMap<>();
        for (LeagueGroup group : league.groups()) {
            for (LeagueTeam team : group.teams()) {
                addIdsOf(team, ids);
            }
        }
        return ids;
    }

    private void addIdsOf(LeagueTeam team, Map<PlayerKey, PlayerId> ids) {
        String teamName = team.name();
        List<Player> squadPlayers = team.squad().players();
        for (Player player : squadPlayers) {
            PlayerKey key = new PlayerKey(teamName, player.name());
            PlayerId id = team.idOf(player.name());
            ids.put(key, id);
        }
    }

    private Map<PlayerId, Player> playersById(League league) {
        Map<PlayerId, Player> players = new LinkedHashMap<>();
        for (LeagueGroup group : league.groups()) {
            for (LeagueTeam team : group.teams()) {
                addPlayersOf(team, players);
            }
        }
        return players;
    }

    private void addPlayersOf(LeagueTeam team, Map<PlayerId, Player> players) {
        List<Player> squadPlayers = team.squad().players();
        for (Player player : squadPlayers) {
            PlayerId id = team.idOf(player.name());
            players.put(id, player);
        }
    }

    private void collectRoundVotes(RatingLedger before, RatingLedger after, Map<PlayerId, Player> players,
            RoleRatingCollector collector) {
        List<RoundVote> votes = voteReader.votesOf(before, after);
        for (RoundVote vote : votes) {
            Player player = players.get(vote.id());
            collector.addVote(player.role(), vote.ratingTenths());
        }
    }

    private void collectSeasonAverages(RatingLedger ledger, Map<PlayerKey, PlayerId> savedOrder,
            Map<PlayerId, Player> players, RoleRatingCollector collector) {
        for (PlayerId id : savedOrder.values()) {
            Player player = players.get(id);
            Optional<SeasonPerformance> performance = ledger.performanceOf(id);
            if (performance.isEmpty()) {
                collector.addPlayerWithoutVote(player.role());
            } else {
                double level = levelRater.ratingOf(player);
                SeasonPerformance seasonPerformance = performance.get();
                collector.addPlayerWithVote(player.role(), level, seasonPerformance);
            }
        }
    }

    private static RatingsBenchConfig readConfig(String[] arguments) {
        RatingsBenchConfig defaults = RatingsBenchConfig.defaults();
        if (arguments.length == 0) {
            return defaults;
        }
        List<Long> seeds = seedsFrom(arguments);
        return new RatingsBenchConfig(seeds, defaults.minimumMinutesForCorrelation(), defaults.targets());
    }

    private static List<Long> seedsFrom(String[] arguments) {
        List<Long> seeds = new ArrayList<>();
        for (String argument : arguments) {
            long seed = Long.parseLong(argument);
            seeds.add(seed);
        }
        return seeds;
    }
}
