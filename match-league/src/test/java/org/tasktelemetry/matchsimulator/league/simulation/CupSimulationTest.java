package org.tasktelemetry.matchsimulator.league.simulation;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;
import static org.assertj.core.api.Assertions.assertThatIllegalStateException;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.OptionalInt;

import org.junit.jupiter.api.Test;
import org.tasktelemetry.matchsimulator.engine.agents.AgentMatchEngine;
import org.tasktelemetry.matchsimulator.engine.config.EngineConfig;
import org.tasktelemetry.matchsimulator.engine.config.agents.AgentEngineConfig;
import org.tasktelemetry.matchsimulator.league.availability.Absences;
import org.tasktelemetry.matchsimulator.league.availability.TeamIncident;
import org.tasktelemetry.matchsimulator.league.cup.CupDraw;
import org.tasktelemetry.matchsimulator.league.cup.CupDrawer;
import org.tasktelemetry.matchsimulator.league.generation.AgeProfile;
import org.tasktelemetry.matchsimulator.league.generation.DivisionProfile;
import org.tasktelemetry.matchsimulator.league.generation.LeagueFactory;
import org.tasktelemetry.matchsimulator.league.generation.LeagueProfile;
import org.tasktelemetry.matchsimulator.league.generation.TierBand;
import org.tasktelemetry.matchsimulator.league.management.morale.TeamStrengthFactorRule;
import org.tasktelemetry.matchsimulator.league.model.Cup;
import org.tasktelemetry.matchsimulator.league.model.CupDecision;
import org.tasktelemetry.matchsimulator.league.model.CupSchedule;
import org.tasktelemetry.matchsimulator.league.model.CupTie;
import org.tasktelemetry.matchsimulator.league.model.CupTurnResult;
import org.tasktelemetry.matchsimulator.league.model.ExternalMatchResult;
import org.tasktelemetry.matchsimulator.league.model.Fixture;
import org.tasktelemetry.matchsimulator.league.model.League;
import org.tasktelemetry.matchsimulator.league.model.MatchResult;
import org.tasktelemetry.matchsimulator.league.model.PlayerId;
import org.tasktelemetry.matchsimulator.league.model.Season;
import org.tasktelemetry.matchsimulator.league.model.TeamTier;
import org.tasktelemetry.matchsimulator.league.rating.SeasonPerformance;

class CupSimulationTest {

    private static final long LEAGUE_SEED = 77L;
    private static final int TEAM_COUNT = 8;
    private static final int ROUND_COUNT = 6;
    private static final int TURN_COUNT = 3;
    private static final int PARALLEL_THREADS = 4;

    private final LeagueSimulator simulator = LeagueSimulator.standard();

    @Test
    void aWholeSeasonWithoutTheUserClosesEveryRoundAndEveryCupTurnWithASingleWinner() {
        Season season = Season.started(smallLeague());

        simulator.simulateSeason(season);

        assertThat(season.isOver()).isTrue();
        assertThat(season.pendingCupTurn()).isEmpty();
        assertThat(season.cup().isComplete()).isTrue();
        assertThat(season.cup().closedTurns()).hasSize(TURN_COUNT);
        assertThat(tiesOf(season)).hasSize(TEAM_COUNT - 1);
        assertThat(season.cupSurvivors()).containsExactly(season.cup().winner().orElseThrow());
    }

    @Test
    void theTurnsHaveTheTiesOfTheDrawAndTheLosersAreEliminated() {
        Season season = Season.started(smallLeague());

        simulator.simulateSeason(season);

        List<CupTurnResult> turns = season.cup().closedTurns();
        assertThat(turns).extracting(turn -> turn.ties().size()).containsExactly(4, 2, 1);
        for (CupTurnResult turn : turns) {
            assertThat(turn.byes()).isEmpty();
        }
    }

    @Test
    void someTiesAreDecidedAfterRegulationTimeAndTheirGoalsAreCoherentWithTheDecision() {
        Season season = Season.started(smallLeague());

        simulator.simulateSeason(season);

        List<CupTie> beyondRegulationTime = tiesOf(season).stream()
                .filter(tie -> tie.decision() != CupDecision.FULL_TIME)
                .toList();
        assertThat(beyondRegulationTime).isNotEmpty();
        for (CupTie tie : beyondRegulationTime) {
            boolean levelAfterPlay = tie.homeGoals() == tie.awayGoals();
            assertThat(levelAfterPlay).isEqualTo(tie.decision() == CupDecision.PENALTIES);
        }
    }

    @Test
    void roundsAndCupTurnsPlayedInParallelGiveTheSameSeasonAsOneMatchAtATime() {
        AgentMatchEngine engine = new AgentMatchEngine(EngineConfig.defaults(), AgentEngineConfig.defaults());
        LeagueSimulator oneAtATime = simulator.playingOn(engine, MatchRunner.inSequence());
        LeagueSimulator together = simulator.playingOn(engine, MatchRunner.onThreads(PARALLEL_THREADS));
        Season expected = Season.started(smallLeague());
        Season season = Season.started(smallLeague());

        oneAtATime.simulateSeason(expected);
        together.simulateSeason(season);

        assertThat(season.closedResults()).isEqualTo(expected.closedResults());
        assertThat(season.cup().closedTurns()).isEqualTo(expected.cup().closedTurns());
        assertThat(season.absences()).isEqualTo(expected.absences());
    }

    @Test
    void theCupDoesNotChangeTheLeagueResultsNorTheAbsences() {
        League league = smallLeague();
        Season withoutCup = new Season(league);
        Season withCup = Season.started(league);
        LeagueSimulator withoutMorale = LeagueSimulator.standard(TeamStrengthFactorRule.withoutMorale());

        withoutMorale.simulateSeason(withoutCup);
        withoutMorale.simulateSeason(withCup);

        assertThat(withCup.closedResults()).isEqualTo(withoutCup.closedResults());
        assertThat(withCup.absences()).isEqualTo(withoutCup.absences());
    }

    @Test
    void aSeasonWithoutTheCupIsSimulatedWithoutAnyCupTurn() {
        Season season = new Season(smallLeague());

        simulator.simulateSeason(season);

        assertThat(season.isOver()).isTrue();
        assertThat(season.cup()).isEqualTo(Cup.none());
    }

    @Test
    void theSameLeagueGivesTheSameCupEveryTime() {
        Season first = Season.started(smallLeague());
        Season second = Season.started(smallLeague());

        simulator.simulateSeason(first);
        LeagueSimulator.standard().simulateSeason(second);

        assertThat(second.cup()).isEqualTo(first.cup());
    }

    @Test
    void roundByRoundGivesTheSameCupAsTheWholeSeason() {
        Season whole = Season.started(smallLeague());
        Season stepped = Season.started(smallLeague());

        simulator.simulateSeason(whole);
        while (!stepped.isOver()) {
            simulator.simulateRound(stepped);
        }

        assertThat(stepped.cup()).isEqualTo(whole.cup());
    }

    @Test
    void aTurnDueAfterTheRoundIsPlayedByTheRoundSimulationItself() {
        Season season = Season.started(smallLeague());

        simulator.simulateRound(season);

        assertThat(season.closedRoundCount()).isEqualTo(1);
        assertThat(season.pendingCupTurn()).isEmpty();
        assertThat(season.cup().closedTurns()).hasSize(1);
    }

    @Test
    void theTurnOfTheUserStaysWaitingAndPlayCupTurnClosesItWithTheOtherTiesSimulated() {
        League league = leagueWithUser();
        Season reference = Season.started(league);
        simulator.simulateRound(reference);
        CupTurnResult simulatedTurn = reference.cup().closedTurns().get(0);
        CupTie userTie = tieOfTeam(simulatedTurn, league.userTeamName());
        Season waiting = seasonWithTheFirstRoundPlayedByTheUser(league);

        assertThat(waiting.pendingCupTurn()).isEqualTo(OptionalInt.of(1));
        assertThat(waiting.cup().closedTurns()).isEmpty();

        simulator.playCupTurn(waiting, userTie);

        assertThat(waiting.pendingCupTurn()).isEmpty();
        assertThat(waiting.cup().closedTurns()).containsExactly(simulatedTurn);
    }

    @Test
    void playCupTurnClosesTheTurnWithoutClosingARoundNorTouchingAbsencesAndRatings() {
        League league = leagueWithUser();
        Season reference = Season.started(league);
        simulator.simulateRound(reference);
        CupTie userTie = tieOfTeam(reference.cup().closedTurns().get(0), league.userTeamName());
        Season waiting = seasonWithTheFirstRoundPlayedByTheUser(league);
        int closedRounds = waiting.closedRoundCount();
        Absences absencesBefore = waiting.absences();
        Map<PlayerId, SeasonPerformance> ratingsBefore = Map.copyOf(waiting.ratings().entries());

        simulator.playCupTurn(waiting, userTie);

        assertThat(waiting.cup().closedTurns()).hasSize(1);
        assertThat(waiting.closedRoundCount()).isEqualTo(closedRounds);
        assertThat(waiting.absences()).isEqualTo(absencesBefore);
        assertThat(waiting.ratings().entries()).isEqualTo(ratingsBefore);
    }

    @Test
    void theResultOfAnotherTieIsRejectedWithoutRegisteringAnything() {
        League league = leagueWithUser();
        Season reference = Season.started(league);
        simulator.simulateRound(reference);
        CupTurnResult simulatedTurn = reference.cup().closedTurns().get(0);
        CupTie anotherTie = tieNotOfTeam(simulatedTurn, league.userTeamName());
        Season waiting = seasonWithTheFirstRoundPlayedByTheUser(league);

        assertThatIllegalArgumentException().isThrownBy(() -> simulator.playCupTurn(waiting, anotherTie));

        assertNothingRegisteredOfTheWaitingTurn(waiting);
    }

    @Test
    void aTieWithTheUserTeamsInvertedIsRejectedWithoutRegisteringAnything() {
        League league = leagueWithUser();
        Season reference = Season.started(league);
        simulator.simulateRound(reference);
        CupTie userTie = tieOfTeam(reference.cup().closedTurns().get(0), league.userTeamName());
        CupTie inverted = invertedTieOf(userTie);
        Season waiting = seasonWithTheFirstRoundPlayedByTheUser(league);

        assertThatIllegalArgumentException().isThrownBy(() -> simulator.playCupTurn(waiting, inverted));

        assertNothingRegisteredOfTheWaitingTurn(waiting);
    }

    @Test
    void playCupTurnIsRejectedWithoutAWaitingTurn() {
        League league = leagueWithUser();
        Season reference = Season.started(league);
        simulator.simulateRound(reference);
        CupTie userTie = tieOfTeam(reference.cup().closedTurns().get(0), league.userTeamName());
        Season beforeTheTurn = Season.started(league);

        assertThatIllegalStateException().isThrownBy(() -> simulator.playCupTurn(beforeTheTurn, userTie));

        assertThat(beforeTheTurn.cup().closedTurns()).isEmpty();
    }

    @Test
    void playCupTurnIsRejectedWhenTheLeagueHasNoUserTeam() {
        League league = smallLeague();
        Season reference = Season.started(league);
        simulator.simulateRound(reference);
        CupTie someTie = reference.cup().closedTurns().get(0).ties().get(0);
        Season waiting = seasonWithClosedRounds(league, 1, Cup.scheduled(scheduleOf()));

        assertThatIllegalStateException().isThrownBy(() -> simulator.playCupTurn(waiting, someTie));

        assertThat(waiting.pendingCupTurn()).isEqualTo(OptionalInt.of(1));
        assertThat(waiting.cup().closedTurns()).isEmpty();
    }

    @Test
    void playCupTurnIsRejectedWhenTheUserIsOutOfTheCup() {
        League league = leagueWithUser();
        Season season = seasonWithTheUserEliminatedInTurnOne(league, 3);
        CupTie anyTie = season.cup().closedTurns().get(0).ties().get(0);

        assertThatIllegalStateException().isThrownBy(() -> simulator.playCupTurn(season, anyTie));

        assertThat(season.cup().closedTurns()).hasSize(1);
        assertThat(season.pendingCupTurn()).isEqualTo(OptionalInt.of(2));
    }

    @Test
    void aTurnWithoutTheUserIsPlayedAloneWhenTheRoundIsClosed() {
        League league = leagueWithUser();
        Season season = seasonWithTheUserEliminatedInTurnOne(league, 2);
        ExternalMatchResult userResult = userDrawOfTheNextRound(season);

        simulator.playRound(season, userResult);

        assertThat(season.closedRoundCount()).isEqualTo(3);
        assertThat(season.pendingCupTurn()).isEmpty();
        assertThat(season.cup().closedTurns()).hasSize(2);
        assertThat(season.cup().closedTurns().get(1).turn()).isEqualTo(2);
    }

    @Test
    void aWaitingTurnWithoutTheUserIsPlayedBeforeTheRound() {
        League league = leagueWithUser();
        Season season = seasonWithTheUserEliminatedInTurnOne(league, 3);
        ExternalMatchResult userResult = userDrawOfTheNextRound(season);

        simulator.playRound(season, userResult);

        assertThat(season.closedRoundCount()).isEqualTo(4);
        assertThat(season.cup().closedTurns()).hasSize(2);
        assertThat(season.pendingCupTurn()).isEmpty();
    }

    @Test
    void aTurnWaitingForTheUserIsPlayedBySimulatingTheRoundBeforeTheRound() {
        League league = leagueWithUser();
        Season season = seasonWithClosedRounds(league, 1, Cup.scheduled(scheduleOf()));

        simulator.simulateRound(season);

        assertThat(season.cup().closedTurns()).hasSize(1);
        assertThat(season.closedRoundCount()).isEqualTo(2);
        assertThat(season.pendingCupTurn()).isEmpty();
    }

    @Test
    void playingTheRoundWhileTheTurnOfTheUserIsWaitingIsRejectedWithoutRegisteringAnything() {
        League league = leagueWithUser();
        Season season = seasonWithClosedRounds(league, 1, Cup.scheduled(scheduleOf()));
        ExternalMatchResult userResult = userDrawOfTheNextRound(season);

        assertThatIllegalStateException().isThrownBy(() -> simulator.playRound(season, userResult));

        assertThat(season.closedRoundCount()).isEqualTo(1);
        assertThat(season.cup().closedTurns()).isEmpty();
    }

    private void assertNothingRegisteredOfTheWaitingTurn(Season waiting) {
        assertThat(waiting.pendingCupTurn()).isEqualTo(OptionalInt.of(1));
        assertThat(waiting.cup().closedTurns()).isEmpty();
        assertThat(waiting.closedRoundCount()).isEqualTo(1);
    }

    private Season seasonWithTheFirstRoundPlayedByTheUser(League league) {
        Season season = Season.started(league);
        Fixture userFixture = season.userFixtureOfNextRound().orElseThrow();
        SimulatedFixture simulated = simulator.playFixture(season, 1, userFixture);
        MatchResult result = simulated.result();
        List<TeamIncident> incidents = simulated.incidents();
        ExternalMatchResult userResult = new ExternalMatchResult(result.home(), result.away(), result.homeGoals(),
                result.awayGoals(), incidents);
        simulator.playRound(season, userResult);
        return season;
    }

    private Season seasonWithTheUserEliminatedInTurnOne(League league, int closedRoundCount) {
        CupSchedule schedule = scheduleOf();
        CupTurnResult turnOne = turnOneWonByEveryoneButTheUser(league);
        Cup cup = Cup.scheduled(schedule).withClosedTurn(turnOne);
        return seasonWithClosedRounds(league, closedRoundCount, cup);
    }

    private Season seasonWithClosedRounds(League league, int closedRoundCount, Cup cup) {
        List<List<MatchResult>> rounds = new ArrayList<>();
        for (int round = 1; round <= closedRoundCount; round++) {
            List<MatchResult> results = drawsOfRound(league, round);
            rounds.add(results);
        }
        return new Season(league, rounds, Absences.none(), cup);
    }

    private CupTurnResult turnOneWonByEveryoneButTheUser(League league) {
        Season notStarted = Season.started(league);
        CupDraw draw = CupDrawer.standard().draw(league.seed(), 1, notStarted.cupSurvivors());
        String userTeam = league.userTeamName();
        List<CupTie> ties = new ArrayList<>();
        for (Fixture fixture : draw.ties()) {
            CupTie tie = winnerIsNotTheUser(fixture, userTeam);
            ties.add(tie);
        }
        return new CupTurnResult(1, ties, draw.byes());
    }

    private CupTie winnerIsNotTheUser(Fixture fixture, String userTeam) {
        boolean userAtHome = fixture.home().equals(userTeam);
        if (userAtHome) {
            return new CupTie(fixture.home(), fixture.away(), 0, 1, 0, 0, fixture.away(), CupDecision.FULL_TIME);
        }
        return new CupTie(fixture.home(), fixture.away(), 1, 0, 0, 0, fixture.home(), CupDecision.FULL_TIME);
    }

    private ExternalMatchResult userDrawOfTheNextRound(Season season) {
        Fixture userFixture = season.userFixtureOfNextRound().orElseThrow();
        return new ExternalMatchResult(userFixture.home(), userFixture.away(), 1, 1);
    }

    private CupTie invertedTieOf(CupTie tie) {
        return new CupTie(tie.away(), tie.home(), tie.awayGoals(), tie.homeGoals(), tie.awayShootoutGoals(),
                tie.homeShootoutGoals(), tie.winner(), tie.decision());
    }

    private CupTie tieOfTeam(CupTurnResult turn, String team) {
        return turn.ties().stream()
                .filter(tie -> tie.home().equals(team) || tie.away().equals(team))
                .findFirst()
                .orElseThrow();
    }

    private CupTie tieNotOfTeam(CupTurnResult turn, String team) {
        return turn.ties().stream()
                .filter(tie -> !tie.home().equals(team) && !tie.away().equals(team))
                .findFirst()
                .orElseThrow();
    }

    private List<CupTie> tiesOf(Season season) {
        return season.cup().closedTurns().stream()
                .flatMap(turn -> turn.ties().stream())
                .toList();
    }

    private static CupSchedule scheduleOf() {
        return CupSchedule.spreadOver(TEAM_COUNT, ROUND_COUNT);
    }

    private static List<MatchResult> drawsOfRound(League league, int round) {
        return league.groups().stream()
                .flatMap(group -> group.calendar().fixturesOf(round).stream())
                .map(fixture -> new MatchResult(round, fixture.home(), fixture.away(), 0, 0))
                .toList();
    }

    private static League leagueWithUser() {
        League league = smallLeague();
        String firstTeam = league.groups().get(0).teams().get(0).name();
        return league.withUserTeam(firstTeam);
    }

    private static League smallLeague() {
        TierBand medium = new TierBand(TeamTier.MEDIUM, 2, 62, 70);
        TierBand weak = new TierBand(TeamTier.WEAK, 2, 55, 61);
        DivisionProfile division = new DivisionProfile("A", 2, List.of(medium, weak), 0);
        AgeProfile ageProfile = AgeProfile.defaults();
        LeagueProfile profile = new LeagueProfile(List.of(division), 3, 40, 70, ageProfile);
        return LeagueFactory.standard().create(profile, LEAGUE_SEED);
    }
}
