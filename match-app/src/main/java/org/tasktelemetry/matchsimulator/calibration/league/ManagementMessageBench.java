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
import org.tasktelemetry.matchsimulator.league.management.message.ApprovalLevelClassifier;
import org.tasktelemetry.matchsimulator.league.management.message.ApprovalSwingRule;
import org.tasktelemetry.matchsimulator.league.management.message.ClosingSwingProfile;
import org.tasktelemetry.matchsimulator.league.management.message.LeaderBeatenRule;
import org.tasktelemetry.matchsimulator.league.management.message.LeagueTitleRule;
import org.tasktelemetry.matchsimulator.league.management.message.ManagementMessage;
import org.tasktelemetry.matchsimulator.league.management.message.ManagementMessageProfile;
import org.tasktelemetry.matchsimulator.league.management.message.ManagementMessageReason;
import org.tasktelemetry.matchsimulator.league.management.message.ManagementMessageSelector;
import org.tasktelemetry.matchsimulator.league.management.message.PositionUpsetProfile;
import org.tasktelemetry.matchsimulator.league.management.message.PositionUpsetRule;
import org.tasktelemetry.matchsimulator.league.model.CupTie;
import org.tasktelemetry.matchsimulator.league.model.CupTurnResult;
import org.tasktelemetry.matchsimulator.league.model.League;
import org.tasktelemetry.matchsimulator.league.model.Season;
import org.tasktelemetry.matchsimulator.league.simulation.LeagueSimulator;
import org.tasktelemetry.matchsimulator.league.standings.StandingsCalculator;
import org.tasktelemetry.matchsimulator.league.transition.NextSeasonStarter;

public final class ManagementMessageBench {

    private static final String OPTION_PREFIX = "--";
    private static final String CUP_SURPRISE_OPTION = "--cup-surprise=";
    private static final String LEAGUE_MILESTONE_OPTION = "--league-milestone=";
    private static final String CUP_MILESTONE_OPTION = "--cup-milestone=";
    private static final String SWING_OPTION = "--swing=";
    private static final String POSITION_GAP_OPTION = "--position-gap=";
    private static final String POSITION_ROUNDS_OPTION = "--position-rounds=";
    private static final String LIST_SEPARATOR = ",";
    private static final double TENTHS_PER_POINT = 10.0;
    private static final int DEFAULT_SEASONS_PER_CHAIN = 10;
    private static final long THIRD_DEFAULT_SEED = 20261210L;

    private final ManagementBenchConfig config;
    private final ManagementMessageProfile messageProfile;
    private final ManagementApprovalBench teamPicker;
    private final LongFunction<League> leagueOfSeed;
    private final LeagueSimulator simulator;
    private final NextSeasonStarter starter;
    private final List<ThresholdSelector> selectors;

    public ManagementMessageBench(ManagementBenchConfig config, ManagementMessageProfile messageProfile,
            ManagementApprovalBench teamPicker, LongFunction<League> leagueOfSeed, LeagueSimulator simulator,
            NextSeasonStarter starter, List<ThresholdSelector> selectors) {
        this.config = Objects.requireNonNull(config, "config must not be null");
        this.messageProfile = Objects.requireNonNull(messageProfile, "message profile must not be null");
        this.teamPicker = Objects.requireNonNull(teamPicker, "team picker must not be null");
        this.leagueOfSeed = Objects.requireNonNull(leagueOfSeed, "league of seed must not be null");
        this.simulator = Objects.requireNonNull(simulator, "simulator must not be null");
        this.starter = Objects.requireNonNull(starter, "next season starter must not be null");
        Objects.requireNonNull(selectors, "selectors must not be null");
        this.selectors = List.copyOf(selectors);
    }

    public static ManagementMessageBench standard(ManagementBenchConfig config,
            ManagementMessageProfile messageProfile, List<Integer> swingMinTenths) {
        LeagueProfile leagueProfile = LeagueProfile.defaults();
        LeagueFactory factory = LeagueFactory.standard();
        LongFunction<League> leagueOfSeed = seed -> factory.create(leagueProfile, seed);
        ManagementApprovalBench teamPicker = ManagementApprovalBench.standard(config);
        LeagueSimulator simulator = LeagueSimulator.standard();
        NextSeasonStarter starter = NextSeasonStarter.standard();
        List<ThresholdSelector> selectors = selectorsOf(messageProfile, swingMinTenths);
        return new ManagementMessageBench(config, messageProfile, teamPicker, leagueOfSeed, simulator, starter,
                selectors);
    }

    public static void main(String[] arguments) {
        ManagementBenchConfig config = readConfig(arguments);
        ManagementMessageProfile messageProfile = readMessageProfile(arguments);
        List<Integer> swingMinTenths = readSwingMinTenths(arguments);
        ManagementMessageBench bench = standard(config, messageProfile, swingMinTenths);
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
        List<Integer> swingMinTenths = swingMinTenthsOfSelectors();
        return new ManagementMessageReport(messageProfile, config, swingMinTenths, seasons);
    }

    private List<Integer> swingMinTenthsOfSelectors() {
        return selectors.stream()
                .map(ThresholdSelector::minTenths)
                .toList();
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
            List<SeasonTally> tallies = playSeason(season, userTeamName);
            for (SeasonTally tally : tallies) {
                MessageSeason played = tally.toSeason(seed, userTeam, seasonNumber);
                seasons.add(played);
            }
            season = starter.startNextSeason(season);
        }
        return seasons;
    }

    private List<SeasonTally> playSeason(Season season, String userTeamName) {
        List<SeasonTally> tallies = new ArrayList<>();
        for (ThresholdSelector threshold : selectors) {
            tallies.add(new SeasonTally(threshold.minTenths()));
        }
        while (!season.isOver()) {
            int turnsBefore = season.cup().closedTurns().size();
            simulator.simulateRound(season);
            boolean userClosedCupTurn = userClosedACupTurn(season, turnsBefore, userTeamName);
            for (int index = 0; index < selectors.size(); index++) {
                ManagementMessageSelector selector = selectors.get(index).selector();
                Optional<ManagementMessage> message = messageAfterTheRound(selector, season, userClosedCupTurn);
                SeasonTally tally = tallies.get(index);
                tally.count(message, userClosedCupTurn);
            }
        }
        return tallies;
    }

    private boolean userClosedACupTurn(Season season, int turnsBefore, String userTeamName) {
        int turnsAfter = season.cup().closedTurns().size();
        boolean turnClosed = turnsAfter > turnsBefore;
        return turnClosed && userPlaysTheLastClosedTurn(season, userTeamName);
    }

    private Optional<ManagementMessage> messageAfterTheRound(ManagementMessageSelector selector, Season season,
            boolean userClosedCupTurn) {
        if (userClosedCupTurn) {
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

    private static List<ThresholdSelector> selectorsOf(ManagementMessageProfile messageProfile,
            List<Integer> swingMinTenths) {
        List<ThresholdSelector> selectors = new ArrayList<>();
        for (int minTenths : swingMinTenths) {
            ThresholdSelector selector = selectorOf(messageProfile, minTenths);
            selectors.add(selector);
        }
        return selectors;
    }

    private static ThresholdSelector selectorOf(ManagementMessageProfile baseProfile, int minTenths) {
        ClosingSwingProfile baseSwing = baseProfile.swing();
        ClosingSwingProfile swing = new ClosingSwingProfile(minTenths, baseSwing.firstMediumBand(),
                baseSwing.firstHighBand());
        ManagementMessageProfile messageProfile = new ManagementMessageProfile(baseProfile.cupTieMinSurprise(),
                baseProfile.leagueMilestoneMinFactor(), baseProfile.cupMilestoneMinFactor(),
                baseProfile.leaderMinGap(), baseProfile.leaderMinRounds(), swing, baseProfile.positionUpset());
        ManagementProfile managementProfile = ManagementProfile.defaults();
        StandingsCalculator standingsCalculator = new StandingsCalculator();
        ApprovalLevelClassifier classifier = new ApprovalLevelClassifier(managementProfile, swing);
        LeagueTitleRule titleRule = new LeagueTitleRule(standingsCalculator);
        LeaderBeatenRule leaderRule = new LeaderBeatenRule(standingsCalculator, messageProfile);
        PositionUpsetRule positionRule = new PositionUpsetRule(standingsCalculator, classifier, messageProfile);
        ApprovalSwingRule swingRule = new ApprovalSwingRule(classifier, messageProfile);
        ManagementMessageSelector selector = new ManagementMessageSelector(managementProfile, messageProfile,
                titleRule, leaderRule, positionRule, swingRule);
        return new ThresholdSelector(minTenths, selector);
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
        PositionUpsetProfile positionDefaults = defaults.positionUpset();
        double cupSurprise = optionValue(arguments, CUP_SURPRISE_OPTION, defaults.cupTieMinSurprise());
        double leagueFactor = optionValue(arguments, LEAGUE_MILESTONE_OPTION, defaults.leagueMilestoneMinFactor());
        double cupFactor = optionValue(arguments, CUP_MILESTONE_OPTION, defaults.cupMilestoneMinFactor());
        int positionGap = optionIntValue(arguments, POSITION_GAP_OPTION, positionDefaults.minGap());
        int positionRounds = optionIntValue(arguments, POSITION_ROUNDS_OPTION, positionDefaults.minRounds());
        PositionUpsetProfile positionUpset = new PositionUpsetProfile(positionGap, positionRounds);
        ClosingSwingProfile swing = ClosingSwingProfile.defaults();
        return new ManagementMessageProfile(cupSurprise, leagueFactor, cupFactor, defaults.leaderMinGap(),
                defaults.leaderMinRounds(), swing, positionUpset);
    }

    private static List<Integer> readSwingMinTenths(String[] arguments) {
        Optional<String> swingText = optionText(arguments, SWING_OPTION);
        List<Integer> minTenths = new ArrayList<>();
        if (swingText.isEmpty()) {
            ClosingSwingProfile swing = ClosingSwingProfile.defaults();
            minTenths.add(swing.minTenths());
            return minTenths;
        }
        String[] pointsTexts = swingText.get().split(LIST_SEPARATOR);
        for (String pointsText : pointsTexts) {
            String trimmedPointsText = pointsText.trim();
            double points = Double.parseDouble(trimmedPointsText);
            int tenths = (int) Math.round(points * TENTHS_PER_POINT);
            if (!minTenths.contains(tenths)) {
                minTenths.add(tenths);
            }
        }
        return minTenths;
    }

    private static double optionValue(String[] arguments, String option, double defaultValue) {
        Optional<String> value = optionText(arguments, option);
        return value.map(Double::parseDouble).orElse(defaultValue);
    }

    private static int optionIntValue(String[] arguments, String option, int defaultValue) {
        Optional<String> value = optionText(arguments, option);
        return value.map(Integer::parseInt).orElse(defaultValue);
    }

    private static Optional<String> optionText(String[] arguments, String option) {
        for (String argument : arguments) {
            if (argument.startsWith(option)) {
                int valueStart = option.length();
                String value = argument.substring(valueStart);
                return Optional.of(value);
            }
        }
        return Optional.empty();
    }

    public record ThresholdSelector(int minTenths, ManagementMessageSelector selector) {

        public ThresholdSelector {
            Objects.requireNonNull(selector, "selector must not be null");
        }
    }

    private static final class SeasonTally {

        private final int swingMinTenths;
        private final Map<ManagementMessageReason, Integer> reasons = new EnumMap<>(ManagementMessageReason.class);
        private int cupTurnMessages;

        private SeasonTally(int swingMinTenths) {
            this.swingMinTenths = swingMinTenths;
        }

        private void count(Optional<ManagementMessage> message, boolean afterCupTurn) {
            if (message.isEmpty()) {
                return;
            }
            ManagementMessageReason reason = message.get().reason();
            reasons.merge(reason, 1, Integer::sum);
            if (afterCupTurn) {
                cupTurnMessages++;
            }
        }

        private MessageSeason toSeason(long seed, UserTeam userTeam, int seasonNumber) {
            return new MessageSeason(seed, userTeam, seasonNumber, swingMinTenths, reasons, cupTurnMessages);
        }
    }
}
