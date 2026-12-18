package org.tasktelemetry.matchsimulator.calibration.league;

import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.function.LongFunction;

import org.tasktelemetry.matchsimulator.calibration.league.ManagementApprovalReport.UserTeam;
import org.tasktelemetry.matchsimulator.calibration.league.ManagementMessageReport.MessageSeason;
import org.tasktelemetry.matchsimulator.league.generation.LeagueFactory;
import org.tasktelemetry.matchsimulator.league.generation.LeagueProfile;
import org.tasktelemetry.matchsimulator.league.management.ManagementProfile;
import org.tasktelemetry.matchsimulator.league.management.message.LeaderBeatenRule;
import org.tasktelemetry.matchsimulator.league.management.message.ManagementMessage;
import org.tasktelemetry.matchsimulator.league.management.message.ManagementMessageProfile;
import org.tasktelemetry.matchsimulator.league.management.message.ManagementMessageReason;
import org.tasktelemetry.matchsimulator.league.management.message.ManagementMessageSelector;
import org.tasktelemetry.matchsimulator.league.model.CupTie;
import org.tasktelemetry.matchsimulator.league.model.CupTurnResult;
import org.tasktelemetry.matchsimulator.league.model.League;
import org.tasktelemetry.matchsimulator.league.model.Season;
import org.tasktelemetry.matchsimulator.league.simulation.LeagueSimulator;
import org.tasktelemetry.matchsimulator.league.standings.StandingsCalculator;
import org.tasktelemetry.matchsimulator.league.transition.NextSeasonStarter;

public final class ManagementMessageBench {

    private static final String OPTION_PREFIX = "--";
    private static final String SURPRISE_OPTION = "--surprise=";
    private static final String LEAGUE_MILESTONE_OPTION = "--league-milestone=";
    private static final String CUP_MILESTONE_OPTION = "--cup-milestone=";
    private static final int DEFAULT_SEASONS_PER_CHAIN = 10;
    private static final long THIRD_DEFAULT_SEED = 20261210L;

    private final ManagementBenchConfig config;
    private final ManagementMessageProfile messageProfile;
    private final ManagementApprovalBench teamPicker;
    private final LongFunction<League> leagueOfSeed;
    private final LeagueSimulator simulator;
    private final NextSeasonStarter starter;
    private final ManagementMessageSelector selector;

    public ManagementMessageBench(ManagementBenchConfig config, ManagementMessageProfile messageProfile,
            ManagementApprovalBench teamPicker, LongFunction<League> leagueOfSeed, LeagueSimulator simulator,
            NextSeasonStarter starter, ManagementMessageSelector selector) {
        this.config = Objects.requireNonNull(config, "config must not be null");
        this.messageProfile = Objects.requireNonNull(messageProfile, "message profile must not be null");
        this.teamPicker = Objects.requireNonNull(teamPicker, "team picker must not be null");
        this.leagueOfSeed = Objects.requireNonNull(leagueOfSeed, "league of seed must not be null");
        this.simulator = Objects.requireNonNull(simulator, "simulator must not be null");
        this.starter = Objects.requireNonNull(starter, "next season starter must not be null");
        this.selector = Objects.requireNonNull(selector, "selector must not be null");
    }

    public static ManagementMessageBench standard(ManagementBenchConfig config,
            ManagementMessageProfile messageProfile) {
        LeagueProfile leagueProfile = LeagueProfile.defaults();
        LeagueFactory factory = LeagueFactory.standard();
        LongFunction<League> leagueOfSeed = seed -> factory.create(leagueProfile, seed);
        ManagementApprovalBench teamPicker = ManagementApprovalBench.standard(config);
        LeagueSimulator simulator = LeagueSimulator.standard();
        NextSeasonStarter starter = NextSeasonStarter.standard();
        ManagementMessageSelector selector = selectorOf(messageProfile);
        return new ManagementMessageBench(config, messageProfile, teamPicker, leagueOfSeed, simulator, starter,
                selector);
    }

    public static void main(String[] arguments) {
        ManagementBenchConfig config = readConfig(arguments);
        ManagementMessageProfile messageProfile = readMessageProfile(arguments);
        ManagementMessageBench bench = standard(config, messageProfile);
        ManagementMessageReport report = bench.run();
        PrintStream output = new PrintStream(System.out, true, StandardCharsets.UTF_8);
        String text = report.render();
        output.print(text);
    }

    public ManagementMessageReport run() {
        List<MessageSeason> seasons = new ArrayList<>();
        for (long seed : config.seeds()) {
            League league = leagueOfSeed.apply(seed);
            List<MessageSeason> seedSeasons = playChainsOf(seed, league);
            seasons.addAll(seedSeasons);
        }
        return new ManagementMessageReport(messageProfile, config, seasons);
    }

    private List<MessageSeason> playChainsOf(long seed, League league) {
        List<MessageSeason> seasons = new ArrayList<>();
        List<UserTeam> userTeams = teamPicker.userTeamsOf(league);
        for (UserTeam userTeam : userTeams) {
            List<MessageSeason> chainSeasons = playChain(seed, league, userTeam);
            seasons.addAll(chainSeasons);
        }
        return seasons;
    }

    private List<MessageSeason> playChain(long seed, League league, UserTeam userTeam) {
        String userTeamName = userTeam.name();
        League leagueWithUser = league.withUserTeam(userTeamName);
        Season season = Season.started(leagueWithUser);
        List<MessageSeason> seasons = new ArrayList<>();
        for (int seasonNumber = 1; seasonNumber <= config.seasonsPerChain(); seasonNumber++) {
            Map<ManagementMessageReason, Integer> reasons = playSeason(season, userTeamName);
            MessageSeason played = new MessageSeason(seed, userTeam, seasonNumber, reasons);
            seasons.add(played);
            season = starter.startNextSeason(season);
        }
        return seasons;
    }

    private Map<ManagementMessageReason, Integer> playSeason(Season season, String userTeamName) {
        Map<ManagementMessageReason, Integer> counts = new EnumMap<>(ManagementMessageReason.class);
        while (!season.isOver()) {
            int turnsBefore = season.cup().closedTurns().size();
            simulator.simulateRound(season);
            Optional<ManagementMessage> message = messageAfterTheRound(season, turnsBefore, userTeamName);
            if (message.isPresent()) {
                ManagementMessageReason reason = message.get().reason();
                counts.merge(reason, 1, Integer::sum);
            }
        }
        return counts;
    }

    private Optional<ManagementMessage> messageAfterTheRound(Season season, int turnsBefore, String userTeamName) {
        int turnsAfter = season.cup().closedTurns().size();
        boolean turnClosed = turnsAfter > turnsBefore;
        if (turnClosed && userPlaysTheLastClosedTurn(season, userTeamName)) {
            return selector.afterCupTurn(season);
        }
        return selector.afterRound(season);
    }

    private boolean userPlaysTheLastClosedTurn(Season season, String userTeamName) {
        List<CupTurnResult> closedTurns = season.cup().closedTurns();
        CupTurnResult lastTurn = closedTurns.getLast();
        return lastTurn.ties().stream()
                .anyMatch(tie -> isPlayedBy(tie, userTeamName));
    }

    private boolean isPlayedBy(CupTie tie, String team) {
        return tie.home().equals(team) || tie.away().equals(team);
    }

    private static ManagementMessageSelector selectorOf(ManagementMessageProfile messageProfile) {
        ManagementProfile managementProfile = ManagementProfile.defaults();
        StandingsCalculator standingsCalculator = new StandingsCalculator();
        LeaderBeatenRule leaderRule = new LeaderBeatenRule(standingsCalculator, messageProfile);
        return new ManagementMessageSelector(managementProfile, messageProfile, leaderRule);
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

    private static ManagementMessageProfile readMessageProfile(String[] arguments) {
        ManagementMessageProfile defaults = ManagementMessageProfile.defaults();
        double surprise = optionValue(arguments, SURPRISE_OPTION, defaults.matchMinSurprise());
        double leagueFactor = optionValue(arguments, LEAGUE_MILESTONE_OPTION, defaults.leagueMilestoneMinFactor());
        double cupFactor = optionValue(arguments, CUP_MILESTONE_OPTION, defaults.cupMilestoneMinFactor());
        int leaderMinGap = defaults.leaderMinGap();
        int leaderMinRounds = defaults.leaderMinRounds();
        return new ManagementMessageProfile(surprise, leagueFactor, cupFactor, leaderMinGap, leaderMinRounds);
    }

    private static double optionValue(String[] arguments, String option, double defaultValue) {
        for (String argument : arguments) {
            if (argument.startsWith(option)) {
                int valueStart = option.length();
                String value = argument.substring(valueStart);
                return Double.parseDouble(value);
            }
        }
        return defaultValue;
    }
}
