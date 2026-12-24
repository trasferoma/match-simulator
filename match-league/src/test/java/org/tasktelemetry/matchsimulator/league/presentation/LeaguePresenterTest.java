package org.tasktelemetry.matchsimulator.league.presentation;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;
import static org.assertj.core.api.Assertions.assertThatIllegalStateException;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;

import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.stream.IntStream;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;
import org.tasktelemetry.matchsimulator.coach.squad.Squad;
import org.tasktelemetry.matchsimulator.dugout.RoleSkills;
import org.tasktelemetry.matchsimulator.dugout.RoleWording;
import org.tasktelemetry.matchsimulator.dugout.Skill;
import org.tasktelemetry.matchsimulator.dugout.StarRater;
import org.tasktelemetry.matchsimulator.dugout.StarScale;
import org.tasktelemetry.matchsimulator.engine.team.Player;
import org.tasktelemetry.matchsimulator.engine.team.PlayerAttributes;
import org.tasktelemetry.matchsimulator.engine.team.Role;
import org.tasktelemetry.matchsimulator.league.CupSeasons;
import org.tasktelemetry.matchsimulator.league.TestSquads;
import org.tasktelemetry.matchsimulator.league.availability.Absences;
import org.tasktelemetry.matchsimulator.league.cup.CupDraw;
import org.tasktelemetry.matchsimulator.league.cup.CupDrawer;
import org.tasktelemetry.matchsimulator.league.economy.ClubAccount;
import org.tasktelemetry.matchsimulator.league.economy.DemandMotive;
import org.tasktelemetry.matchsimulator.league.economy.FinancialMovement;
import org.tasktelemetry.matchsimulator.league.economy.LeagueEconomy;
import org.tasktelemetry.matchsimulator.league.economy.PlayerContract;
import org.tasktelemetry.matchsimulator.league.economy.negotiation.NegotiationPhase;
import org.tasktelemetry.matchsimulator.league.economy.negotiation.RenewalPrices;
import org.tasktelemetry.matchsimulator.league.economy.negotiation.RenewalTalks;
import org.tasktelemetry.matchsimulator.league.economy.negotiation.SeasonNegotiations;
import org.tasktelemetry.matchsimulator.league.economy.negotiation.TalksBook;
import org.tasktelemetry.matchsimulator.league.economy.negotiation.TermPrice;
import org.tasktelemetry.matchsimulator.league.generation.AgeProfile;
import org.tasktelemetry.matchsimulator.league.generation.DivisionProfile;
import org.tasktelemetry.matchsimulator.league.generation.LeagueFactory;
import org.tasktelemetry.matchsimulator.league.generation.LeagueProfile;
import org.tasktelemetry.matchsimulator.league.generation.TierBand;
import org.tasktelemetry.matchsimulator.league.management.SeasonObjective;
import org.tasktelemetry.matchsimulator.league.management.SeasonObjectiveRule;
import org.tasktelemetry.matchsimulator.league.model.Fixture;
import org.tasktelemetry.matchsimulator.league.model.League;
import org.tasktelemetry.matchsimulator.league.model.LeagueGroup;
import org.tasktelemetry.matchsimulator.league.model.LeagueTeam;
import org.tasktelemetry.matchsimulator.league.model.MatchResult;
import org.tasktelemetry.matchsimulator.league.model.Season;
import org.tasktelemetry.matchsimulator.league.model.SeasonCalendar;
import org.tasktelemetry.matchsimulator.league.model.TeamTier;
import org.tasktelemetry.matchsimulator.league.model.PlayerId;
import org.tasktelemetry.matchsimulator.league.simulation.LeagueSimulator;
import org.tasktelemetry.matchsimulator.league.standings.Standings;
import org.tasktelemetry.matchsimulator.league.standings.StandingsCalculator;
import org.tasktelemetry.matchsimulator.league.standings.StandingsRow;
import org.tasktelemetry.matchsimulator.league.tally.SeasonTally;
import org.tasktelemetry.matchsimulator.league.tally.TallyLedger;
import org.tasktelemetry.matchsimulator.league.tracking.TrackedTeams;
import org.tasktelemetry.matchsimulator.league.transition.FirstSeasonStarter;
import org.tasktelemetry.matchsimulator.league.transition.NextSeasonStarter;
import org.tasktelemetry.matchsimulator.message.UserMessages;

class LeaguePresenterTest {

    private static final long LEAGUE_SEED = 2026L;
    private static final int ROUNDS_OF_A_GROUP_OF_FOUR = 6;
    private static final int GOALKEEPER_INDEX = 0;
    private static final int DEFENDER_INDEX = 1;
    private static final int PLAIN_PLAYERS_KEPT = 3;
    private static final int USER_PLAYER_INDEX = 3;
    private static final PlayerAttributes STRONG_ATTRIBUTES = new PlayerAttributes(95, 95, 95, 95, 95, 95, 95, 95, 95);
    private static final PlayerAttributes WEAK_ATTRIBUTES = new PlayerAttributes(20, 20, 20, 20, 20, 20, 20, 20, 20);

    private static final PlayerAttributes SHARPER_SHOOTER_ATTRIBUTES =
            new PlayerAttributes(20, 20, 24, 20, 20, 20, 20, 20, 20);

    private final LeaguePresenter presenter = LeaguePresenter.italian();
    private final StandingsCalculator calculator = new StandingsCalculator();
    private final StarRater starRater = leagueStarRater();

    @Test
    void teamChoiceHasOneGroupForEveryLeagueGroupInTheLeagueOrder() {
        League league = threeGroupLeague("Lilla");

        TeamChoiceView view = presenter.teamChoice(league);

        assertThat(view.groups()).extracting(TeamChoiceGroupView::title)
                .containsExactly("Serie A", "Serie B - girone 1", "Serie B - girone 2");
        TeamChoiceGroupView lastGroup = view.groups().get(2);
        assertThat(lastGroup.teams()).extracting(TeamChoiceLineView::teamName)
                .containsExactly("Lilla", "Arancio", "Grigi", "Marroni");
    }

    @Test
    void teamChoiceTitlesAGroupWithoutTheGroupNumberWhenTheSeriesHasOneGroup() {
        League league = singleGroupLeague("Rossi");

        TeamChoiceView view = presenter.teamChoice(league);

        assertThat(view.groups()).extracting(TeamChoiceGroupView::title).containsExactly("Serie A");
    }

    @Test
    void teamChoiceLabelsEveryTeamWithItsTierAndTheAmbitionOfItsExpectedPosition() {
        League league = singleGroupLeague("Rossi");

        TeamChoiceView view = presenter.teamChoice(league);

        List<TeamChoiceLineView> lines = view.groups().get(0).teams();
        assertThat(lines).extracting(TeamChoiceLineView::tierLabel).containsOnly("media");
        assertThat(ambitionOf(lines, "Blu")).isEqualTo("lotta per il titolo");
        assertThat(ambitionOf(lines, "Gialli")).isEqualTo("punta a una posizione di metà classifica");
        assertThat(ambitionOf(lines, "Rossi")).isEqualTo("punta a una posizione di metà classifica");
        assertThat(ambitionOf(lines, "Verdi")).isEqualTo("lotta per la salvezza");
    }

    @Test
    void teamChoiceLabelsFollowTheTierOfEachGeneratedTeam() {
        League league = generatedLeague();

        TeamChoiceView view = presenter.teamChoice(league);

        for (int index = 0; index < league.groups().size(); index++) {
            List<LeagueTeam> teams = league.groups().get(index).teams();
            List<TeamChoiceLineView> lines = view.groups().get(index).teams();
            assertThat(lines).hasSameSizeAs(teams);
            for (int position = 0; position < teams.size(); position++) {
                LeagueTeam team = teams.get(position);
                TeamChoiceLineView line = lines.get(position);
                assertThat(line.teamName()).isEqualTo(team.name());
                assertThat(line.tierLabel()).isEqualTo(tierText(team.tier()));
            }
        }
    }

    @Test
    void inARealLeagueOnlyTheTopOfTheExpectedRankingFightsForTheTitleWhateverTheTier() {
        League league = realLeague();

        TeamChoiceView view = presenter.teamChoice(league);

        TeamChoiceGroupView seriesA = view.groups().get(0);
        long strongTeams = seriesA.teams().stream()
                .filter(line -> line.tierLabel().equals("forte"))
                .count();
        List<TeamChoiceLineView> titleContenders = seriesA.teams().stream()
                .filter(line -> line.ambitionLabel().equals("lotta per il titolo"))
                .toList();
        assertThat(strongTeams).isEqualTo(4);
        assertThat(titleContenders).hasSize(2);
    }

    @Test
    void theAmbitionOfTheChoiceMatchesTheOneOfTheSquadOfTheSameTeam() {
        League league = realLeague();
        TeamChoiceView view = presenter.teamChoice(league);

        for (TeamChoiceLineView line : view.groups().get(0).teams()) {
            SquadView squad = presenter.squadOf(league, line.teamName());
            assertThat(squad.ambitionLabel()).isEqualTo(line.ambitionLabel());
        }
    }

    @Test
    void teamChoiceDoesNotNeedTheUserTeam() {
        League league = threeGroupLeague(null);

        TeamChoiceView view = presenter.teamChoice(league);

        assertThat(view.groups()).hasSize(3);
    }

    @Test
    void homeOfANewSeasonShowsTheFirstRoundAndAMatchAtHome() {
        Season season = new Season(singleGroupLeague("Rossi"));

        LeagueHomeView view = presenter.home(season);

        assertThat(view.teamName()).isEqualTo("Rossi");
        assertThat(view.roundHeading()).isEqualTo("Giornata 1");
        assertThat(view.nextMatchLine()).isEqualTo("Prossima partita: in casa contro Verdi");
        assertThat(view.seasonOver()).isFalse();
        assertThat(view.lineupLine()).isEqualTo("Formazione da completare");
        assertThat(view.lineupReady()).isFalse();
    }

    @Test
    void homeInTheMiddleOfTheSeasonShowsTheNextRoundAndAMatchAway() {
        Season season = new Season(singleGroupLeague("Rossi"));
        closeRoundsWhereTheUserLoses(season, 3);

        LeagueHomeView view = presenter.home(season);

        assertThat(view.roundHeading()).isEqualTo("Giornata 4");
        assertThat(view.nextMatchLine()).isEqualTo("Prossima partita: in trasferta contro Verdi");
        assertThat(view.seasonOver()).isFalse();
    }

    @Test
    void homeOfAFinishedSeasonShowsTheEndAndTheFinalPositionInTheSeries() {
        Season season = new Season(singleGroupLeague("Rossi"));
        closeRoundsWhereTheUserLoses(season, ROUNDS_OF_A_GROUP_OF_FOUR);

        LeagueHomeView view = presenter.home(season);

        assertThat(view.roundHeading()).isEqualTo("Fine stagione");
        assertThat(view.nextMatchLine()).isEqualTo("Stagione finita: 4° posto in Serie A");
        assertThat(view.seasonOver()).isTrue();
        assertThat(view.lineupLine()).isEmpty();
        assertThat(view.lineupReady()).isFalse();
    }

    @Test
    void homeOfAFinishedSeasonNamesTheGroupWhenTheSeriesHasSeveral() {
        Season season = new Season(threeGroupLeague("Lilla"));
        closeRoundsWhereTheUserLoses(season, ROUNDS_OF_A_GROUP_OF_FOUR);

        LeagueHomeView view = presenter.home(season);

        assertThat(view.nextMatchLine()).isEqualTo("Stagione finita: 4° posto in Serie B - girone 2");
    }

    @Test
    void homeOfAGeneratedSeasonPlayedToTheEndShowsThePositionOfTheStandings() {
        League league = generatedLeague();
        String userTeamName = league.groups().get(1).teamNames().get(0);
        Season season = new Season(league.withUserTeam(userTeamName));
        LeagueSimulator.standard().simulateSeason(season);

        LeagueHomeView view = presenter.home(season);

        int position = positionOf(season, league.groups().get(1), userTeamName);
        assertThat(view.nextMatchLine()).isEqualTo("Stagione finita: " + position + "° posto in Serie A - girone 2");
        assertThat(view.roundHeading()).isEqualTo("Fine stagione");
    }

    @Test
    void homeAfterSomeRoundsShowsThePositionOfTheUserAndOfTheOpponentInTheSameGroup() {
        League league = singleGroupLeague("Rossi");
        LeagueGroup group = league.groups().get(0);
        Season season = new Season(league);
        closeRoundsWhereTheUserLoses(season, 3);

        LeagueHomeView view = presenter.home(season);

        int opponentPosition = positionOf(season, group, "Verdi");
        assertThat(view.standingsLine()).isEqualTo("Classifica: tu 4° · Verdi " + opponentPosition + "°");
    }

    @Test
    void homeBeforeAnyRoundIsPlayedHasAnEmptyStandingsLine() {
        Season season = new Season(singleGroupLeague("Rossi"));

        LeagueHomeView view = presenter.home(season);

        assertThat(view.standingsLine()).isEmpty();
    }

    @Test
    void homeOfAFinishedSeasonHasAnEmptyStandingsLine() {
        Season season = new Season(singleGroupLeague("Rossi"));
        closeRoundsWhereTheUserLoses(season, ROUNDS_OF_A_GROUP_OF_FOUR);

        LeagueHomeView view = presenter.home(season);

        assertThat(view.standingsLine()).isEmpty();
    }

    @Test
    void homeWithAWaitingCupTurnAgainstATeamOfAnotherGroupNamesTheGroupOfEachTeam() {
        Fixture crossGroupTie = firstCrossGroupTieOfTheTwoSeriesCup();
        League league = CupSeasons.twoSeriesLeague(crossGroupTie.home());
        Season season = CupSeasons.firstTurnWaitingInTwoSeries(league);
        LeagueGroup userGroup = groupOfTeam(league, crossGroupTie.home());
        LeagueGroup opponentGroup = groupOfTeam(league, crossGroupTie.away());

        LeagueHomeView view = presenter.home(season);

        int userPosition = positionOf(season, userGroup, crossGroupTie.home());
        int opponentPosition = positionOf(season, opponentGroup, crossGroupTie.away());
        String expected = "Classifica: tu " + userPosition + "° in Serie " + userGroup.division() + " · "
                + crossGroupTie.away() + " " + opponentPosition + "° in Serie " + opponentGroup.division();
        assertThat(view.nextMatchLine()).startsWith("Prossima partita (coppa)");
        assertThat(view.standingsLine()).isEqualTo(expected);
    }

    @Test
    void homeWithoutACupHasAnEmptyCupLine() {
        Season season = new Season(singleGroupLeague("Rossi"));

        LeagueHomeView view = presenter.home(season);

        assertThat(view.cupLine()).isEmpty();
        assertThat(view.hasCup()).isFalse();
    }

    @Test
    void homeWithAScheduledCupHasTheCup() {
        Fixture drawnTie = firstTieOfTheFirstCupTurn();
        Season season = CupSeasons.firstTurnWaiting(singleGroupLeague(drawnTie.home()), Absences.none());

        LeagueHomeView view = presenter.home(season);

        assertThat(view.hasCup()).isTrue();
    }

    @Test
    void cupBoardIsAbsentForASeasonWithoutACup() {
        Season season = new Season(singleGroupLeague("Rossi"));

        assertThat(presenter.cup(season)).isEmpty();
    }

    @Test
    void cupBoardOfAScheduledCupWithoutClosedTurnsIsAnEmptyTable() {
        Fixture drawnTie = firstTieOfTheFirstCupTurn();
        Season season = CupSeasons.firstTurnWaiting(singleGroupLeague(drawnTie.home()), Absences.none());

        CupBoardView board = presenter.cup(season).orElseThrow();

        assertThat(board.title()).isEqualTo("Coppa");
        assertThat(board.mode()).isEqualTo(CupViewMode.TABLE);
        assertThat(board.turns()).isEmpty();
        assertThat(board.bracketColumns()).isEmpty();
    }

    @Test
    void homeWithAWaitingCupTurnNamesTheTurnAndTheOpponentOfTheDrawWhenTheUserPlaysAtHome() {
        Fixture drawnTie = firstTieOfTheFirstCupTurn();
        Season season = CupSeasons.firstTurnWaiting(singleGroupLeague(drawnTie.home()), Absences.none());

        LeagueHomeView view = presenter.home(season);

        assertThat(view.roundHeading()).isEqualTo("Coppa: Semifinali");
        assertThat(view.nextMatchLine()).isEqualTo("Prossima partita (coppa): in casa contro " + drawnTie.away());
        assertThat(view.nextMatchIsCup()).isTrue();
        assertThat(view.cupLine()).isEqualTo("Coppa: ancora in gara");
        assertThat(view.seasonOver()).isFalse();
    }

    @Test
    void homeWithAWaitingCupTurnNamesTheOpponentOfTheDrawWhenTheUserPlaysAway() {
        Fixture drawnTie = firstTieOfTheFirstCupTurn();
        Season season = CupSeasons.firstTurnWaiting(singleGroupLeague(drawnTie.away()), Absences.none());

        LeagueHomeView view = presenter.home(season);

        assertThat(view.roundHeading()).isEqualTo("Coppa: Semifinali");
        assertThat(view.nextMatchLine()).isEqualTo("Prossima partita (coppa): in trasferta contro " + drawnTie.home());
    }

    @Test
    void homeWithAWaitingCupTurnAndTheUserOutOfItShowsTheNextLeagueRoundAndTheEliminationInTheCupLine() {
        Season season = CupSeasons.finalWaitingWithTheUserEliminated(singleGroupLeague("Rossi"), "Rossi");

        LeagueHomeView view = presenter.home(season);

        assertThat(season.pendingCupTurn()).isPresent();
        assertThat(view.roundHeading()).isEqualTo("Giornata 6");
        assertThat(view.nextMatchLine()).startsWith("Prossima partita: in ").doesNotContain("coppa");
        assertThat(view.nextMatchIsCup()).isFalse();
        assertThat(view.cupLine()).isEqualTo("Coppa: eliminata in semifinale");
    }

    @Test
    void homeOfAFinishedSeasonKeepsTheEndAndThePositionAndAddsTheCupLine() {
        Season winner = CupSeasons.finishedWithCup(CupSeasons.twoSeriesLeague("a2"), "a2", CupSeasons.NEVER);
        Season beaten = CupSeasons.finishedWithCup(CupSeasons.twoSeriesLeague("a2"), "a2", 1);

        LeagueHomeView winnerView = presenter.home(winner);
        LeagueHomeView beatenView = presenter.home(beaten);

        assertThat(winnerView.roundHeading()).isEqualTo("Fine stagione");
        assertThat(winnerView.nextMatchLine()).isEqualTo("Stagione finita: 2° posto in Serie A");
        assertThat(winnerView.seasonOver()).isTrue();
        assertThat(winnerView.cupLine()).isEqualTo("Coppa: vincitrice");
        assertThat(beatenView.cupLine()).isEqualTo("Coppa: eliminata ai quarti di finale");
    }

    @Test
    void homeWithoutACupHasTheObjectiveLineWithOnlyThePosition() {
        Season season = new Season(singleGroupLeague("Rossi"));

        LeagueHomeView view = presenter.home(season);

        assertThat(view.objectiveLine()).isEqualTo("Obiettivo: entro il 4° posto");
    }

    @Test
    void homeWithAScheduledCupHasTheObjectiveLineWithTheCupTarget() {
        Season season = CupSeasons.firstTurnWaiting(singleGroupLeague("Rossi"), Absences.none());

        LeagueHomeView view = presenter.home(season);

        assertThat(view.objectiveLine()).isEqualTo("Obiettivo: entro il 4° posto · Coppa: Finale");
    }

    @Test
    void homeOfAFinishedSeasonKeepsTheObjectiveLine() {
        Season finished = CupSeasons.finishedWithCup(CupSeasons.twoSeriesLeague("a2"), "a2", 1);

        LeagueHomeView view = presenter.home(finished);

        assertThat(view.objectiveLine()).isEqualTo("Obiettivo: entro il 2° posto · Coppa: Semifinali");
    }

    @Test
    void homeOfTheSeasonBornFromThePassageHasTheObjectivesOfItsOwnLeague() {
        Season finished = CupSeasons.finishedWithCup(CupSeasons.twoSeriesLeague("a2"), "a2", CupSeasons.NEVER);
        Season next = NextSeasonStarter.standard().startNextSeason(finished);
        SeasonObjective expected = SeasonObjectiveRule.standard().objectiveOf(next.league(), "a2");

        LeagueHomeView view = presenter.home(next);

        assertThat(view.objectiveLine())
                .startsWith("Obiettivo: entro il " + expected.targetPosition() + "° posto · Coppa: ");
    }

    @Test
    void standingsHasOneTablePerGroupOpenedOnTheGroupOfTheUser() {
        Season season = new Season(threeGroupLeague("Lilla"));

        StandingsBoardView view = presenter.standings(season);

        assertThat(view.tables()).extracting(StandingsView::title)
                .containsExactly("Serie A", "Serie B - girone 1", "Serie B - girone 2");
        assertThat(view.userTableIndex()).isEqualTo(2);
    }

    @Test
    void standingsMarkOnlyTheTrackedTeams() {
        Season season = new Season(threeGroupLeague("Lilla"));
        List<StandingsLineView> allLines = presenter.standings(season).tables().stream()
                .flatMap(table -> table.lines().stream())
                .toList();
        String trackedName = allLines.stream()
                .filter(line -> !line.userTeam())
                .findFirst()
                .orElseThrow()
                .teamName();
        season.recordTrackedTeams(new TrackedTeams(List.of(trackedName)));

        StandingsBoardView view = presenter.standings(season);

        assertThat(view.tables().stream().flatMap(table -> table.lines().stream()).filter(StandingsLineView::tracked))
                .extracting(StandingsLineView::teamName)
                .containsExactly(trackedName);
    }

    @Test
    void leadersHaveOneGroupPerLeagueGroupTitledAsTheStandingsOpenedOnTheGroupOfTheUser() {
        Season season = new Season(threeGroupLeague("Lilla"));

        LeadersBoardView view = presenter.leaders(season);

        StandingsBoardView standings = presenter.standings(season);
        assertThat(view.groups()).extracting(LeadersGroupView::title)
                .containsExactlyElementsOf(standings.tables().stream().map(StandingsView::title).toList());
        assertThat(view.userGroupIndex()).isEqualTo(standings.userTableIndex());
    }

    @Test
    void leadersListTheTalliesOfTheSeasonInTheGroupOfTheirTeam() {
        Season season = new Season(threeGroupLeague("Lilla"));
        Map<PlayerId, SeasonTally> entries = new TreeMap<>();
        entries.put(season.league().idOf("Lilla", "Lilla forward"), new SeasonTally(4, 360, 2, 0, 0));
        entries.put(season.league().idOf("Rossi", "Rossi goalkeeper"), new SeasonTally(4, 360, 0, 360, 2));
        season.recordTallies(TallyLedger.of(entries));

        LeadersBoardView view = presenter.leaders(season);

        LeaderLineView scorer = view.groups().get(2).scorerLines().get(0);
        assertThat(scorer).isEqualTo(new LeaderLineView("1°", "Lilla forward", "Lilla", "2 gol in 4 partite", true));
        assertThat(view.groups().get(0).goalkeeperLines()).extracting(LeaderLineView::figureText)
                .containsExactly("0,50 gol subiti ogni 90 minuti");
        assertThat(view.groups().get(0).scorerLines()).isEmpty();
    }

    @Test
    void leadersNeedTheUserTeamAndANonNullSeason() {
        Season withoutUser = new Season(singleGroupLeague(null));

        assertThatIllegalArgumentException().isThrownBy(() -> presenter.leaders(withoutUser));
        assertThatNullPointerException().isThrownBy(() -> presenter.leaders(null));
    }

    @Test
    void standingsAtZeroRoundsHaveEveryTeamAtZero() {
        Season season = new Season(singleGroupLeague("Rossi"));

        StandingsBoardView view = presenter.standings(season);

        List<StandingsLineView> lines = view.tables().get(0).lines();
        assertThat(lines).hasSize(4);
        assertThat(lines).allSatisfy(line -> assertThat(line.points()).isZero());
        assertThat(lines).allSatisfy(line -> assertThat(line.played()).isZero());
    }

    @Test
    void standingsLinesAreTheRowsOfTheCalculatorInTheSameOrder() {
        Season season = new Season(threeGroupLeague("Lilla"));
        closeRoundsWhereTheUserLoses(season, 4);

        StandingsBoardView view = presenter.standings(season);

        List<LeagueGroup> groups = season.league().groups();
        for (int index = 0; index < groups.size(); index++) {
            Standings expected = calculator.calculate(season, groups.get(index));
            List<StandingsLineView> lines = view.tables().get(index).lines();
            assertThat(lines.stream().map(LeaguePresenterTest::summaryOf).toList())
                    .isEqualTo(expected.rows().stream().map(LeaguePresenterTest::summaryOf).toList());
        }
    }

    @Test
    void standingsMarkOnlyTheRowOfTheUserTeam() {
        Season season = new Season(threeGroupLeague("Lilla"));
        closeRoundsWhereTheUserLoses(season, 2);

        StandingsBoardView view = presenter.standings(season);

        List<String> markedTeams = view.tables().stream()
                .flatMap(table -> table.lines().stream())
                .filter(StandingsLineView::userTeam)
                .map(StandingsLineView::teamName)
                .toList();
        assertThat(markedTeams).containsExactly("Lilla");
    }

    @Test
    void standingsOfAGeneratedSeasonMatchTheCalculatorForEveryGroup() {
        League league = generatedLeague();
        Season season = new Season(league.withUserTeam(league.groups().get(0).teamNames().get(0)));
        LeagueSimulator simulator = LeagueSimulator.standard();
        simulator.simulateRound(season);
        simulator.simulateRound(season);

        StandingsBoardView view = presenter.standings(season);

        for (int index = 0; index < league.groups().size(); index++) {
            Standings expected = calculator.calculate(season, season.league().groups().get(index));
            List<StandingsLineView> lines = view.tables().get(index).lines();
            assertThat(lines.stream().map(LeaguePresenterTest::summaryOf).toList())
                    .isEqualTo(expected.rows().stream().map(LeaguePresenterTest::summaryOf).toList());
        }
    }

    @Test
    void squadShowsNameCoachAmbitionAndPlayersByRole() {
        Season season = new Season(singleGroupLeague("Rossi"));

        SquadView view = presenter.squad(season);

        assertThat(view.teamName()).isEqualTo("Rossi");
        assertThat(view.coachLine()).isEqualTo("Allenatore: Rossi coach");
        assertThat(view.ambitionLabel()).isEqualTo("punta a una posizione di metà classifica");
        assertThat(view.maxStars()).isEqualTo(StarRater.MAX_STARS);
        assertThat(rosterLines(view)).extracting(SquadPlayerView::name)
                .containsExactly("Rossi goalkeeper", "Rossi defender", "Rossi midfielder", "Rossi forward");
        assertThat(rosterLines(view)).extracting(SquadPlayerView::roleLabel)
                .containsExactly("portiere", "difensore", "centrocampista", "attaccante");
    }

    @Test
    void squadStarsAreTheOnesOfTheStarRater() {
        Season season = new Season(singleGroupLeague("Rossi"));
        Squad squad = season.league().teamNamed("Rossi").squad();

        SquadView view = presenter.squad(season);

        List<Integer> expected = squad.players().stream()
                .map(starRater::starsOf)
                .toList();
        assertThat(rosterLines(view)).extracting(SquadPlayerView::stars).containsExactlyElementsOf(expected);
    }

    @Test
    void theSamePlayerShowsTheSameStarsInTheSquadOfTwoLeaguesOfDifferentSeries() {
        PlayerAttributes attributes = new PlayerAttributes(70, 80, 85, 50, 80, 80, 50, 20, 60);
        Player player = new Player("Fuoriclasse", Role.FORWARD, Player.DEFAULT_AGE, attributes);
        Season firstSeriesSeason = new Season(leagueWithTheUserPlayer("A", TeamTier.STRONG, player));
        Season thirdSeriesSeason = new Season(leagueWithTheUserPlayer("C", TeamTier.WEAK, player));

        int firstSeriesStars = starsOfRosterPlayer(firstSeriesSeason, USER_PLAYER_INDEX);
        int thirdSeriesStars = starsOfRosterPlayer(thirdSeriesSeason, USER_PLAYER_INDEX);

        assertThat(firstSeriesStars).isEqualTo(thirdSeriesStars).isEqualTo(starRater.starsOf(player));
    }

    @Test
    void theStarRaterOfThePresenterIsTheOneOfTheSquadAndNotTheWholeScaleOne() {
        League league = LeagueFactory.standard().bundled();
        List<Player> players = league.groups().stream()
                .flatMap(group -> group.teams().stream())
                .flatMap(team -> team.squad().players().stream())
                .toList();
        StarRater presenterRater = presenter.starRater();
        StarRater wholeScaleRater = new StarRater();

        List<Integer> presenterStars = players.stream()
                .map(presenterRater::starsOf)
                .toList();
        List<Integer> wholeScaleStars = players.stream()
                .map(wholeScaleRater::starsOf)
                .toList();

        assertThat(presenter.starRater()).isSameAs(presenterRater);
        assertThat(presenterStars).isEqualTo(players.stream().map(starRater::starsOf).toList());
        assertThat(presenterStars).isNotEqualTo(wholeScaleStars);
    }

    @Test
    void squadOfAGeneratedTeamHasTheTwentyOnePlayersWithRolesAndStarsOfTheRaters() {
        League league = generatedLeague();
        String userTeamName = league.groups().get(1).teamNames().get(2);
        Season season = new Season(league.withUserTeam(userTeamName));
        Squad squad = season.league().teamNamed(userTeamName).squad();
        RoleWording roleWording = new RoleWording(UserMessages.italian());

        SquadView view = presenter.squad(season);

        assertThat(rosterLines(view)).hasSize(21);
        for (SquadPlayerView line : rosterLines(view)) {
            Player player = squad.players().get(line.index());
            assertThat(line.name()).isEqualTo(player.name());
            assertThat(line.roleLabel()).isEqualTo(roleWording.describe(player.role()));
            assertThat(line.stars()).isEqualTo(starRater.starsOf(player));
        }
    }

    @Test
    void squadListsThePlayersByRoleFromGoalkeeperToForward() {
        Season season = new Season(leagueWithTheUserRoster(mixedRoster()));

        SquadView view = presenter.squad(season);

        assertThat(rosterLines(view)).extracting(SquadPlayerView::roleLabel)
                .containsExactly("portiere", "difensore", "centrocampista", "centrocampista", "attaccante",
                        "attaccante", "attaccante");
    }

    @Test
    void squadListsThePlayersOfTheSameRoleByDecreasingStars() {
        assertThat(starRater.starsOf(strongPlayer("Forte", Role.FORWARD)))
                .isGreaterThan(starRater.starsOf(weakPlayer("Debole", Role.FORWARD)));
        Season season = new Season(leagueWithTheUserRoster(mixedRoster()));

        SquadView view = presenter.squad(season);

        assertThat(rosterLines(view)).extracting(SquadPlayerView::name)
                .containsSubsequence("M forte", "M debole")
                .containsSubsequence("F forte", "F debole 1");
    }

    @Test
    void squadListsPlayersWithTheSameStarsByDecreasingKeySkillRating() {
        Player plain = weakPlayer("F base", Role.FORWARD);
        Player slightlyBetter = new Player("F meglio", Role.FORWARD, Player.DEFAULT_AGE, SHARPER_SHOOTER_ATTRIBUTES);
        assertThat(starRater.starsOf(slightlyBetter)).isEqualTo(starRater.starsOf(plain));
        List<Player> roster = Stream.concat(mixedRoster().stream(), Stream.of(plain, slightlyBetter))
                .toList();
        Season season = new Season(leagueWithTheUserRoster(roster));

        SquadView view = presenter.squad(season);

        assertThat(rosterLines(view)).extracting(SquadPlayerView::name)
                .containsSubsequence("F meglio", "F base");
    }

    @Test
    void squadKeepsTheRosterOrderForPlayersOfTheSameRoleAndRating() {
        Season season = new Season(leagueWithTheUserRoster(mixedRoster()));

        SquadView view = presenter.squad(season);

        assertThat(rosterLines(view)).extracting(SquadPlayerView::name)
                .containsExactly("G debole", "D debole", "M forte", "M debole", "F forte", "F debole 1",
                        "F debole 2");
    }

    @Test
    void theRosterIndexOfASquadLineOpensTheSamePlayerInTheDetail() {
        Season season = new Season(leagueWithTheUserRoster(mixedRoster()));

        SquadView view = presenter.squad(season);

        assertThat(rosterLines(view)).extracting(SquadPlayerView::index)
                .containsExactlyInAnyOrder(0, 1, 2, 3, 4, 5, 6);
        for (SquadPlayerView line : rosterLines(view)) {
            PlayerDetailView detail = presenter.playerDetail(season, line.index());
            assertThat(detail.name()).isEqualTo(line.name());
        }
    }

    @Test
    void aDefenderDetailHasTheDefensiveSkillsAsKeyAndTheOthersAsOthers() {
        Season season = new Season(singleGroupLeague("Rossi"));

        PlayerDetailView view = presenter.playerDetail(season, DEFENDER_INDEX);

        assertThat(view.name()).isEqualTo("Rossi defender");
        assertThat(view.roleLabel()).isEqualTo("difensore");
        assertThat(view.keySkillsTitle()).isEqualTo("Chiave per il ruolo");
        assertThat(view.otherSkillsTitle()).isEqualTo("Altre abilità");
        assertThat(view.keySkills()).extracting(PlayerSkillView::label)
                .containsExactly("Contrasto", "Piazzamento", "Gioco aereo", "Velocità");
        assertThat(view.otherSkills()).extracting(PlayerSkillView::label)
                .containsExactly("Passaggi", "Dribbling", "Tiro", "Parate", "Resistenza");
    }

    @Test
    void aGoalkeeperDetailHasSavesAmongTheKeySkills() {
        Season season = new Season(singleGroupLeague("Rossi"));

        PlayerDetailView view = presenter.playerDetail(season, GOALKEEPER_INDEX);

        assertThat(view.keySkills()).extracting(PlayerSkillView::label).contains("Parate");
        assertThat(view.otherSkills()).extracting(PlayerSkillView::label).doesNotContain("Parate");
    }

    @Test
    void everySkillAppearsOnceInTheDetailOfEveryPlayer() {
        League league = generatedLeague();
        String userTeamName = league.groups().get(1).teamNames().get(2);
        Season season = new Season(league.withUserTeam(userTeamName));
        int playerCount = rosterLines(presenter.squad(season)).size();

        for (int index = 0; index < playerCount; index++) {
            PlayerDetailView view = presenter.playerDetail(season, index);
            List<String> labels = Stream.concat(view.keySkills().stream(), view.otherSkills().stream())
                    .map(PlayerSkillView::label)
                    .toList();
            assertThat(labels).as(view.name()).doesNotHaveDuplicates().hasSize(Skill.values().length);
        }
    }

    @Test
    void theSkillValuesAreTheOnesOfThePlayerAttributes() {
        League league = generatedLeague();
        String userTeamName = league.groups().get(1).teamNames().get(2);
        Season season = new Season(league.withUserTeam(userTeamName));
        Player player = season.league().teamNamed(userTeamName).squad().players().get(0);
        PlayerAttributes attributes = player.attributes();

        PlayerDetailView view = presenter.playerDetail(season, 0);

        List<Integer> keyValues = new RoleSkills().keySkillsOf(player.role()).stream()
                .map(skill -> skill.valueIn(attributes))
                .toList();
        assertThat(view.keySkills()).extracting(PlayerSkillView::value).containsExactlyElementsOf(keyValues);
        assertThat(view.keySkills()).allSatisfy(skill -> assertThat(skill.maxValue())
                .isEqualTo(PlayerAttributes.MAX_VALUE));
    }

    @Test
    void theDetailStarsAndNamesFollowTheRosterIndexOfTheSquadLines() {
        League league = generatedLeague();
        String userTeamName = league.groups().get(1).teamNames().get(2);
        Season season = new Season(league.withUserTeam(userTeamName));
        Squad squad = season.league().teamNamed(userTeamName).squad();
        SquadView squadView = presenter.squad(season);

        for (SquadPlayerView line : rosterLines(squadView)) {
            Player player = squad.players().get(line.index());
            PlayerDetailView detail = presenter.playerDetail(season, line.index());
            assertThat(detail.name()).isEqualTo(line.name());
            assertThat(detail.stars()).isEqualTo(starRater.starsOf(player));
            assertThat(detail.maxStars()).isEqualTo(StarRater.MAX_STARS);
        }
    }

    @Test
    void theDetailShowsTheAgeOfThePlayer() {
        League league = generatedLeague();
        String userTeamName = league.groups().get(1).teamNames().get(2);
        Season season = new Season(league.withUserTeam(userTeamName));
        Squad squad = season.league().teamNamed(userTeamName).squad();

        for (int index = 0; index < squad.players().size(); index++) {
            Player player = squad.players().get(index);
            PlayerDetailView view = presenter.playerDetail(season, index);
            assertThat(view.ageLine()).as(player.name()).isEqualTo("Età: " + player.age() + " anni");
        }
    }

    @Test
    void aPlayerIndexOutsideTheRosterIsRejected() {
        Season season = new Season(singleGroupLeague("Rossi"));

        assertThatIllegalArgumentException().isThrownBy(() -> presenter.playerDetail(season, -1))
                .withMessageContaining("was -1");
        assertThatIllegalArgumentException().isThrownBy(() -> presenter.playerDetail(season, 4))
                .withMessageContaining("between 0 and 3, was 4");
    }

    @Test
    void thePlayerDetailNeedsTheSeasonAndTheUserTeam() {
        Season withoutUser = new Season(singleGroupLeague(null));

        assertThatNullPointerException().isThrownBy(() -> presenter.playerDetail(null, 0));
        assertThatIllegalArgumentException().isThrownBy(() -> presenter.playerDetail(withoutUser, 0));
    }

    @Test
    void homeStandingsAndSquadNeedTheUserTeam() {
        Season season = new Season(singleGroupLeague(null));

        assertThatIllegalArgumentException().isThrownBy(() -> presenter.home(season));
        assertThatIllegalArgumentException().isThrownBy(() -> presenter.standings(season));
        assertThatIllegalArgumentException().isThrownBy(() -> presenter.squad(season));
    }

    @Test
    void aNullArgumentIsRejected() {
        assertThatNullPointerException().isThrownBy(() -> presenter.teamChoice(null));
        assertThatNullPointerException().isThrownBy(() -> presenter.home(null));
        assertThatNullPointerException().isThrownBy(() -> presenter.standings(null));
        assertThatNullPointerException().isThrownBy(() -> presenter.squad(null));
    }

    @Test
    void composingTheViewsDoesNotChangeTheSeason() {
        Season season = new Season(singleGroupLeague("Rossi"));
        closeRoundsWhereTheUserLoses(season, 2);
        List<List<MatchResult>> before = season.closedResults();

        presenter.home(season);
        presenter.standings(season);
        presenter.squad(season);

        assertThat(season.closedResults()).isEqualTo(before);
        assertThat(season.closedRoundCount()).isEqualTo(2);
    }

    @Test
    void managementReturnsTheViewOfTheApprovalOfTheSeason() {
        Season season = new Season(singleGroupLeague("Rossi"));

        ManagementView view = presenter.management(season);

        assertThat(view.title()).isEqualTo("Dirigenza");
        assertThat(view.valueLine()).isEqualTo("Gradimento: 50 su 100");
        assertThat(view.bandLine()).isEqualTo("Tiepida");
    }

    private int positionOf(Season season, LeagueGroup group, String teamName) {
        Standings standings = calculator.calculate(season, group);
        return standings.rows().stream()
                .filter(row -> row.teamName().equals(teamName))
                .findFirst()
                .orElseThrow()
                .position();
    }

    @Test
    void theFinancesOfASeasonWithAnOpenEconomyAreComposedByTheFinancesPresenter() {
        Season season = ContractSeasons.startedWithEconomy();

        FinancesView view = presenter.finances(season);

        assertThat(view.title()).isEqualTo("Conti");
        assertThat(view.balanceLine()).startsWith("Saldo: ");
    }

    @Test
    void theFinancesOfASeasonWithoutEconomyAreRefused() {
        Season season = ContractSeasons.startedWithoutEconomy();

        assertThatIllegalStateException()
                .isThrownBy(() -> presenter.finances(season))
                .withMessageContaining("no open economy");
    }

    @Test
    void theSquadOfTheUserMarksOnlyTheExpiringContractsWithC() {
        Season season = ContractSeasons.startedWithEconomy();
        ContractSeasons.giveEveryUserPlayerAContract(season, 100, PlayerContract.MAX_YEARS);
        ContractSeasons.giveUserPlayerAContract(season, 0, new PlayerContract(100, PlayerContract.EXPIRING_YEARS));
        String expiringName = ContractSeasons.userPlayer(season, 0).name();

        SquadView view = presenter.squad(season);

        Map<String, String> marks = marksOf(view);
        assertThat(marks.get(expiringName)).isEqualTo("C");
        assertThat(marks.entrySet().stream().filter(entry -> !entry.getKey().equals(expiringName)))
                .allSatisfy(entry -> assertThat(entry.getValue()).isEmpty());
    }

    @Test
    void theSquadOfASeasonWithoutEconomyHasNoMarks() {
        Season season = ContractSeasons.startedWithoutEconomy();

        SquadView view = presenter.squad(season);

        assertThat(marksOf(view).values()).allSatisfy(mark -> assertThat(mark).isEmpty());
    }

    @Test
    void theSquadOfAnotherTeamNeverHasMarksEvenWithItsContractsExpiring() {
        Season season = ContractSeasons.startedWithEconomy();

        SquadView view = presenter.squadOf(season, ContractSeasons.OTHER);

        assertThat(marksOf(view).values()).allSatisfy(mark -> assertThat(mark).isEmpty());
    }

    @Test
    void thePlayerSheetOfTheUserHasTheContractAndThoseOfOthersDoNot() {
        Season season = ContractSeasons.startedWithEconomy();
        ContractSeasons.giveUserPlayerAContract(season, 0, new PlayerContract(420, 2));

        PlayerDetailView ofTheUser = presenter.playerDetail(season, 0);
        PlayerDetailView ofAnother = presenter.playerDetailOf(season, ContractSeasons.OTHER, 0);

        assertThat(ofTheUser.contract().contractLine()).isEqualTo("420K l'anno, ancora 2 anni");
        assertThat(ofAnother.contract()).isEqualTo(ContractView.none());
    }

    @Test
    void thePlayerSheetOfASeasonWithoutEconomyHasNoContract() {
        Season season = ContractSeasons.startedWithoutEconomy();

        PlayerDetailView view = presenter.playerDetail(season, 0);

        assertThat(view.contract()).isEqualTo(ContractView.none());
    }

    @Test
    void signingARenewalChangesTheSheetAndNotTheAccountNorTheCurrentContract() {
        Season season = ContractSeasons.startedWithEconomy();
        ContractSeasons.giveUserPlayerAContract(season, 0, new PlayerContract(420, PlayerContract.EXPIRING_YEARS));
        PlayerDetailView before = presenter.playerDetail(season, 0);
        int balanceBefore = season.economy().account(ContractSeasons.USER).balanceThousands();
        int payrollBefore = ContractSeasons.userPayroll(season);

        RenewalResponseView response = presenter.renewContract(season, 0);

        assertThat(before.contract().renewalOffered()).isFalse();
        assertThat(before.negotiation().offerEnabled()).isTrue();
        assertThat(response.text()).isEqualTo("Rinnovo firmato");
        assertThat(response.player().contract().renewalOffered()).isFalse();
        assertThat(response.player().contract().expiryLine()).startsWith("Rinnovo firmato: ");
        assertThat(response.player().contract().contractLine()).isEqualTo(before.contract().contractLine());
        assertThat(response.player().name()).isEqualTo(before.name());
        assertThat(season.economy().account(ContractSeasons.USER).balanceThousands()).isEqualTo(balanceBefore);
        assertThat(ContractSeasons.userPayroll(season)).isEqualTo(payrollBefore);
    }

    @Test
    void aSecondSignatureAnswersThatTheRenewalIsAlreadySignedAndKeepsTheSheet() {
        Season season = ContractSeasons.startedWithEconomy();
        ContractSeasons.giveUserPlayerAContract(season, 0, new PlayerContract(420, PlayerContract.EXPIRING_YEARS));
        RenewalResponseView first = presenter.renewContract(season, 0);

        RenewalResponseView second = presenter.renewContract(season, 0);

        assertThat(second.text()).isEqualTo("Il rinnovo è già stato firmato");
        assertThat(second.player()).isEqualTo(first.player());
    }

    @Test
    void signingWithoutAnOpenEconomyAnswersThatTheAccountsAreClosedAndShowsNoContract() {
        Season season = ContractSeasons.startedWithoutEconomy();

        RenewalResponseView response = presenter.renewContract(season, 0);

        assertThat(response.text()).isEqualTo("In questa lega i conti non sono aperti");
        assertThat(response.player().contract()).isEqualTo(ContractView.none());
    }

    @Test
    void signingForAnIndexOutsideTheRosterIsRefused() {
        Season season = ContractSeasons.startedWithEconomy();

        assertThatIllegalArgumentException().isThrownBy(() -> presenter.renewContract(season, 99));
    }

    @Test
    void anOfferUnderTheRequestLowersItAndTheSheetShowsTheNewRequestAndTheMood() {
        Season season = seasonWithTalks(openTalks(3, 0));

        RenewalResponseView response = presenter.offerRenewal(season, 0, 2, 910);

        assertThat(response.text()).isEqualTo("Il giocatore scende a 974K l'anno");
        assertThat(response.player().negotiation().requestLine()).isEqualTo("Chiede 974K l'anno");
        assertThat(response.player().negotiation().moodLine()).isEqualTo("Spazientito");
        assertThat(response.player().negotiation().selectedYears()).isEqualTo(2);
        assertThat(response.player().contract().renewalOffered()).isFalse();
    }

    @Test
    void anOfferAtTheRequestSignsTheRenewalAndTheSheetHasNoNegotiationAnymore() {
        Season season = seasonWithTalks(openTalks(3, 0));
        int balanceBefore = season.economy().account(ContractSeasons.USER).balanceThousands();
        int payrollBefore = ContractSeasons.userPayroll(season);

        RenewalResponseView response = presenter.offerRenewal(season, 0, 2, 1008);

        assertThat(response.text()).isEqualTo("Accordo raggiunto: rinnovo firmato a 1.008K l'anno");
        assertThat(response.player().contract().expiryLine())
                .isEqualTo("Rinnovo firmato: 1.008K l'anno per 2 anni dalla prossima stagione");
        assertThat(response.player().negotiation()).isEqualTo(NegotiationView.none());
        assertThat(season.negotiations().talks().entries()).isEmpty();
        assertThat(season.economy().account(ContractSeasons.USER).balanceThousands()).isEqualTo(balanceBefore);
        assertThat(ContractSeasons.userPayroll(season)).isEqualTo(payrollBefore);
    }

    @Test
    void anOffensiveOfferLeavesTheRequestWhereItWas() {
        Season season = seasonWithTalks(openTalks(3, 0));

        RenewalResponseView response = presenter.offerRenewal(season, 0, 2, 500);

        assertThat(response.text()).isEqualTo("Il giocatore non si muove: la richiesta resta a 1.008K l'anno");
        assertThat(response.player().negotiation().requestLine()).isEqualTo("Chiede 1.008K l'anno");
        assertThat(response.player().negotiation().moodLine()).startsWith("Stanco di trattare");
    }

    @Test
    void anOfferThatEndsThePatienceBreaksTheTalkAndTheSheetTellsWhenItCanBeReopened() {
        Season season = seasonWithTalks(openTalks(1, 0));

        RenewalResponseView response = presenter.offerRenewal(season, 0, 2, 910);
        NegotiationView negotiation = response.player().negotiation();

        assertThat(response.text()).isEqualTo("Offerta rifiutata: il giocatore rompe la trattativa");
        assertThat(negotiation.reopenLine()).isEqualTo("Trattativa rotta: riapribile dopo la giornata 4");
        assertThat(negotiation.offerEnabled()).isFalse();
        assertThat(negotiation.requestLine()).isEmpty();
    }

    @Test
    void theThirdBreakClosesTheTalkAndTheSheetSaysThePlayerWillLeave() {
        Season season = seasonWithTalks(openTalks(1, 2));

        RenewalResponseView response = presenter.offerRenewal(season, 0, 2, 1000);

        assertThat(response.text())
                .isEqualTo("Il giocatore chiude la trattativa: non rinnoverà e lascerà la squadra a fine stagione");
        assertThat(response.player().negotiation().reopenLine()).startsWith("Trattativa chiusa");
    }

    @Test
    void reopeningABrokenTalkReopenableNowAnswersAndShowsTheOpenTalkAgain() {
        Season season = seasonWithTalks(brokenTalks(2));
        closeRoundsWhereTheUserLoses(season, 2);

        RenewalResponseView response = presenter.reopenTalks(season, 0);

        assertThat(response.text()).isEqualTo("La trattativa è riaperta");
        assertThat(response.player().negotiation().offerEnabled()).isTrue();
        assertThat(response.player().negotiation().reopenEnabled()).isFalse();
        assertThat(response.player().negotiation().motiveLines()).contains("Trattativa rotta +10%");
    }

    @Test
    void everyRefusalToOfferOrToReopenHasItsText() {
        Season mustReopen = seasonWithTalks(brokenTalks(2));
        closeRoundsWhereTheUserLoses(mustReopen, 2);
        Season waiting = seasonWithTalks(brokenTalks(4));
        closeRoundsWhereTheUserLoses(waiting, 2);
        Season neverAgain = seasonWithTalks(brokenTalks(ContractSeasons.ROUNDS_OF_A_GROUP_OF_FOUR));
        closeRoundsWhereTheUserLoses(neverAgain, 2);
        Season notBroken = seasonWithTalks(openTalks(3, 0));
        Season closed = seasonWithTalks(closedTalks());

        assertThat(presenter.offerRenewal(mustReopen, 0, 2, 900).text())
                .isEqualTo("La trattativa è rotta: riaprila prima di fare un'offerta");
        assertThat(presenter.reopenTalks(waiting, 0).text())
                .isEqualTo("La trattativa è rotta: attendi ancora qualche giornata prima di riaprirla");
        assertThat(presenter.reopenTalks(neverAgain, 0).text())
                .isEqualTo("La trattativa non è più riapribile in questa stagione");
        assertThat(presenter.reopenTalks(notBroken, 0).text()).isEqualTo("La trattativa non è rotta");
        assertThat(presenter.offerRenewal(closed, 0, 2, 900).text())
                .isEqualTo("La trattativa è chiusa: il giocatore non rinnoverà");
    }

    @Test
    void theRefusalsOfTheContractHaveTheirTextAndAnEmptyNegotiation() {
        Season lasting = ContractSeasons.startedWithEconomy();
        ContractSeasons.giveUserPlayerAContract(lasting, 0, new PlayerContract(420, 2));
        Season renewed = seasonWithTalks(openTalks(3, 0));
        presenter.offerRenewal(renewed, 0, 2, 1008);
        Season withoutEconomy = ContractSeasons.startedWithoutEconomy();

        assertThat(presenter.offerRenewal(lasting, 0, 2, 900).text()).isEqualTo("Il contratto non è in scadenza");
        assertThat(presenter.offerRenewal(renewed, 0, 2, 900).text()).isEqualTo("Il rinnovo è già stato firmato");
        assertThat(presenter.reopenTalks(withoutEconomy, 0).text())
                .isEqualTo("In questa lega i conti non sono aperti");
        assertThat(presenter.offerRenewal(lasting, 0, 2, 900).player().negotiation())
                .isEqualTo(NegotiationView.none());
    }

    @Test
    void theSheetOfTheUserWithAnExpiringContractHasTheNegotiationAndThoseOfOthersDoNot() {
        Season season = seasonWithTalks(openTalks(3, 0));

        PlayerDetailView ofTheUser = presenter.playerDetail(season, 0);
        PlayerDetailView ofAnother = presenter.playerDetailOf(season, ContractSeasons.OTHER, 0);

        assertThat(ofTheUser.negotiation().offerEnabled()).isTrue();
        assertThat(ofTheUser.contract().renewalOffered()).isFalse();
        assertThat(ofAnother.negotiation()).isEqualTo(NegotiationView.none());
    }

    @Test
    void theSheetWithAChosenTermShowsThatTermWithoutChangingTheSeason() {
        Season season = seasonWithTalks(openTalks(3, 0));

        PlayerDetailView chosen = presenter.playerDetail(season, 0, 3);
        PlayerDetailView standard = presenter.playerDetail(season, 0);

        assertThat(chosen.negotiation().selectedYears()).isEqualTo(3);
        assertThat(chosen.negotiation().requestLine()).isEqualTo("Chiede 1.104K l'anno");
        assertThat(standard.negotiation().selectedYears()).isEqualTo(2);
        assertThat(season.negotiations().talks().entries()).hasSize(1);
    }

    @Test
    void anOfferForAnIndexOutsideTheRosterIsRefused() {
        Season season = ContractSeasons.startedWithEconomy();

        assertThatIllegalArgumentException().isThrownBy(() -> presenter.offerRenewal(season, 99, 2, 900));
        assertThatIllegalArgumentException().isThrownBy(() -> presenter.reopenTalks(season, 99));
    }

    private static Season seasonWithTalks(RenewalTalks talks) {
        Season season = ContractSeasons.startedWithEconomy();
        ContractSeasons.giveUserPlayerAContract(season, 0, new PlayerContract(420, PlayerContract.EXPIRING_YEARS));
        PlayerId id = ContractSeasons.userId(season, 0);
        SeasonNegotiations negotiations = season.negotiations();
        TalksBook book = negotiations.talks().with(id, talks);
        season.recordNegotiations(negotiations.withTalks(book));
        return season;
    }

    private static RenewalTalks openTalks(int patience, int breaks) {
        return new RenewalTalks(NegotiationPhase.OPEN, talksPrices(), RenewalTalks.FULL_GAP_PERMILLE, patience, 3,
                breaks, 0, 2);
    }

    private static RenewalTalks brokenTalks(int reopenAfterRounds) {
        return new RenewalTalks(NegotiationPhase.BROKEN, talksPrices(), RenewalTalks.FULL_GAP_PERMILLE, 0, 3, 1,
                reopenAfterRounds, 2);
    }

    private static RenewalTalks closedTalks() {
        return new RenewalTalks(NegotiationPhase.CLOSED, talksPrices(), RenewalTalks.FULL_GAP_PERMILLE, 0, 3, 2, 0,
                2);
    }

    private static RenewalPrices talksPrices() {
        List<DemandMotive> noMotives = List.of();
        List<TermPrice> terms = List.of(new TermPrice(1, 950, 1104), new TermPrice(2, 940, 1008),
                new TermPrice(3, 950, 1104));
        return new RenewalPrices(2, noMotives, terms);
    }

    private static Map<String, String> marksOf(SquadView view) {
        Map<String, String> marks = new TreeMap<>();
        for (SquadGroupView group : view.groups()) {
            for (SquadPlayerView player : group.players()) {
                marks.put(player.name(), player.contractMark());
            }
        }
        return marks;
    }

    private static String tierText(TeamTier tier) {
        return switch (tier) {
            case STRONG -> "forte";
            case MEDIUM -> "media";
            case WEAK -> "debole";
        };
    }

    private static String ambitionOf(List<TeamChoiceLineView> lines, String teamName) {
        return lines.stream()
                .filter(line -> line.teamName().equals(teamName))
                .findFirst()
                .orElseThrow()
                .ambitionLabel();
    }

    private static List<Object> summaryOf(StandingsLineView line) {
        return List.of(line.position(), line.teamName(), line.played(), line.wins(), line.draws(), line.losses(),
                line.goalsFor(), line.goalsAgainst(), line.points());
    }

    private static List<Object> summaryOf(StandingsRow row) {
        return List.of(row.position(), row.teamName(), row.played(), row.wins(), row.draws(), row.losses(),
                row.goalsFor(), row.goalsAgainst(), row.points());
    }

    private static StarRater leagueStarRater() {
        StarScale scale = StarScaleDeriver.standard().derive(LeagueProfile.defaults());
        return new StarRater(scale);
    }

    private static List<SquadPlayerView> rosterLines(SquadView view) {
        return view.groups().stream()
                .flatMap(group -> group.players().stream())
                .filter(line -> !line.youth())
                .toList();
    }

    private int starsOfRosterPlayer(Season season, int rosterIndex) {
        return rosterLines(presenter.squad(season)).stream()
                .filter(line -> line.index() == rosterIndex)
                .findFirst()
                .orElseThrow()
                .stars();
    }

    private static List<Player> mixedRoster() {
        return List.of(
                weakPlayer("F debole 1", Role.FORWARD),
                strongPlayer("M forte", Role.MIDFIELDER),
                weakPlayer("G debole", Role.GOALKEEPER),
                strongPlayer("F forte", Role.FORWARD),
                weakPlayer("D debole", Role.DEFENDER),
                weakPlayer("M debole", Role.MIDFIELDER),
                weakPlayer("F debole 2", Role.FORWARD));
    }

    private static Player strongPlayer(String name, Role role) {
        return new Player(name, role, Player.DEFAULT_AGE, STRONG_ATTRIBUTES);
    }

    private static Player weakPlayer(String name, Role role) {
        return new Player(name, role, Player.DEFAULT_AGE, WEAK_ATTRIBUTES);
    }

    private static League leagueWithTheUserRoster(List<Player> roster) {
        Squad plainSquad = TestSquads.squad("Rossi");
        Squad squad = new Squad("Rossi", plainSquad.coach(), roster);
        LeagueTeam userTeam = new LeagueTeam(squad, TeamTier.MEDIUM);
        List<LeagueTeam> otherTeams = TestSquads.teams("Verdi", "Blu", "Gialli");
        List<LeagueTeam> teams = Stream.concat(Stream.of(userTeam), otherTeams.stream())
                .toList();
        SeasonCalendar calendar = TestSquads.doubleRoundRobinOfFour("Rossi", "Verdi", "Blu", "Gialli");
        LeagueGroup group = new LeagueGroup("A", 1, teams, calendar);
        return new League(LEAGUE_SEED, List.of(group), "Rossi");
    }

    private static League leagueWithTheUserPlayer(String division, TeamTier tier, Player player) {
        Squad plainSquad = TestSquads.squad("Rossi");
        List<Player> plainPlayers = plainSquad.players();
        List<Player> players = Stream.concat(plainPlayers.stream().limit(PLAIN_PLAYERS_KEPT), Stream.of(player))
                .toList();
        Squad squad = new Squad("Rossi", plainSquad.coach(), players);
        LeagueTeam userTeam = new LeagueTeam(squad, tier);
        List<LeagueTeam> otherTeams = TestSquads.teams("Verdi", "Blu", "Gialli");
        List<LeagueTeam> teams = Stream.concat(Stream.of(userTeam), otherTeams.stream())
                .toList();
        SeasonCalendar calendar = TestSquads.doubleRoundRobinOfFour("Rossi", "Verdi", "Blu", "Gialli");
        LeagueGroup group = new LeagueGroup(division, 1, teams, calendar);
        return new League(LEAGUE_SEED, List.of(group), "Rossi");
    }

    private static Fixture firstCrossGroupTieOfTheTwoSeriesCup() {
        League league = CupSeasons.twoSeriesLeague(null);
        Season season = CupSeasons.firstTurnWaitingInTwoSeries(league);
        CupDraw draw = CupDrawer.standard().draw(league.seed(), 1, season.cupSurvivors());
        return draw.ties().stream()
                .filter(tie -> groupOfTeam(league, tie.home()) != groupOfTeam(league, tie.away()))
                .findFirst()
                .orElseThrow();
    }

    private static LeagueGroup groupOfTeam(League league, String teamName) {
        return league.groups().stream()
                .filter(group -> group.teamNames().contains(teamName))
                .findFirst()
                .orElseThrow();
    }

    private static Fixture firstTieOfTheFirstCupTurn() {
        Season season = CupSeasons.firstTurnWaiting(singleGroupLeague("Rossi"), Absences.none());
        CupDraw draw = CupDrawer.standard().draw(LEAGUE_SEED, 1, season.cupSurvivors());
        return draw.ties().get(0);
    }

    private static League singleGroupLeague(String userTeamName) {
        LeagueGroup group = TestSquads.groupOfFour("A", 1, "Rossi", "Verdi", "Blu", "Gialli");
        return new League(LEAGUE_SEED, List.of(group), userTeamName);
    }

    private static League threeGroupLeague(String userTeamName) {
        LeagueGroup first = TestSquads.groupOfFour("A", 1, "Rossi", "Verdi", "Blu", "Gialli");
        LeagueGroup second = TestSquads.groupOfFour("B", 1, "Neri", "Bianchi", "Viola", "Rosa");
        LeagueGroup third = TestSquads.groupOfFour("B", 2, "Lilla", "Arancio", "Grigi", "Marroni");
        return new League(LEAGUE_SEED, List.of(first, second, third), userTeamName);
    }

    private static League generatedLeague() {
        TierBand strong = new TierBand(TeamTier.STRONG, 2, 70, 76);
        TierBand medium = new TierBand(TeamTier.MEDIUM, 2, 62, 69);
        TierBand weak = new TierBand(TeamTier.WEAK, 2, 55, 61);
        DivisionProfile division = new DivisionProfile("A", 2, List.of(strong, medium, weak), 0);
        AgeProfile ageProfile = AgeProfile.defaults();
        LeagueProfile profile = new LeagueProfile(List.of(division), 3, 40, 70, ageProfile);
        return LeagueFactory.standard().create(profile, LEAGUE_SEED);
    }

    @Test
    void buyingAMarketPlayerAddsHimToTheRosterAndChargesExactlyTheQuote() {
        Season season = seasonWithRichUserAndMarket();
        String userTeam = season.league().userTeamName();
        MarketLineView line = presenter.market(season, MarketFilterView.all()).lines().getFirst();
        PlayerId id = PlayerId.of(line.playerId());
        String totalLine = presenter.marketPlayerDetail(season, id).transfer().totalLine();
        int balanceBefore = balanceOf(season, userTeam);

        TransferResponseView response = presenter.buyPlayer(season, id);

        int charged = balanceBefore - balanceOf(season, userTeam);
        MoneyFormatter money = new MoneyFormatter(LeaguePresenter.italianMessages());
        assertThat(response.response()).isEqualTo("Giocatore acquistato");
        assertThat(response.detail().name()).isEqualTo(line.name());
        assertThat(season.league().teamNameOf(id)).contains(userTeam);
        assertThat(totalLine).isEqualTo("Costo totale: " + money.formatPlayerAmount(charged));
    }

    @Test
    void aRefusedPurchaseKeepsTheMarketSheetAndSaysWhy() {
        Season season = seasonWithRichUserAndMarket();
        String userTeam = season.league().userTeamName();
        forceBalance(season, userTeam, 0);
        MarketLineView line = presenter.market(season, MarketFilterView.all()).lines().getFirst();
        PlayerId id = PlayerId.of(line.playerId());

        TransferResponseView response = presenter.buyPlayer(season, id);

        assertThat(response.response()).isEqualTo("Il saldo non basta per prezzo e stipendio delle giornate rimaste");
        assertThat(response.detail().transfer().purchaseOffered()).isFalse();
        assertThat(season.league().teamNameOf(id).filter(userTeam::equals)).isEmpty();
    }

    @Test
    void listingAndWithdrawingFromTheSheetReturnTheUpdatedSheet() {
        Season season = seasonWithRichUserAndMarket();
        int index = firstIndexOfUserPlayerWith(season, Role.DEFENDER);

        TransferResponseView listed = presenter.listPlayer(season, index, 60);
        TransferResponseView withdrawn = presenter.withdrawPlayer(season, index);

        assertThat(listed.response()).isEqualTo("Giocatore messo in vendita");
        assertThat(listed.detail().sale().listed()).isTrue();
        assertThat(listed.detail().sale().withdrawLabel()).isEqualTo("Ritira dal mercato");
        assertThat(withdrawn.response()).isEqualTo("Giocatore ritirato dal mercato");
        assertThat(withdrawn.detail().sale().listed()).isFalse();
        assertThat(withdrawn.detail().sale().saleOffered()).isTrue();
    }

    @Test
    void theSquadMarksOnlyThePlayersTheUserPutOnSale() {
        Season season = seasonWithRichUserAndMarket();
        int index = firstIndexOfUserPlayerWith(season, Role.DEFENDER);
        presenter.listPlayer(season, index, 60);

        SquadView view = presenter.squad(season);

        List<SquadPlayerView> players = view.groups().stream()
                .flatMap(group -> group.players().stream())
                .toList();
        assertThat(players).filteredOn(player -> !player.saleMark().isEmpty())
                .extracting(SquadPlayerView::index)
                .containsExactly(index);
        assertThat(players.stream().filter(player -> player.index() == index).findFirst().orElseThrow().saleMark())
                .isEqualTo("V");
    }

    @Test
    void theMarketSheetOfAUserPlayerIsHisRosterSheet() {
        Season season = seasonWithRichUserAndMarket();
        LeagueTeam user = season.league().teamNamed(season.league().userTeamName());
        int index = firstIndexOfUserPlayerWith(season, Role.DEFENDER);
        PlayerId id = user.playerIds().get(index);

        PlayerDetailView marketSheet = presenter.marketPlayerDetail(season, id);

        assertThat(marketSheet).isEqualTo(presenter.playerDetail(season, index));
        assertThat(marketSheet.transfer()).isEqualTo(TransferSectionView.none());
    }

    @Test
    void aFreeAgentSheetOffersThePurchaseAndHasNoContractOfHisOwn() {
        Season season = seasonWithRichUserAndMarket();
        PlayerId id = season.market().freeAgents().getFirst().id();

        PlayerDetailView sheet = presenter.marketPlayerDetail(season, id);

        assertThat(sheet.transfer().purchaseOffered()).isTrue();
        assertThat(sheet.transfer().sellerLine()).isEqualTo("svincolato");
        assertThat(sheet.contract()).isEqualTo(ContractView.none());
        assertThat(sheet.sale()).isEqualTo(SaleSectionView.none());
    }

    private Season seasonWithRichUserAndMarket() {
        League league = realLeague();
        String firstTeam = league.groups().getFirst().teams().getFirst().name();
        Season season = FirstSeasonStarter.standard().start(league.withUserTeam(firstTeam));
        forceBalance(season, firstTeam, 1_000_000_000);
        return season;
    }

    private void forceBalance(Season season, String team, int balanceThousands) {
        LeagueEconomy economy = season.economy();
        ClubAccount opened = economy.account(team);
        List<FinancialMovement> noMovements = List.of();
        ClubAccount forced = new ClubAccount(opened.size(), balanceThousands, noMovements);
        season.recordEconomy(economy.withAccount(team, forced));
    }

    private int balanceOf(Season season, String team) {
        return season.economy().account(team).balanceThousands();
    }

    private int firstIndexOfUserPlayerWith(Season season, Role role) {
        LeagueTeam user = season.league().teamNamed(season.league().userTeamName());
        List<Player> players = user.squad().players();
        return IntStream.range(0, players.size())
                .filter(index -> players.get(index).role() == role)
                .findFirst()
                .orElseThrow();
    }

    private static League realLeague() {
        return LeagueFactory.standard().create(LeagueProfile.defaults(), LEAGUE_SEED);
    }

    private static void closeRoundsWhereTheUserLoses(Season season, int roundCount) {
        IntStream.range(0, roundCount)
                .forEach(round -> closeNextRoundWhereTheUserLoses(season));
    }

    private static void closeNextRoundWhereTheUserLoses(Season season) {
        int round = season.nextRound();
        String userTeamName = season.league().userTeamName();
        List<MatchResult> results = season.league().groups().stream()
                .flatMap(group -> group.calendar().fixturesOf(round).stream())
                .map(fixture -> resultWhereTheUserLoses(round, fixture, userTeamName))
                .toList();
        season.closeRound(results);
    }

    private static MatchResult resultWhereTheUserLoses(int round, Fixture fixture, String userTeamName) {
        if (fixture.home().equals(userTeamName)) {
            return new MatchResult(round, fixture.home(), fixture.away(), 0, 1);
        }
        if (fixture.away().equals(userTeamName)) {
            return new MatchResult(round, fixture.home(), fixture.away(), 1, 0);
        }
        return new MatchResult(round, fixture.home(), fixture.away(), 0, 0);
    }
}
