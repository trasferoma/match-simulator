package org.tasktelemetry.matchsimulator.calibration.league;

import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.OptionalInt;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.function.LongFunction;

import org.tasktelemetry.matchsimulator.calibration.league.ClubSizeReport.ClubSizeChange;
import org.tasktelemetry.matchsimulator.calibration.league.ClubSizeReport.ClubSizeChain;
import org.tasktelemetry.matchsimulator.calibration.league.ClubSizeReport.ClubSizeTeamSeason;
import org.tasktelemetry.matchsimulator.league.economy.ClubFinanceProfile;
import org.tasktelemetry.matchsimulator.league.economy.ClubSize;
import org.tasktelemetry.matchsimulator.league.economy.EconomyProfile;
import org.tasktelemetry.matchsimulator.league.economy.clubsize.ClubSizeProfile;
import org.tasktelemetry.matchsimulator.league.economy.clubsize.ClubSizeStepThresholds;
import org.tasktelemetry.matchsimulator.league.economy.clubsize.ClubSizeReview;
import org.tasktelemetry.matchsimulator.league.economy.clubsize.ClubSizeRule;
import org.tasktelemetry.matchsimulator.league.economy.clubsize.ClubSizeVerdict;
import org.tasktelemetry.matchsimulator.league.evolution.SeasonEvolution;
import org.tasktelemetry.matchsimulator.league.generation.LeagueFactory;
import org.tasktelemetry.matchsimulator.league.generation.LeagueProfile;
import org.tasktelemetry.matchsimulator.league.management.ExpectedPositions;
import org.tasktelemetry.matchsimulator.league.model.League;
import org.tasktelemetry.matchsimulator.league.model.LeagueGroup;
import org.tasktelemetry.matchsimulator.league.model.LeagueTeam;
import org.tasktelemetry.matchsimulator.league.model.Season;
import org.tasktelemetry.matchsimulator.league.simulation.LeagueSimulator;
import org.tasktelemetry.matchsimulator.league.transition.FirstSeasonStarter;
import org.tasktelemetry.matchsimulator.league.transition.NextSeasonStarter;

public final class ClubSizeBench {

    private static final String OPTION_PREFIX = "--";
    private static final String MARGIN_OPTION = "--margin=";
    private static final String UP_SMALL_OPTION = "--up-small=";
    private static final String DOWN_SMALL_OPTION = "--down-small=";
    private static final String UP_LARGE_OPTION = "--up-large=";
    private static final String DOWN_LARGE_OPTION = "--down-large=";
    private static final String BELOW_SEASONS_OPTION = "--below-seasons=";
    private static final String LOWEST_SEASONS_OPTION = "--lowest-seasons=";
    private static final String THREADS_OPTION = "--threads=";
    private static final int DEFAULT_SEASONS_PER_CHAIN = 30;
    private static final int DEFAULT_THREADS = 2;
    private static final long THIRD_DEFAULT_SEED = 20261210L;

    private final ManagementBenchConfig config;
    private final ClubSizeProfile profile;
    private final LongFunction<League> leagueOfSeed;
    private final FirstSeasonStarter firstStarter;
    private final LeagueSimulator simulator;
    private final NextSeasonStarter nextStarter;

    public ClubSizeBench(ManagementBenchConfig config, ClubSizeProfile profile, LongFunction<League> leagueOfSeed,
            FirstSeasonStarter firstStarter, LeagueSimulator simulator, NextSeasonStarter nextStarter) {
        this.config = Objects.requireNonNull(config, "config must not be null");
        this.profile = Objects.requireNonNull(profile, "club size profile must not be null");
        this.leagueOfSeed = Objects.requireNonNull(leagueOfSeed, "league of seed must not be null");
        this.firstStarter = Objects.requireNonNull(firstStarter, "first season starter must not be null");
        this.simulator = Objects.requireNonNull(simulator, "simulator must not be null");
        this.nextStarter = Objects.requireNonNull(nextStarter, "next season starter must not be null");
    }

    public static ClubSizeBench standard(ManagementBenchConfig config, ClubSizeProfile profile) {
        LeagueProfile leagueProfile = LeagueProfile.defaults();
        LeagueFactory factory = LeagueFactory.standard();
        LongFunction<League> leagueOfSeed = seed -> factory.create(leagueProfile, seed);
        FirstSeasonStarter firstStarter = FirstSeasonStarter.standard();
        LeagueSimulator simulator = LeagueSimulator.standard();
        ClubSizeRule rule = ClubSizeRule.of(profile);
        NextSeasonStarter standardStarter = NextSeasonStarter.standard();
        NextSeasonStarter nextStarter = standardStarter.withClubSizeRule(rule);
        return new ClubSizeBench(config, profile, leagueOfSeed, firstStarter, simulator, nextStarter);
    }

    public static void main(String[] arguments) {
        ManagementBenchConfig config = readConfig(arguments);
        ClubSizeProfile profile = readProfile(arguments);
        int threads = intOption(arguments, THREADS_OPTION, DEFAULT_THREADS);
        ClubSizeReport report = runInParallel(config, profile, threads);
        PrintStream output = new PrintStream(System.out, true, StandardCharsets.UTF_8);
        String text = report.render();
        output.print(text);
    }

    public static ClubSizeReport runInParallel(ManagementBenchConfig config, ClubSizeProfile profile,
            int threads) {
        requireAtLeastOneThread(threads);
        ExecutorService pool = Executors.newFixedThreadPool(threads);
        try {
            List<Future<ClubSizeChain>> started = startChains(pool, config, profile);
            List<ClubSizeChain> chains = joinAll(started);
            ClubFinanceProfile finance = EconomyProfile.defaults().clubs();
            return new ClubSizeReport(profile, config, threads, finance, chains);
        } finally {
            pool.shutdownNow();
        }
    }

    public ClubSizeChain playChain(long seed) {
        League league = leagueOfSeed.apply(seed);
        Season season = firstStarter.start(league);
        List<ClubSizeTeamSeason> teamSeasons = new ArrayList<>();
        List<ClubSizeChange> changes = new ArrayList<>();
        for (int seasonNumber = 1; seasonNumber <= config.seasonsPerChain(); seasonNumber++) {
            List<ClubSizeTeamSeason> starting = teamSeasonsOf(seed, seasonNumber, season);
            teamSeasons.addAll(starting);
            simulator.simulateSeason(season);
            Map<String, String> divisionByTeam = divisionByTeamOf(season.league());
            SeasonEvolution evolution = nextStarter.startNextSeasonWithEvolution(season);
            List<ClubSizeChange> decided = changesOf(seed, seasonNumber, divisionByTeam, evolution.clubSizeReview());
            changes.addAll(decided);
            season = evolution.season();
        }
        int sizesAfterTheLastReview = config.seasonsPerChain() + 1;
        List<ClubSizeTeamSeason> closing = teamSeasonsOf(seed, sizesAfterTheLastReview, season);
        teamSeasons.addAll(closing);
        return new ClubSizeChain(teamSeasons, changes);
    }

    private List<ClubSizeTeamSeason> teamSeasonsOf(long seed, int seasonNumber, Season season) {
        ExpectedPositions expectedPositions = season.expectedPositions();
        List<ClubSizeTeamSeason> teamSeasons = new ArrayList<>();
        for (LeagueGroup group : season.league().groups()) {
            for (LeagueTeam team : group.teams()) {
                ClubSize size = season.economy().account(team.name()).size();
                boolean descentImpossible = isDescentByResultsImpossible(expectedPositions, team.name(), size, group);
                ClubSizeTeamSeason teamSeason = new ClubSizeTeamSeason(seed, seasonNumber, group.division(), size,
                        descentImpossible);
                teamSeasons.add(teamSeason);
            }
        }
        return teamSeasons;
    }

    private boolean isDescentByResultsImpossible(ExpectedPositions expectedPositions, String teamName, ClubSize size,
            LeagueGroup group) {
        OptionalInt expected = expectedPositions.positionOf(teamName);
        OptionalInt descentPositions = profile.descentPositionsOf(size);
        if (expected.isEmpty() || descentPositions.isEmpty()) {
            return false;
        }
        int lastPositionOfTheGroup = group.teams().size();
        int worstReachablePosition = expected.getAsInt() + descentPositions.getAsInt();
        return worstReachablePosition > lastPositionOfTheGroup;
    }

    private Map<String, String> divisionByTeamOf(League league) {
        Map<String, String> divisionByTeam = new LinkedHashMap<>();
        for (LeagueGroup group : league.groups()) {
            for (String teamName : group.teamNames()) {
                divisionByTeam.put(teamName, group.division());
            }
        }
        return divisionByTeam;
    }

    private List<ClubSizeChange> changesOf(long seed, int seasonNumber, Map<String, String> divisionByTeam,
            ClubSizeReview review) {
        List<ClubSizeChange> changes = new ArrayList<>();
        for (Map.Entry<String, ClubSizeVerdict> entry : review.changes().entrySet()) {
            String teamName = entry.getKey();
            ClubSizeVerdict verdict = entry.getValue();
            String division = divisionByTeam.get(teamName);
            ClubSizeChange change = new ClubSizeChange(seed, seasonNumber, teamName, division,
                    verdict.previousSize(), verdict.size(), verdict.reason());
            changes.add(change);
        }
        return changes;
    }

    private static List<Future<ClubSizeChain>> startChains(ExecutorService pool, ManagementBenchConfig config,
            ClubSizeProfile profile) {
        List<Future<ClubSizeChain>> chains = new ArrayList<>();
        for (long seed : config.seeds()) {
            Callable<ClubSizeChain> chain = chainOf(config, profile, seed);
            Future<ClubSizeChain> started = pool.submit(chain);
            chains.add(started);
        }
        return chains;
    }

    private static Callable<ClubSizeChain> chainOf(ManagementBenchConfig config, ClubSizeProfile profile,
            long seed) {
        return () -> standard(config, profile).playChain(seed);
    }

    private static List<ClubSizeChain> joinAll(List<Future<ClubSizeChain>> started) {
        List<ClubSizeChain> chains = new ArrayList<>();
        for (Future<ClubSizeChain> chain : started) {
            ClubSizeChain played = resultOf(chain);
            chains.add(played);
        }
        return chains;
    }

    private static ClubSizeChain resultOf(Future<ClubSizeChain> chain) {
        try {
            return chain.get();
        } catch (InterruptedException interrupted) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("the club size bench was interrupted", interrupted);
        } catch (ExecutionException failed) {
            throw new IllegalStateException("a chain of the club size bench failed", failed.getCause());
        }
    }

    private static void requireAtLeastOneThread(int threads) {
        if (threads < 1) {
            throw new IllegalArgumentException("threads must be at least 1, was " + threads);
        }
    }

    private static ManagementBenchConfig readConfig(String[] arguments) {
        List<String> positional = positionalArguments(arguments);
        int seasonsPerChain = DEFAULT_SEASONS_PER_CHAIN;
        if (!positional.isEmpty()) {
            String seasonsText = positional.get(0);
            seasonsPerChain = Integer.parseInt(seasonsText);
        }
        List<Long> seeds = positional.size() > 1 ? seedsFrom(positional) : defaultSeeds();
        return new ManagementBenchConfig(seasonsPerChain, seeds);
    }

    private static List<Long> defaultSeeds() {
        ManagementBenchConfig defaults = ManagementBenchConfig.defaults();
        List<Long> seeds = new ArrayList<>(defaults.seeds());
        seeds.add(THIRD_DEFAULT_SEED);
        return seeds;
    }

    private static List<String> positionalArguments(String[] arguments) {
        List<String> positional = new ArrayList<>();
        for (String argument : arguments) {
            if (!argument.startsWith(OPTION_PREFIX)) {
                positional.add(argument);
            }
        }
        return positional;
    }

    private static List<Long> seedsFrom(List<String> positional) {
        List<Long> seeds = new ArrayList<>();
        for (int index = 1; index < positional.size(); index++) {
            String seedText = positional.get(index);
            long seed = Long.parseLong(seedText);
            seeds.add(seed);
        }
        return seeds;
    }

    private static ClubSizeProfile readProfile(String[] arguments) {
        ClubSizeProfile defaults = ClubSizeProfile.defaults();
        int margin = intOption(arguments, MARGIN_OPTION, defaults.unexpectedPromotionMarginPositions());
        ClubSizeStepThresholds smallMedium = stepThresholdsOf(arguments, UP_SMALL_OPTION, DOWN_SMALL_OPTION,
                defaults.smallMedium());
        ClubSizeStepThresholds mediumLarge = stepThresholdsOf(arguments, UP_LARGE_OPTION, DOWN_LARGE_OPTION,
                defaults.mediumLarge());
        int belowSeasons = intOption(arguments, BELOW_SEASONS_OPTION, defaults.belowSeasonsForDescent());
        int lowestSeasons = intOption(arguments, LOWEST_SEASONS_OPTION,
                defaults.lowestSeriesSeasonsForLargeDescent());
        return new ClubSizeProfile(margin, smallMedium, mediumLarge, belowSeasons, lowestSeasons);
    }

    private static ClubSizeStepThresholds stepThresholdsOf(String[] arguments, String growthOption,
            String descentOption, ClubSizeStepThresholds defaults) {
        int growth = intOption(arguments, growthOption, defaults.growthPositions());
        int descent = intOption(arguments, descentOption, defaults.descentPositions());
        return new ClubSizeStepThresholds(growth, descent);
    }

    private static int intOption(String[] arguments, String option, int defaultValue) {
        for (String argument : arguments) {
            if (argument.startsWith(option)) {
                int valueStart = option.length();
                String value = argument.substring(valueStart);
                return Integer.parseInt(value);
            }
        }
        return defaultValue;
    }
}
