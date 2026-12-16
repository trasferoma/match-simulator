package org.tasktelemetry.matchsimulator.calibration.league;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.OptionalInt;
import java.util.function.IntFunction;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;
import org.tasktelemetry.matchsimulator.calibration.SmallLeagueProfile;
import org.tasktelemetry.matchsimulator.calibration.league.ManagementApprovalReport.ExpectedScore;
import org.tasktelemetry.matchsimulator.calibration.league.ManagementApprovalReport.SeasonLeaders;
import org.tasktelemetry.matchsimulator.calibration.league.ManagementApprovalReport.SeasonRow;
import org.tasktelemetry.matchsimulator.calibration.league.ManagementApprovalReport.UserTeam;
import org.tasktelemetry.matchsimulator.calibration.league.ManagementApprovalReport.UserCostComparison;
import org.tasktelemetry.matchsimulator.calibration.league.ManagementApprovalReport.UserTeamStrength;
import org.tasktelemetry.matchsimulator.calibration.league.ManagementApprovalReport.ValueDistribution;
import org.tasktelemetry.matchsimulator.coach.squad.Squad;
import org.tasktelemetry.matchsimulator.league.calendar.CalendarBuilder;
import org.tasktelemetry.matchsimulator.league.generation.LeagueFactory;
import org.tasktelemetry.matchsimulator.league.management.CupObjective;
import org.tasktelemetry.matchsimulator.league.management.CupObjectiveRule;
import org.tasktelemetry.matchsimulator.league.management.LeadersImpactProfile;
import org.tasktelemetry.matchsimulator.league.management.ManagementProfile;
import org.tasktelemetry.matchsimulator.league.management.SeasonObjective;
import org.tasktelemetry.matchsimulator.league.management.SeasonObjectiveRule;
import org.tasktelemetry.matchsimulator.league.management.SquadStrengthMeter;
import org.tasktelemetry.matchsimulator.league.model.Cup;
import org.tasktelemetry.matchsimulator.league.model.League;
import org.tasktelemetry.matchsimulator.league.model.LeagueGroup;
import org.tasktelemetry.matchsimulator.league.model.LeagueTeam;
import org.tasktelemetry.matchsimulator.league.model.Season;
import org.tasktelemetry.matchsimulator.league.model.SeasonCalendar;

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class ManagementApprovalBenchTest {

    private static final int SEASONS = 2;
    private static final int USER_TEAMS_PER_SEED = 3;
    private static final SeasonLeaders NO_LEADERS = new SeasonLeaders(List.of(), List.of(), 0, List.of(), List.of());

    private final ManagementBenchConfig smallConfig = new ManagementBenchConfig(SEASONS, List.of(1L, 2L));

    private ManagementApprovalReport report;

    @BeforeAll
    void playTheSmallChains() {
        report = run(smallConfig);
    }

    @Test
    void theReportHasARowForEveryUserTeamAndEverySeasonOfEverySeed() {
        int expectedRows = smallConfig.seeds().size() * USER_TEAMS_PER_SEED * SEASONS;

        assertThat(report.rows()).hasSize(expectedRows);
        for (long seed : smallConfig.seeds()) {
            for (UserTeamStrength strength : UserTeamStrength.values()) {
                List<Integer> seasonNumbers = report.rows().stream()
                        .filter(row -> row.seed() == seed && row.userTeam().strength() == strength)
                        .map(SeasonRow::seasonNumber)
                        .toList();
                assertThat(seasonNumbers).containsExactly(1, 2);
            }
        }
    }

    @Test
    void everyValueStaysInsideTheApprovalScale() {
        int minimum = ManagementProfile.defaults().scale().minimumTenths();
        int maximum = ManagementProfile.defaults().scale().maximumTenths();

        for (SeasonRow row : report.rows()) {
            assertThat(row.finalTenths()).isBetween(row.minimumTenths(), row.maximumTenths());
            assertThat(row.minimumTenths()).isGreaterThanOrEqualTo(minimum);
            assertThat(row.maximumTenths()).isLessThanOrEqualTo(maximum);
        }
    }

    @Test
    void everySeasonCountsTheReasonsOfItsRounds() {
        for (SeasonRow row : report.rows()) {
            int counted = row.reasons().values().stream()
                    .mapToInt(Integer::intValue)
                    .sum();
            assertThat(counted).isPositive();
        }
    }

    @Test
    void everySeasonWithACupCountsTheRoundsWhereAReasonCouldBeLost() {
        for (SeasonRow row : report.rows()) {
            assertThat(row.roundsWithCupTurn()).isPositive();
            assertThat(row.roundsWithCupTurn()).isLessThanOrEqualTo(row.roundCount());
        }
    }

    @Test
    void theUserTeamsAreTheStrongestTheMediumAndTheWeakestOfTheFirstGroup() {
        League league = LeagueFactory.standard().create(SmallLeagueProfile.create(), 1L);
        List<LeagueTeam> firstGroup = league.groups().get(0).teams();
        List<Squad> squads = firstGroup.stream()
                .map(LeagueTeam::squad)
                .toList();
        List<Squad> strongestFirst = new SquadStrengthMeter().strongestFirst(squads);

        List<UserTeam> userTeams = bench(smallConfig).userTeamsOf(league);

        assertThat(userTeams).extracting(UserTeam::strength)
                .containsExactly(UserTeamStrength.STRONGEST, UserTeamStrength.MEDIUM, UserTeamStrength.WEAKEST);
        assertThat(userTeams.get(0).name()).isEqualTo(strongestFirst.get(0).name());
        assertThat(userTeams.get(1).name()).isEqualTo(strongestFirst.get(strongestFirst.size() / 2).name());
        assertThat(userTeams.get(2).name()).isEqualTo(strongestFirst.get(strongestFirst.size() - 1).name());
    }

    @Test
    void theExpectedScoreOfTheStrongestAgainstTheWeakestFavoursTheStrongest() {
        assertThat(report.expectedScores()).extracting(ExpectedScore::seed).containsExactly(1L, 2L);
        for (ExpectedScore expectedScore : report.expectedScores()) {
            assertThat(expectedScore.strongestAgainstWeakest()).isBetween(0.5, 1.0);
        }
    }

    @Test
    void theCostComparisonHasPositiveTimes() {
        assertThat(report.cost().withoutUserMillis()).isPositive();
        assertThat(report.cost().withUserMillis()).isPositive();
        assertThat(report.cost().ratio()).isPositive();
    }

    @Test
    void theSameSeedsGiveTheSameRows() {
        ManagementApprovalReport again = run(smallConfig);

        assertThat(again.rows()).isEqualTo(report.rows());
        assertThat(again.expectedScores()).isEqualTo(report.expectedScores());
        assertThat(again.leagueObjectives()).isEqualTo(report.leagueObjectives());
    }

    @Test
    void theObjectivesOfTheFirstSeasonAreTheOnesOfTheRulesOnTheSameLeague() {
        for (SeasonRow row : report.rows()) {
            if (row.seasonNumber() != 1) {
                continue;
            }
            League league = LeagueFactory.standard().create(SmallLeagueProfile.create(), row.seed());
            String teamName = row.userTeam().name();
            SeasonObjective expectedStandings = SeasonObjectiveRule.standard().objectiveOf(league, teamName);
            Cup cup = Season.started(league).cup();
            CupObjective expectedCup = CupObjectiveRule.standard()
                    .computedObjectiveOf(league, cup, teamName)
                    .orElseThrow();

            TeamObjectives objectives = row.objectives().objectives();

            assertThat(objectives.standings()).isEqualTo(expectedStandings);
            assertThat(objectives.cup()).isEqualTo(expectedCup);
            assertThat(objectives.cup().targetReachProbability()).isEqualTo(expectedCup.targetReachProbability());
        }
    }

    @Test
    void theFinalPositionAndTheReachedCupTurnStayInsideTheirRanges() {
        for (SeasonRow row : report.rows()) {
            SeasonObjectivesOutcome outcome = row.objectives();
            TeamObjectives objectives = outcome.objectives();

            assertThat(outcome.finalPosition()).isBetween(1, objectives.standings().groupSize());
            assertThat(outcome.reachedCupTurn()).isBetween(1, objectives.cup().turnCount() + 1);
            assertThat(outcome.cupVerdict()).isNotNull();
        }
    }

    @Test
    void theConfirmationIsAppliedExactlyWhenTheSeasonEndsBelowTheFloor() {
        int floorTenths = ManagementProfile.defaults().scale().confirmationFloorTenths();

        for (SeasonRow row : report.rows()) {
            assertThat(row.confirmationApplied()).isEqualTo(row.finalTenths() < floorTenths);
        }
    }

    @Test
    void theLeagueSectionHasTheObjectivesOfEveryTeamOfEveryGroupOfEverySeed() {
        for (long seed : smallConfig.seeds()) {
            League league = LeagueFactory.standard().create(SmallLeagueProfile.create(), seed);
            List<GroupObjectives> seedGroups = report.leagueObjectives().stream()
                    .filter(group -> group.seed() == seed)
                    .toList();
            List<String> reportedTeams = seedGroups.stream()
                    .flatMap(group -> group.teams().stream())
                    .map(TeamObjectives::teamName)
                    .toList();
            List<Squad> allSquads = league.groups().stream()
                    .flatMap(group -> group.teams().stream())
                    .map(LeagueTeam::squad)
                    .toList();
            List<Squad> strongestFirst = new SquadStrengthMeter().strongestFirst(allSquads);
            String strongestOfTheLeague = strongestFirst.get(0).name();
            String weakestOfTheLeague = strongestFirst.get(strongestFirst.size() - 1).name();

            assertThat(seedGroups).hasSize(league.groups().size());
            assertThat(reportedTeams).containsExactlyInAnyOrderElementsOf(allSquads.stream().map(Squad::name).toList());
            assertThat(reportedTeams).contains(strongestOfTheLeague, weakestOfTheLeague);
        }
    }

    @Test
    void everyTeamOfTheLeagueSectionHasTheObjectivesOfTheRules() {
        for (GroupObjectives group : report.leagueObjectives()) {
            League league = LeagueFactory.standard().create(SmallLeagueProfile.create(), group.seed());
            Cup cup = Season.started(league).cup();
            for (TeamObjectives team : group.teams()) {
                SeasonObjective expectedStandings = SeasonObjectiveRule.standard().objectiveOf(league, team.teamName());
                CupObjective expectedCup = CupObjectiveRule.standard()
                        .computedObjectiveOf(league, cup, team.teamName())
                        .orElseThrow();

                assertThat(team.standings()).isEqualTo(expectedStandings);
                assertThat(team.cup()).isEqualTo(expectedCup);
            }
        }
    }

    @Test
    void withEqualStrengthsEveryCupTargetIsTheSecondTurnWithHalfProbability() {
        League league = LeagueFactory.standard().create(SmallLeagueProfile.create(), 1L);
        League equalLeague = equalStrengthLeague(league);

        List<GroupObjectives> groups = ManagementObjectivesMeasurer.standard().objectivesOfEveryTeam(1L, equalLeague);

        for (GroupObjectives group : groups) {
            for (TeamObjectives team : group.teams()) {
                assertThat(team.cup().targetTurn()).isEqualTo(2);
                assertThat(team.cup().targetReachProbability()).isCloseTo(0.5, within(0.0005));
            }
        }
    }

    @Test
    void theGroupCountsTheTargetsEqualToTheGroupAndTheExtremeCupTargets() {
        TeamObjectives wholeGroupAndFirstTurn = teamObjectives("Alfa", 18, 20, 20, 1);
        TeamObjectives ordinary = teamObjectives("Beta", 5, 7, 20, 2);
        TeamObjectives wholeGroupAndWin = teamObjectives("Gamma", 19, 20, 20, 5);
        GroupObjectives group = new GroupObjectives(1L, "A-1",
                List.of(wholeGroupAndFirstTurn, ordinary, wholeGroupAndWin));

        assertThat(group.standingsTargetIsWholeGroupCount()).isEqualTo(2);
        assertThat(group.cupTargetIsFirstTurnCount()).isEqualTo(1);
        assertThat(group.cupTargetIsWinCount()).isEqualTo(1);
    }

    @Test
    void theReportCountsTheSeasonsWithExtremeTargetsAndWithTheConfirmation() {
        SeasonRow wholeGroupFirstTurnConfirmed = rowOf(teamObjectives("Alfa", 18, 20, 20, 1), true, NO_LEADERS);
        SeasonRow ordinary = rowOf(teamObjectives("Beta", 5, 7, 20, 2), false, NO_LEADERS);
        SeasonRow wholeGroupOnly = rowOf(teamObjectives("Gamma", 19, 20, 20, 3), false, NO_LEADERS);
        UserCostComparison cost = new UserCostComparison(1.0, 1.0, 1);
        ManagementApprovalReport handBuilt = new ManagementApprovalReport(
                List.of(wholeGroupFirstTurnConfirmed, ordinary, wholeGroupOnly), List.of(), List.of(), cost);

        assertThat(handBuilt.seasonsWithStandingsTargetEqualToTheGroup()).isEqualTo(2);
        assertThat(handBuilt.seasonsWithCupTargetAtTheFirstTurn()).isEqualTo(1);
        assertThat(handBuilt.seasonsWithConfirmationApplied()).isEqualTo(1);
    }

    @Test
    void theOutcomeTextSaysTargetsAndResultsInTheWordsOfTheReport() {
        TeamObjectives objectives = teamObjectives("Beta", 5, 7, 20, 2);

        SeasonObjectivesOutcome missedAndAbove = new SeasonObjectivesOutcome(objectives, 8, 3);
        SeasonObjectivesOutcome reachedAndWon = new SeasonObjectivesOutcome(objectives, 7, 5);
        SeasonObjectivesOutcome reachedAndBelow = new SeasonObjectivesOutcome(objectives, 1, 1);

        assertThat(missedAndAbove.render()).isEqualTo("classifica: attesa 5, traguardo 7 su 20, finale 8, mancato;"
                + " coppa: traguardo turno 2 di 4, probabilità 0.500, raggiunto turno 3 di 4, sopra le attese");
        assertThat(reachedAndWon.render()).isEqualTo("classifica: attesa 5, traguardo 7 su 20, finale 7, raggiunto;"
                + " coppa: traguardo turno 2 di 4, probabilità 0.500, raggiunto vittoria, sopra le attese");
        assertThat(reachedAndBelow.render()).isEqualTo("classifica: attesa 5, traguardo 7 su 20, finale 1, raggiunto;"
                + " coppa: traguardo turno 2 di 4, probabilità 0.500, raggiunto turno 1 di 4, sotto le attese");
    }

    @Test
    void theRenderedReportHasALinePerRow() {
        String text = report.render();

        assertThat(text).contains("motivi:");
        assertThat(text).contains("motivi contati per difetto in");
        assertThat(text).contains("punteggio atteso medio");
        assertThat(text).contains("obiettivi: classifica: attesa");
        assertThat(text).contains("conferma alla stagione nuova:");
        assertThat(text).contains("con la conferma applicata alla stagione nuova:");
        assertThat(text).contains("obiettivi di tutta la lega, seme 1, girone A-1");
    }

    private TeamObjectives teamObjectives(String teamName, int expected, int target, int groupSize, int cupTarget) {
        SeasonObjective standings = new SeasonObjective(expected, target, groupSize);
        CupObjective cup = new CupObjective(12, 4, cupTarget, 0.5);
        return new TeamObjectives(teamName, standings, cup);
    }

    @Test
    void everySeasonShowsThePodiumPlacesOfTheUserTeamAndTheBonusOfTheRule() {
        LeadersImpactProfile impact = ManagementProfile.defaults().leadersImpact();

        for (SeasonRow row : report.rows()) {
            SeasonLeaders leaders = row.leaders();
            int scorersBonus = bonusOf(leaders.userScorerPositions(), impact::scorerBonusTenthsOf);
            int goalkeepersBonus = bonusOf(leaders.userGoalkeeperPositions(), impact::goalkeeperBonusTenthsOf);

            assertThat(leaders.bonusTenths()).isEqualTo(scorersBonus + goalkeepersBonus);
            assertThat(leaders.userScorerPositions()).isSubsetOf(1, 2, 3);
            assertThat(leaders.userGoalkeeperPositions()).isSubsetOf(1, 2, 3);
            assertThat(leaders.userScorerPositions()).doesNotHaveDuplicates();
            assertThat(leaders.userGoalkeeperPositions()).doesNotHaveDuplicates();
        }
    }

    @Test
    void everySeasonListsTheTopScorerAndTheBestGoalkeeperOfAtMostEveryGroup() {
        for (SeasonRow row : report.rows()) {
            League league = LeagueFactory.standard().create(SmallLeagueProfile.create(), row.seed());
            int groupCount = league.groups().size();

            assertThat(row.leaders().topScorerGoals()).hasSizeLessThanOrEqualTo(groupCount);
            assertThat(row.leaders().topScorerGoals()).allMatch(goals -> goals >= 1);
            assertThat(row.leaders().bestGoalkeeperHundredths()).hasSizeLessThanOrEqualTo(groupCount);
            assertThat(row.leaders().bestGoalkeeperHundredths()).allMatch(value -> value >= 0);
        }
    }

    @Test
    void theReportCountsTheSeasonsWithUserPlayersOnAPodiumAndTheUserWinners() {
        SeasonLeaders winner = new SeasonLeaders(List.of(1), List.of(), 20, List.of(), List.of());
        SeasonLeaders podiumOnly = new SeasonLeaders(List.of(), List.of(2, 3), 15, List.of(), List.of());
        SeasonLeaders nobody = new SeasonLeaders(List.of(), List.of(), 0, List.of(), List.of());
        TeamObjectives objectives = teamObjectives("Alfa", 5, 7, 20, 2);
        ManagementApprovalReport handBuilt = new ManagementApprovalReport(
                List.of(rowOf(objectives, false, winner), rowOf(objectives, false, podiumOnly),
                        rowOf(objectives, false, nobody)),
                List.of(), List.of(), new UserCostComparison(1.0, 1.0, 1));

        assertThat(handBuilt.seasonsWithUserPlayersOnAPodium()).isEqualTo(2);
        assertThat(handBuilt.seasonsWithAUserWinner()).isEqualTo(1);
    }

    @Test
    void theReportDistributesTheGoalsOfTheTopScorersAndTheValuesOfTheBestGoalkeepers() {
        SeasonLeaders first = new SeasonLeaders(List.of(), List.of(), 0, List.of(18, 22), List.of(95, 60));
        SeasonLeaders second = new SeasonLeaders(List.of(), List.of(), 0, List.of(15), List.of(120));
        TeamObjectives objectives = teamObjectives("Alfa", 5, 7, 20, 2);
        ManagementApprovalReport handBuilt = new ManagementApprovalReport(
                List.of(rowOf(objectives, false, first), rowOf(objectives, false, second)),
                List.of(), List.of(), new UserCostComparison(1.0, 1.0, 1));

        ValueDistribution goals = handBuilt.topScorerGoalsDistribution();
        ValueDistribution values = handBuilt.bestGoalkeeperValuesDistribution();

        assertThat(goals.values()).containsExactly(15, 18, 22);
        assertThat(goals.minimum()).isEqualTo(15);
        assertThat(goals.median()).isEqualTo(18);
        assertThat(goals.maximum()).isEqualTo(22);
        assertThat(values.values()).containsExactly(60, 95, 120);
        assertThat(handBuilt.render()).contains("capocannonieri di tutti i gironi (3): minimo 15, mediana 18,"
                + " massimo 22 gol");
        assertThat(handBuilt.render()).contains("migliori portieri di tutti i gironi (3): minimo 0.60,"
                + " mediana 0.95, massimo 1.20 gol subiti ogni 90 minuti");
    }

    @Test
    void theRenderedReportShowsThePodiumsOfTheUserAndTheDistributions() {
        String text = report.render();

        assertThat(text).contains("podi dell'utente: cannonieri");
        assertThat(text).contains("bonus ricevuto");
        assertThat(text).contains("stagioni con giocatori dell'utente sul podio dei cannonieri o dei portieri:");
        assertThat(text).contains("capocannonieri di tutti i gironi (");
        assertThat(text).contains("migliori portieri di tutti i gironi (");
    }

    private int bonusOf(List<Integer> positions, IntFunction<OptionalInt> bonusOfPosition) {
        return positions.stream()
                .map(bonusOfPosition::apply)
                .mapToInt(bonus -> bonus.orElse(0))
                .sum();
    }

    private SeasonRow rowOf(TeamObjectives objectives, boolean confirmationApplied, SeasonLeaders leaders) {
        UserTeam userTeam = new UserTeam(UserTeamStrength.MEDIUM, objectives.teamName());
        SeasonObjectivesOutcome outcome = new SeasonObjectivesOutcome(objectives, 1, 1);
        return new SeasonRow(1L, userTeam, 1, 500, 400, 600, Map.of(), 1, 10, outcome, confirmationApplied,
                leaders);
    }

    private League equalStrengthLeague(League league) {
        Squad template = league.groups().get(0).teams().get(0).squad();
        List<LeagueGroup> groups = new ArrayList<>();
        int teamNumber = 1;
        for (LeagueGroup group : league.groups()) {
            List<LeagueTeam> teams = new ArrayList<>();
            for (LeagueTeam team : group.teams()) {
                Squad clone = new Squad("Equal " + teamNumber, template.coach(), template.players());
                teams.add(new LeagueTeam(clone, team.tier()));
                teamNumber++;
            }
            List<String> names = teams.stream()
                    .map(LeagueTeam::name)
                    .toList();
            SeasonCalendar calendar = new CalendarBuilder().build(names, league.seed());
            groups.add(new LeagueGroup(group.division(), group.index(), teams, calendar));
        }
        return new League(league.seed(), groups, null);
    }

    private ManagementApprovalReport run(ManagementBenchConfig config) {
        return bench(config).run();
    }

    private ManagementApprovalBench bench(ManagementBenchConfig config) {
        return ManagementApprovalBench.standard(config, SmallLeagueProfile.create());
    }
}
