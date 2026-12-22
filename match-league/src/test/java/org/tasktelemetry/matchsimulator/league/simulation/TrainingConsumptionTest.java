package org.tasktelemetry.matchsimulator.league.simulation;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.ArrayList;
import java.util.List;
import java.util.function.BiConsumer;
import java.util.function.Supplier;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.tasktelemetry.matchsimulator.league.availability.Absences;
import org.tasktelemetry.matchsimulator.league.cup.CupDraw;
import org.tasktelemetry.matchsimulator.league.cup.CupDrawer;
import org.tasktelemetry.matchsimulator.league.management.morale.TrainingChoice;
import org.tasktelemetry.matchsimulator.league.management.morale.TrainingProfile;
import org.tasktelemetry.matchsimulator.league.management.morale.TrainingStatus;
import org.tasktelemetry.matchsimulator.league.model.Cup;
import org.tasktelemetry.matchsimulator.league.model.CupDecision;
import org.tasktelemetry.matchsimulator.league.model.CupSchedule;
import org.tasktelemetry.matchsimulator.league.model.CupTie;
import org.tasktelemetry.matchsimulator.league.model.CupTurnResult;
import org.tasktelemetry.matchsimulator.league.model.ExternalMatchResult;
import org.tasktelemetry.matchsimulator.league.model.Fixture;
import org.tasktelemetry.matchsimulator.league.model.League;
import org.tasktelemetry.matchsimulator.league.model.MatchResult;
import org.tasktelemetry.matchsimulator.league.model.Season;

class TrainingConsumptionTest {

    private static final int TEAM_COUNT = 8;
    private static final int ROUND_COUNT = 6;
    private static final int WAIT_AFTER_CHOICE = TrainingProfile.defaults().pauseMatches() + 1;

    private final LeagueSimulator simulator = LeagueSimulator.standard();

    @ParameterizedTest
    @EnumSource(UserMatchClosure.class)
    void closingAMatchOfTheUserRemovesThePendingChoiceAndBringsTheNextChoiceOneMatchCloser(
            UserMatchClosure closure) {
        Season season = closure.preparedSeason();
        chooseTraining(season);

        closure.closeOn(simulator, season);

        TrainingStatus training = season.training();
        assertThat(training.pendingChoice()).isEmpty();
        assertThat(training.matchesUntilAvailable()).isEqualTo(WAIT_AFTER_CHOICE - 1);
    }

    @Test
    void aCupTurnWithoutTheUserLeavesTheTrainingUntouched() {
        Season season = seasonWithTheUserEliminatedInTurnOne(3);
        chooseTraining(season);
        TrainingStatus beforeTheTurn = season.training();

        simulator.simulateWaitingCupTurnWithoutTheUser(season);

        assertThat(season.cup().closedTurns()).hasSize(2);
        assertThat(season.training()).isEqualTo(beforeTheTurn);
    }

    @Test
    void aNewChoiceIsAvailableAfterFourMatchesOfTheUser() {
        Season season = seasonWithTheUserEliminatedInTurnOne(2);
        chooseTraining(season);
        List<Integer> matchesUntilAvailable = new ArrayList<>();

        for (int round = 0; round < WAIT_AFTER_CHOICE; round++) {
            simulator.simulateRound(season);
            matchesUntilAvailable.add(season.training().matchesUntilAvailable());
        }

        assertThat(matchesUntilAvailable).containsExactly(3, 2, 1, 0);
        assertThat(season.training().isFree()).isTrue();
    }

    private enum UserMatchClosure {
        PLAYED_ROUND(TrainingConsumptionTest::seasonWithTheUserRoundNext, TrainingConsumptionTest::playTheUserRound),
        SIMULATED_ROUND(TrainingConsumptionTest::seasonWithTheUserRoundNext, LeagueSimulator::simulateRound),
        PLAYED_CUP_TURN(TrainingConsumptionTest::seasonWithTheUserCupTurnWaiting,
                TrainingConsumptionTest::playTheUserCupTurn);

        private final Supplier<Season> seasonSupplier;
        private final BiConsumer<LeagueSimulator, Season> closure;

        UserMatchClosure(Supplier<Season> seasonSupplier, BiConsumer<LeagueSimulator, Season> closure) {
            this.seasonSupplier = seasonSupplier;
            this.closure = closure;
        }

        Season preparedSeason() {
            return seasonSupplier.get();
        }

        void closeOn(LeagueSimulator simulator, Season season) {
            closure.accept(simulator, season);
        }
    }

    private static void chooseTraining(Season season) {
        TrainingStatus free = TrainingStatus.free();
        TrainingProfile profile = TrainingProfile.defaults();
        TrainingStatus choosing = free.choosing(TrainingChoice.REST, profile);
        season.recordTraining(choosing);
    }

    private static void playTheUserRound(LeagueSimulator simulator, Season season) {
        Fixture userFixture = season.userFixtureOfNextRound().orElseThrow();
        ExternalMatchResult userResult = new ExternalMatchResult(userFixture.home(), userFixture.away(), 1, 1);
        simulator.playRound(season, userResult);
    }

    private static void playTheUserCupTurn(LeagueSimulator simulator, Season season) {
        League league = season.league();
        CupDraw draw = CupDrawer.standard().draw(league.seed(), 1, season.cupSurvivors());
        int userTieIndex = draw.tieIndexOf(league.userTeamName()).orElseThrow();
        Fixture userFixture = draw.ties().get(userTieIndex);
        CupTie userTie = wonByTheAway(userFixture);
        simulator.playCupTurn(season, userTie);
    }

    private static Season seasonWithTheUserRoundNext() {
        return seasonWithTheUserEliminatedInTurnOne(2);
    }

    private static Season seasonWithTheUserCupTurnWaiting() {
        League league = MoraleLeagues.eightTeamsWithUser();
        Cup cup = Cup.scheduled(scheduleOf());
        return seasonWithClosedRounds(league, 1, cup);
    }

    private static Season seasonWithTheUserEliminatedInTurnOne(int closedRoundCount) {
        League league = MoraleLeagues.eightTeamsWithUser();
        CupTurnResult turnOne = turnOneWonByEveryoneButTheUser(league);
        Cup cup = Cup.scheduled(scheduleOf()).withClosedTurn(turnOne);
        return seasonWithClosedRounds(league, closedRoundCount, cup);
    }

    private static Season seasonWithClosedRounds(League league, int closedRoundCount, Cup cup) {
        List<List<MatchResult>> rounds = new ArrayList<>();
        for (int round = 1; round <= closedRoundCount; round++) {
            List<MatchResult> results = drawsOfRound(league, round);
            rounds.add(results);
        }
        return new Season(league, rounds, Absences.none(), cup);
    }

    private static CupTurnResult turnOneWonByEveryoneButTheUser(League league) {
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

    private static CupTie winnerIsNotTheUser(Fixture fixture, String userTeam) {
        boolean userAtHome = fixture.home().equals(userTeam);
        if (userAtHome) {
            return wonByTheAway(fixture);
        }
        return new CupTie(fixture.home(), fixture.away(), 1, 0, 0, 0, fixture.home(), CupDecision.FULL_TIME);
    }

    private static CupTie wonByTheAway(Fixture fixture) {
        return new CupTie(fixture.home(), fixture.away(), 0, 1, 0, 0, fixture.away(), CupDecision.FULL_TIME);
    }

    private static List<MatchResult> drawsOfRound(League league, int round) {
        return league.groups().stream()
                .flatMap(group -> group.calendar().fixturesOf(round).stream())
                .map(fixture -> new MatchResult(round, fixture.home(), fixture.away(), 0, 0))
                .toList();
    }

    private static CupSchedule scheduleOf() {
        return CupSchedule.spreadOver(TEAM_COUNT, ROUND_COUNT);
    }
}
