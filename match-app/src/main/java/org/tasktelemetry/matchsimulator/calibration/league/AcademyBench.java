package org.tasktelemetry.matchsimulator.calibration.league;

import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.DoubleSummaryStatistics;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.function.LongFunction;

import org.tasktelemetry.matchsimulator.calibration.league.AcademyReport.AcademyTeamSeason;
import org.tasktelemetry.matchsimulator.coach.squad.Squad;
import org.tasktelemetry.matchsimulator.engine.team.Player;
import org.tasktelemetry.matchsimulator.league.academy.AcademyIntakes;
import org.tasktelemetry.matchsimulator.league.academy.AcademyProfile;
import org.tasktelemetry.matchsimulator.league.calendar.CalendarBuilder;
import org.tasktelemetry.matchsimulator.league.economy.ContractBook;
import org.tasktelemetry.matchsimulator.league.economy.PlayerContract;
import org.tasktelemetry.matchsimulator.league.evolution.EvolutionProfile;
import org.tasktelemetry.matchsimulator.league.evolution.PlayerEvolver;
import org.tasktelemetry.matchsimulator.league.evolution.RetirementRule;
import org.tasktelemetry.matchsimulator.league.evolution.RosterEvolver;
import org.tasktelemetry.matchsimulator.league.evolution.SeasonEvolution;
import org.tasktelemetry.matchsimulator.league.generation.LeagueFactory;
import org.tasktelemetry.matchsimulator.league.generation.LeagueProfile;
import org.tasktelemetry.matchsimulator.league.generation.PlayerStrengthMeter;
import org.tasktelemetry.matchsimulator.league.generation.ReplacementPlayerGenerator;
import org.tasktelemetry.matchsimulator.league.market.MarketProfile;
import org.tasktelemetry.matchsimulator.league.model.League;
import org.tasktelemetry.matchsimulator.league.model.LeagueGroup;
import org.tasktelemetry.matchsimulator.league.model.LeagueTeam;
import org.tasktelemetry.matchsimulator.league.model.PlayerId;
import org.tasktelemetry.matchsimulator.league.model.Season;
import org.tasktelemetry.matchsimulator.league.roster.RosterLimitRule;
import org.tasktelemetry.matchsimulator.league.simulation.LeagueSimulator;
import org.tasktelemetry.matchsimulator.league.transition.FirstSeasonStarter;
import org.tasktelemetry.matchsimulator.league.transition.MovementPlanner;
import org.tasktelemetry.matchsimulator.league.transition.NextSeasonStarter;
import org.tasktelemetry.matchsimulator.league.transition.SeasonArchiver;
import org.tasktelemetry.matchsimulator.league.transition.SeasonEconomyTransition;

public final class AcademyBench {

    private static final String OPTION_PREFIX = "--";
    private static final String TOLERANCE_OPTION = "--tolerance=";
    private static final String SPREAD_OPTION = "--spread=";
    private static final String TALENT_OPTION = "--talent=";
    private static final String THREADS_OPTION = "--threads=";
    private static final int DEFAULT_SEASONS_PER_CHAIN = 10;
    private static final long THIRD_DEFAULT_SEED = 20261210L;
    private static final int MAXIMUM_DEFAULT_THREADS = 4;

    private final ManagementBenchConfig config;
    private final LongFunction<League> leagueOfSeed;
    private final FirstSeasonStarter firstStarter;
    private final LeagueSimulator simulator;
    private final NextSeasonStarter nextStarter;
    private final AcademyIntakeMeasurer measurer;

    public AcademyBench(ManagementBenchConfig config, LongFunction<League> leagueOfSeed,
            FirstSeasonStarter firstStarter, LeagueSimulator simulator, NextSeasonStarter nextStarter,
            AcademyIntakeMeasurer measurer) {
        this.config = Objects.requireNonNull(config, "config must not be null");
        this.leagueOfSeed = Objects.requireNonNull(leagueOfSeed, "league of seed must not be null");
        this.firstStarter = Objects.requireNonNull(firstStarter, "first season starter must not be null");
        this.simulator = Objects.requireNonNull(simulator, "simulator must not be null");
        this.nextStarter = Objects.requireNonNull(nextStarter, "next season starter must not be null");
        this.measurer = Objects.requireNonNull(measurer, "measurer must not be null");
    }

    public static AcademyBench standard(ManagementBenchConfig config, AcademyProfile profile) {
        LeagueProfile leagueProfile = LeagueProfile.defaults();
        LeagueFactory factory = LeagueFactory.standard();
        LongFunction<League> leagueOfSeed = seed -> factory.create(leagueProfile, seed);
        FirstSeasonStarter firstStarter = FirstSeasonStarter.standard();
        LeagueSimulator simulator = LeagueSimulator.standard();
        NextSeasonStarter nextStarter = nextStarterWith(profile);
        AcademyIntakeMeasurer measurer = AcademyIntakeMeasurer.standard();
        return new AcademyBench(config, leagueOfSeed, firstStarter, simulator, nextStarter, measurer);
    }

    public static void main(String[] arguments) {
        ManagementBenchConfig config = readConfig(arguments);
        AcademyProfile profile = readProfile(arguments);
        int threads = readThreads(arguments);
        AcademyReport report = runInParallel(config, profile, threads);
        PrintStream output = new PrintStream(System.out, true, StandardCharsets.UTF_8);
        String text = report.render();
        output.print(text);
    }

    public static AcademyReport runInParallel(ManagementBenchConfig config, AcademyProfile profile, int threads) {
        requireAtLeastOneThread(threads);
        ExecutorService pool = Executors.newFixedThreadPool(threads);
        try {
            List<Future<List<AcademyTeamSeason>>> chains = startChains(pool, config, profile);
            List<AcademyTeamSeason> seasons = joinAll(chains);
            return new AcademyReport(profile, config, threads, seasons);
        } finally {
            pool.shutdownNow();
        }
    }

    public List<AcademyTeamSeason> playChain(long seed) {
        League league = leagueOfSeed.apply(seed);
        Season season = firstStarter.start(league);
        List<AcademyTeamSeason> teamSeasons = new ArrayList<>();
        for (int seasonNumber = 1; seasonNumber <= config.seasonsPerChain(); seasonNumber++) {
            simulator.simulateSeason(season);
            SeasonEvolution evolution = nextStarter.startNextSeasonWithEvolution(season);
            List<AcademyTeamSeason> measured = measurer.measure(evolution);
            teamSeasons.addAll(measured);
            season = evolution.season();
        }
        return teamSeasons;
    }

    private static NextSeasonStarter nextStarterWith(AcademyProfile profile) {
        EvolutionProfile evolutionProfile = EvolutionProfile.defaults();
        PlayerEvolver playerEvolver = new PlayerEvolver(evolutionProfile);
        RetirementRule retirementRule = new RetirementRule(evolutionProfile);
        ReplacementPlayerGenerator replacementGenerator = ReplacementPlayerGenerator.standard();
        RosterEvolver rosterEvolver = new RosterEvolver(playerEvolver, retirementRule, replacementGenerator,
                evolutionProfile);
        MovementPlanner movementPlanner = new MovementPlanner();
        CalendarBuilder calendarBuilder = new CalendarBuilder();
        SeasonArchiver seasonArchiver = SeasonArchiver.standard();
        SeasonEconomyTransition economyTransition = SeasonEconomyTransition.standard(profile);
        return new NextSeasonStarter(movementPlanner, calendarBuilder, rosterEvolver, seasonArchiver,
                economyTransition);
    }

    private static List<Future<List<AcademyTeamSeason>>> startChains(ExecutorService pool,
            ManagementBenchConfig config, AcademyProfile profile) {
        List<Future<List<AcademyTeamSeason>>> chains = new ArrayList<>();
        for (long seed : config.seeds()) {
            Callable<List<AcademyTeamSeason>> chain = chainOf(config, profile, seed);
            Future<List<AcademyTeamSeason>> started = pool.submit(chain);
            chains.add(started);
        }
        return chains;
    }

    private static Callable<List<AcademyTeamSeason>> chainOf(ManagementBenchConfig config, AcademyProfile profile,
            long seed) {
        return () -> standard(config, profile).playChain(seed);
    }

    private static List<AcademyTeamSeason> joinAll(List<Future<List<AcademyTeamSeason>>> chains) {
        List<AcademyTeamSeason> seasons = new ArrayList<>();
        for (Future<List<AcademyTeamSeason>> chain : chains) {
            List<AcademyTeamSeason> chainSeasons = resultOf(chain);
            seasons.addAll(chainSeasons);
        }
        return seasons;
    }

    private static List<AcademyTeamSeason> resultOf(Future<List<AcademyTeamSeason>> chain) {
        try {
            return chain.get();
        } catch (InterruptedException interrupted) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("the academy bench was interrupted", interrupted);
        } catch (ExecutionException failed) {
            throw new IllegalStateException("a chain of the academy bench failed", failed.getCause());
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

    private static AcademyProfile readProfile(String[] arguments) {
        AcademyProfile defaults = AcademyProfile.defaults();
        int tolerance = intOption(arguments, TOLERANCE_OPTION, defaults.tolerance());
        int levelSpread = intOption(arguments, SPREAD_OPTION, defaults.levelSpread());
        int talentPercent = intOption(arguments, TALENT_OPTION, defaults.talentPercent());
        return new AcademyProfile(defaults.candidateCount(), defaults.maximumAdmitted(), defaults.minimumAge(),
                defaults.maximumAge(), defaults.contractYears(), defaults.levelGap(), levelSpread, tolerance,
                talentPercent, defaults.talentBonus());
    }

    private static int readThreads(String[] arguments) {
        int logicalCores = Runtime.getRuntime().availableProcessors();
        int halfOfTheCores = Math.max(1, logicalCores / 2);
        int defaultThreads = Math.min(MAXIMUM_DEFAULT_THREADS, halfOfTheCores);
        return intOption(arguments, THREADS_OPTION, defaultThreads);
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

    public static final class AcademyIntakeMeasurer {

        private final PlayerStrengthMeter strengthMeter;
        private final RosterLimitRule rosterRule;

        public AcademyIntakeMeasurer(PlayerStrengthMeter strengthMeter, RosterLimitRule rosterRule) {
            this.strengthMeter = Objects.requireNonNull(strengthMeter, "strength meter must not be null");
            this.rosterRule = Objects.requireNonNull(rosterRule, "roster rule must not be null");
        }

        public static AcademyIntakeMeasurer standard() {
            PlayerStrengthMeter strengthMeter = PlayerStrengthMeter.standard();
            MarketProfile marketProfile = MarketProfile.defaults();
            RosterLimitRule rosterRule = RosterLimitRule.of(marketProfile.roster());
            return new AcademyIntakeMeasurer(strengthMeter, rosterRule);
        }

        public List<AcademyTeamSeason> measure(SeasonEvolution evolution) {
            Season season = evolution.season();
            League league = season.league();
            AcademyIntakes intakes = evolution.academyIntakes();
            Set<String> entrantNames = namesOf(intakes);
            Map<String, Double> levelByDivision = levelsWithoutEntrants(league, entrantNames);
            ContractBook contracts = season.economy().contracts();
            List<AcademyTeamSeason> teamSeasons = new ArrayList<>();
            for (LeagueGroup group : league.groups()) {
                double seriesLevel = levelByDivision.get(group.division());
                for (LeagueTeam team : group.teams()) {
                    AcademyTeamSeason teamSeason = teamSeasonOf(team, group.division(), seriesLevel, intakes,
                            contracts);
                    teamSeasons.add(teamSeason);
                }
            }
            return teamSeasons;
        }

        private Set<String> namesOf(AcademyIntakes intakes) {
            Set<String> names = new LinkedHashSet<>();
            for (List<Player> players : intakes.playersByTeam().values()) {
                for (Player player : players) {
                    names.add(player.name());
                }
            }
            return names;
        }

        private Map<String, Double> levelsWithoutEntrants(League league, Set<String> entrantNames) {
            Map<String, DoubleSummaryStatistics> statisticsByDivision = new LinkedHashMap<>();
            for (LeagueGroup group : league.groups()) {
                DoubleSummaryStatistics statistics = statisticsByDivision.computeIfAbsent(group.division(),
                        division -> new DoubleSummaryStatistics());
                addStrengthsOfVeterans(group, entrantNames, statistics);
            }
            Map<String, Double> levelByDivision = new LinkedHashMap<>();
            for (Map.Entry<String, DoubleSummaryStatistics> entry : statisticsByDivision.entrySet()) {
                double level = entry.getValue().getAverage();
                levelByDivision.put(entry.getKey(), level);
            }
            return levelByDivision;
        }

        private void addStrengthsOfVeterans(LeagueGroup group, Set<String> entrantNames,
                DoubleSummaryStatistics statistics) {
            for (LeagueTeam team : group.teams()) {
                for (Player player : team.squad().players()) {
                    if (!entrantNames.contains(player.name())) {
                        double strength = strengthMeter.strengthOf(player);
                        statistics.accept(strength);
                    }
                }
            }
        }

        private AcademyTeamSeason teamSeasonOf(LeagueTeam team, String division, double seriesLevel,
                AcademyIntakes intakes, ContractBook contracts) {
            List<Player> entrants = intakes.playersOf(team.name());
            List<Double> entrantLevels = levelsOf(entrants);
            List<Integer> salaries = salariesOf(team, entrants, contracts);
            Squad squad = team.squad();
            boolean rosterFull = entrants.isEmpty() && rosterRule.isAtMaximum(squad);
            int payroll = contracts.payrollOf(team.playerIds());
            return new AcademyTeamSeason(division, seriesLevel, entrantLevels, rosterFull, salaries, payroll);
        }

        private List<Double> levelsOf(List<Player> entrants) {
            return entrants.stream()
                    .map(strengthMeter::strengthOf)
                    .toList();
        }

        private List<Integer> salariesOf(LeagueTeam team, List<Player> entrants, ContractBook contracts) {
            List<Integer> salaries = new ArrayList<>();
            for (Player entrant : entrants) {
                PlayerId id = team.idOf(entrant.name());
                PlayerContract contract = contracts.contractOf(id)
                        .orElseThrow(() -> new IllegalStateException("the economy has no contract for " + id));
                salaries.add(contract.salaryThousands());
            }
            return salaries;
        }
    }
}
