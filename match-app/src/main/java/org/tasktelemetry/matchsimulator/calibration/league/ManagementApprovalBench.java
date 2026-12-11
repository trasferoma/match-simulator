package org.tasktelemetry.matchsimulator.calibration.league;

import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.IntSummaryStatistics;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.LongFunction;

import org.tasktelemetry.matchsimulator.calibration.league.ManagementApprovalReport.ExpectedScore;
import org.tasktelemetry.matchsimulator.calibration.league.ManagementApprovalReport.SeasonLeaders;
import org.tasktelemetry.matchsimulator.calibration.league.ManagementApprovalReport.SeasonRow;
import org.tasktelemetry.matchsimulator.calibration.league.ManagementApprovalReport.UserCostComparison;
import org.tasktelemetry.matchsimulator.calibration.league.ManagementApprovalReport.UserTeam;
import org.tasktelemetry.matchsimulator.calibration.league.ManagementApprovalReport.UserTeamStrength;
import org.tasktelemetry.matchsimulator.coach.squad.Squad;
import org.tasktelemetry.matchsimulator.league.generation.LeagueFactory;
import org.tasktelemetry.matchsimulator.league.generation.LeagueProfile;
import org.tasktelemetry.matchsimulator.league.leaders.GoalkeeperRow;
import org.tasktelemetry.matchsimulator.league.leaders.GroupPodium;
import org.tasktelemetry.matchsimulator.league.leaders.PodiumSelector;
import org.tasktelemetry.matchsimulator.league.leaders.ScorerRow;
import org.tasktelemetry.matchsimulator.league.leaders.SeasonPodiums;
import org.tasktelemetry.matchsimulator.league.management.ApprovalChange;
import org.tasktelemetry.matchsimulator.league.management.ApprovalReason;
import org.tasktelemetry.matchsimulator.league.management.ExpectedResultModel;
import org.tasktelemetry.matchsimulator.league.management.ManagementApproval;
import org.tasktelemetry.matchsimulator.league.management.SquadStrengthMeter;
import org.tasktelemetry.matchsimulator.league.model.League;
import org.tasktelemetry.matchsimulator.league.model.LeagueGroup;
import org.tasktelemetry.matchsimulator.league.model.LeagueTeam;
import org.tasktelemetry.matchsimulator.league.model.Season;
import org.tasktelemetry.matchsimulator.league.simulation.LeagueSimulator;
import org.tasktelemetry.matchsimulator.league.tally.TallyLedger;
import org.tasktelemetry.matchsimulator.league.transition.NextSeasonStarter;

public final class ManagementApprovalBench {

    private static final double NANOS_PER_MILLI = 1_000_000.0;
    private static final Set<ApprovalReason> LEADERS_REASONS = EnumSet.of(ApprovalReason.SCORERS_WINNER,
            ApprovalReason.SCORERS_PODIUM, ApprovalReason.GOALKEEPERS_WINNER, ApprovalReason.GOALKEEPERS_PODIUM);

    private final ManagementBenchConfig config;
    private final LongFunction<League> leagueOfSeed;
    private final LeagueSimulator simulator;
    private final NextSeasonStarter starter;
    private final SquadStrengthMeter strengthMeter;
    private final ExpectedResultModel expectedResultModel;
    private final ManagementObjectivesMeasurer objectivesMeasurer;
    private final PodiumSelector podiumSelector = PodiumSelector.standard();

    public ManagementApprovalBench(ManagementBenchConfig config, LongFunction<League> leagueOfSeed,
            LeagueSimulator simulator, NextSeasonStarter starter, SquadStrengthMeter strengthMeter,
            ExpectedResultModel expectedResultModel, ManagementObjectivesMeasurer objectivesMeasurer) {
        this.config = Objects.requireNonNull(config, "config must not be null");
        this.leagueOfSeed = Objects.requireNonNull(leagueOfSeed, "league of seed must not be null");
        this.simulator = Objects.requireNonNull(simulator, "simulator must not be null");
        this.starter = Objects.requireNonNull(starter, "next season starter must not be null");
        this.strengthMeter = Objects.requireNonNull(strengthMeter, "strength meter must not be null");
        this.expectedResultModel = Objects.requireNonNull(expectedResultModel,
                "expected result model must not be null");
        this.objectivesMeasurer = Objects.requireNonNull(objectivesMeasurer,
                "objectives measurer must not be null");
    }

    public static ManagementApprovalBench standard(ManagementBenchConfig config) {
        LeagueProfile profile = LeagueProfile.defaults();
        return standard(config, profile);
    }

    public static ManagementApprovalBench standard(ManagementBenchConfig config, LeagueProfile profile) {
        LeagueFactory factory = LeagueFactory.standard();
        LongFunction<League> leagueOfSeed = seed -> factory.create(profile, seed);
        LeagueSimulator simulator = LeagueSimulator.standard();
        NextSeasonStarter starter = NextSeasonStarter.standard();
        SquadStrengthMeter strengthMeter = new SquadStrengthMeter();
        ExpectedResultModel expectedResultModel = ExpectedResultModel.standard();
        ManagementObjectivesMeasurer objectivesMeasurer = ManagementObjectivesMeasurer.standard();
        return new ManagementApprovalBench(config, leagueOfSeed, simulator, starter, strengthMeter,
                expectedResultModel, objectivesMeasurer);
    }

    public static void main(String[] arguments) {
        ManagementBenchConfig config = readConfig(arguments);
        ManagementApprovalBench bench = standard(config);
        ManagementApprovalReport report = bench.run();
        PrintStream output = new PrintStream(System.out, true, StandardCharsets.UTF_8);
        String text = report.render();
        output.print(text);
    }

    public ManagementApprovalReport run() {
        List<SeasonRow> rows = new ArrayList<>();
        List<ExpectedScore> expectedScores = new ArrayList<>();
        List<GroupObjectives> leagueObjectives = new ArrayList<>();
        for (long seed : config.seeds()) {
            League league = leagueOfSeed.apply(seed);
            List<SeasonRow> seedRows = playChainsOf(seed, league);
            rows.addAll(seedRows);
            ExpectedScore expectedScore = expectedScoreOf(seed, league);
            expectedScores.add(expectedScore);
            List<GroupObjectives> seedObjectives = measureObjectivesOfTheWholeLeague(seed, league);
            leagueObjectives.addAll(seedObjectives);
        }
        UserCostComparison cost = measureUserCost();
        return new ManagementApprovalReport(rows, expectedScores, leagueObjectives, cost);
    }

    public List<UserTeam> userTeamsOf(League league) {
        List<Squad> strongestFirst = squadsOfFirstGroupStrongestFirst(league);
        int lastIndex = strongestFirst.size() - 1;
        int middleIndex = strongestFirst.size() / 2;
        Squad strongest = strongestFirst.get(0);
        Squad medium = strongestFirst.get(middleIndex);
        Squad weakest = strongestFirst.get(lastIndex);
        String strongestName = strongest.name();
        String mediumName = medium.name();
        String weakestName = weakest.name();
        UserTeam strongestTeam = new UserTeam(UserTeamStrength.STRONGEST, strongestName);
        UserTeam mediumTeam = new UserTeam(UserTeamStrength.MEDIUM, mediumName);
        UserTeam weakestTeam = new UserTeam(UserTeamStrength.WEAKEST, weakestName);
        return List.of(strongestTeam, mediumTeam, weakestTeam);
    }

    private List<SeasonRow> playChainsOf(long seed, League league) {
        List<SeasonRow> rows = new ArrayList<>();
        List<UserTeam> userTeams = userTeamsOf(league);
        for (UserTeam userTeam : userTeams) {
            List<SeasonRow> chainRows = playChain(seed, league, userTeam);
            rows.addAll(chainRows);
        }
        return rows;
    }

    private List<SeasonRow> playChain(long seed, League league, UserTeam userTeam) {
        String userTeamName = userTeam.name();
        League leagueWithUser = league.withUserTeam(userTeamName);
        Season season = Season.started(leagueWithUser);
        List<SeasonRow> rows = new ArrayList<>();
        for (int seasonNumber = 1; seasonNumber <= config.seasonsPerChain(); seasonNumber++) {
            PlayedSeason played = playSeason(season);
            SeasonObjectivesOutcome objectives = measureObjectives(season, userTeamName);
            SeasonLeaders leaders = measureLeaders(season, userTeamName, played);
            Season nextSeason = startNextSeason(season);
            boolean confirmationApplied = startedWithConfirmation(nextSeason);
            SeasonRow row = rowOf(seed, userTeam, seasonNumber, played, objectives, confirmationApplied, leaders);
            rows.add(row);
            season = nextSeason;
        }
        return rows;
    }

    private PlayedSeason playSeason(Season season) {
        List<ManagementApproval> snapshots = new ArrayList<>();
        int roundsWithCupTurn = 0;
        while (!season.isOver()) {
            int turnsBefore = season.cup().closedTurns().size();
            simulator.simulateRound(season);
            int turnsAfter = season.cup().closedTurns().size();
            if (turnsAfter > turnsBefore) {
                roundsWithCupTurn++;
            }
            ManagementApproval approval = season.managementApproval();
            snapshots.add(approval);
        }
        return new PlayedSeason(snapshots, roundsWithCupTurn);
    }

    private SeasonObjectivesOutcome measureObjectives(Season finished, String userTeamName) {
        return objectivesMeasurer.outcomeOf(finished, userTeamName);
    }

    private SeasonLeaders measureLeaders(Season finished, String userTeamName, PlayedSeason played) {
        SeasonPodiums podiums = selectPodiums(finished);
        GroupPodium userPodium = podiumOfTheUserGroup(finished.league(), podiums, userTeamName);
        List<Integer> userScorerPositions = userScorerPositions(userPodium, userTeamName);
        List<Integer> userGoalkeeperPositions = userGoalkeeperPositions(userPodium, userTeamName);
        int bonusTenths = leadersBonusTenths(played.snapshots());
        List<Integer> topScorerGoals = topScorerGoalsOf(podiums);
        List<Integer> bestGoalkeeperValues = bestGoalkeeperValuesOf(podiums);
        return new SeasonLeaders(userScorerPositions, userGoalkeeperPositions, bonusTenths, topScorerGoals,
                bestGoalkeeperValues);
    }

    private SeasonPodiums selectPodiums(Season finished) {
        League league = finished.league();
        TallyLedger ledger = finished.tallies();
        int closedRounds = finished.closedRoundCount();
        return podiumSelector.select(league, ledger, closedRounds);
    }

    private GroupPodium podiumOfTheUserGroup(League league, SeasonPodiums podiums, String userTeamName) {
        LeagueGroup userGroup = league.groups().stream()
                .filter(group -> group.teamNames().contains(userTeamName))
                .findFirst()
                .orElseThrow(() -> new IllegalStateException("user team not in the league: " + userTeamName));
        return podiums.podiumOf(userGroup.division(), userGroup.index())
                .orElseThrow(() -> new IllegalStateException("no podium for the group of " + userTeamName));
    }

    private List<Integer> userScorerPositions(GroupPodium podium, String userTeamName) {
        return podium.scorers().stream()
                .filter(row -> row.player().teamName().equals(userTeamName))
                .map(ScorerRow::position)
                .toList();
    }

    private List<Integer> userGoalkeeperPositions(GroupPodium podium, String userTeamName) {
        return podium.goalkeepers().stream()
                .filter(row -> row.player().teamName().equals(userTeamName))
                .map(GoalkeeperRow::position)
                .toList();
    }

    private int leadersBonusTenths(List<ManagementApproval> snapshots) {
        return snapshots.stream()
                .flatMap(snapshot -> snapshot.lastClosingChanges().stream())
                .filter(change -> LEADERS_REASONS.contains(change.reason()))
                .mapToInt(ApprovalChange::deltaTenths)
                .sum();
    }

    private List<Integer> topScorerGoalsOf(SeasonPodiums podiums) {
        return podiums.groups().stream()
                .flatMap(group -> group.scorers().stream().limit(1))
                .map(ScorerRow::goals)
                .toList();
    }

    private List<Integer> bestGoalkeeperValuesOf(SeasonPodiums podiums) {
        return podiums.groups().stream()
                .flatMap(group -> group.goalkeepers().stream().limit(1))
                .map(GoalkeeperRow::concededPer90Hundredths)
                .toList();
    }

    private List<GroupObjectives> measureObjectivesOfTheWholeLeague(long seed, League league) {
        return objectivesMeasurer.objectivesOfEveryTeam(seed, league);
    }

    private Season startNextSeason(Season finished) {
        return starter.startNextSeason(finished);
    }

    private boolean startedWithConfirmation(Season season) {
        return season.managementApproval().lastClosingChanges().stream()
                .anyMatch(change -> change.reason() == ApprovalReason.SEASON_CONFIRMATION);
    }

    private SeasonRow rowOf(long seed, UserTeam userTeam, int seasonNumber, PlayedSeason played,
            SeasonObjectivesOutcome objectives, boolean confirmationApplied, SeasonLeaders leaders) {
        List<ManagementApproval> snapshots = played.snapshots();
        int lastIndex = snapshots.size() - 1;
        ManagementApproval last = snapshots.get(lastIndex);
        int finalTenths = last.valueTenths();
        IntSummaryStatistics values = snapshots.stream()
                .mapToInt(ManagementApproval::valueTenths)
                .summaryStatistics();
        Map<ApprovalReason, Integer> reasons = countReasons(snapshots);
        int minimumTenths = values.getMin();
        int maximumTenths = values.getMax();
        int roundCount = snapshots.size();
        int roundsWithCupTurn = played.roundsWithCupTurn();
        return new SeasonRow(seed, userTeam, seasonNumber, finalTenths, minimumTenths, maximumTenths, reasons,
                roundsWithCupTurn, roundCount, objectives, confirmationApplied, leaders);
    }

    private Map<ApprovalReason, Integer> countReasons(List<ManagementApproval> snapshots) {
        Map<ApprovalReason, Integer> counts = new EnumMap<>(ApprovalReason.class);
        for (ManagementApproval snapshot : snapshots) {
            for (ApprovalChange change : snapshot.lastClosingChanges()) {
                ApprovalReason reason = change.reason();
                counts.merge(reason, 1, Integer::sum);
            }
        }
        return counts;
    }

    private ExpectedScore expectedScoreOf(long seed, League league) {
        List<Squad> strongestFirst = squadsOfFirstGroupStrongestFirst(league);
        Squad strongest = strongestFirst.get(0);
        int lastIndex = strongestFirst.size() - 1;
        Squad weakest = strongestFirst.get(lastIndex);
        double strongestStrength = strengthMeter.strengthOf(strongest);
        double weakestStrength = strengthMeter.strengthOf(weakest);
        double atHome = expectedResultModel.expectedScore(strongestStrength, weakestStrength, true);
        double away = expectedResultModel.expectedScore(strongestStrength, weakestStrength, false);
        double average = (atHome + away) / 2;
        return new ExpectedScore(seed, average);
    }

    private List<Squad> squadsOfFirstGroupStrongestFirst(League league) {
        List<LeagueTeam> teams = league.groups().get(0).teams();
        List<Squad> squads = teams.stream()
                .map(LeagueTeam::squad)
                .toList();
        return strengthMeter.strongestFirst(squads);
    }

    private UserCostComparison measureUserCost() {
        long timingSeed = config.seeds().get(0);
        League league = leagueOfSeed.apply(timingSeed);
        List<UserTeam> userTeams = userTeamsOf(league);
        UserTeam mediumTeam = userTeams.get(1);
        String mediumName = mediumTeam.name();
        League leagueWithUser = league.withUserTeam(mediumName);
        warmUp(league);
        warmUp(leagueWithUser);
        int repetitions = LeagueTimingBench.REPETITIONS;
        long withoutUserNanos = 0;
        long withUserNanos = 0;
        for (int repetition = 1; repetition <= repetitions; repetition++) {
            withoutUserNanos += timeSeason(league);
            withUserNanos += timeSeason(leagueWithUser);
        }
        double withoutUserMillis = withoutUserNanos / NANOS_PER_MILLI / repetitions;
        double withUserMillis = withUserNanos / NANOS_PER_MILLI / repetitions;
        return new UserCostComparison(withoutUserMillis, withUserMillis, repetitions);
    }

    private void warmUp(League league) {
        int seasonRounds = league.groups().get(0).calendar().roundCount();
        int rounds = Math.min(LeagueTimingBench.WARM_UP_ROUNDS, seasonRounds);
        Season season = Season.started(league);
        for (int round = 1; round <= rounds; round++) {
            simulator.simulateRound(season);
        }
    }

    private long timeSeason(League league) {
        Season season = Season.started(league);
        long startedAt = System.nanoTime();
        simulator.simulateSeason(season);
        return System.nanoTime() - startedAt;
    }

    private record PlayedSeason(List<ManagementApproval> snapshots, int roundsWithCupTurn) {
    }

    private static ManagementBenchConfig readConfig(String[] arguments) {
        ManagementBenchConfig defaults = ManagementBenchConfig.defaults();
        int seasonsPerChain = arguments.length > 0 ? Integer.parseInt(arguments[0]) : defaults.seasonsPerChain();
        List<Long> seeds = arguments.length > 1 ? seedsFrom(arguments) : defaults.seeds();
        return new ManagementBenchConfig(seasonsPerChain, seeds);
    }

    private static List<Long> seedsFrom(String[] arguments) {
        List<Long> seeds = new ArrayList<>();
        for (int index = 1; index < arguments.length; index++) {
            long seed = Long.parseLong(arguments[index]);
            seeds.add(seed);
        }
        return seeds;
    }
}
