package org.tasktelemetry.matchsimulator.league.simulation;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalStateException;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;
import static org.tasktelemetry.matchsimulator.league.simulation.InstantMatchSeasons.leagueWithUser;
import static org.tasktelemetry.matchsimulator.league.simulation.InstantMatchSeasons.leagueWithoutUser;
import static org.tasktelemetry.matchsimulator.league.simulation.InstantMatchSeasons.rememberAPlayableLineup;
import static org.tasktelemetry.matchsimulator.league.simulation.InstantMatchSeasons.seasonWithAReadyLineup;
import static org.tasktelemetry.matchsimulator.league.simulation.InstantMatchSeasons.seasonWithAnUnavailableStarter;
import static org.tasktelemetry.matchsimulator.league.simulation.InstantMatchSeasons.seasonWithTheFirstCupTurnWaiting;
import static org.tasktelemetry.matchsimulator.league.simulation.InstantMatchSeasons.seasonWithTheUserEliminatedAndTheFinalWaiting;
import static org.tasktelemetry.matchsimulator.league.simulation.InstantMatchSeasons.userResultOf;

import java.util.List;
import java.util.OptionalInt;

import org.junit.jupiter.api.Test;
import org.tasktelemetry.matchsimulator.league.availability.Absences;
import org.tasktelemetry.matchsimulator.league.model.League;
import org.tasktelemetry.matchsimulator.league.model.MatchResult;
import org.tasktelemetry.matchsimulator.league.model.Season;
import org.tasktelemetry.matchsimulator.summary.ContourCounters;
import org.tasktelemetry.matchsimulator.summary.MatchSummary;
import org.tasktelemetry.matchsimulator.summary.TeamStatistics;

class InstantRoundTest {

    private static final MatchResult RESULT = new MatchResult(3, "Reds", "Blues", 2, 1);
    private static final int ROUNDS_COMPARED = 3;

    private final LeagueSimulator simulator = LeagueSimulator.standard();

    private static MatchSummary summary() {
        TeamStatistics statistics = new TeamStatistics(0, 0, 0.0, 0, ContourCounters.none());
        return new MatchSummary(List.of(), statistics, statistics);
    }

    @Test
    void anInstantRoundKeepsTheResultAndTheSummaryOfTheUserMatch() {
        MatchSummary summary = summary();

        InstantRound round = new InstantRound(RESULT, summary);

        assertThat(round.userResult()).isEqualTo(RESULT);
        assertThat(round.userSummary()).isSameAs(summary);
    }

    @Test
    void aMissingResultOrSummaryIsRejected() {
        assertThatNullPointerException().isThrownBy(() -> new InstantRound(null, summary()));
        assertThatNullPointerException().isThrownBy(() -> new InstantRound(RESULT, null));
    }

    @Test
    void playRoundInstantlyGivesTheSameRoundAsSimulateRound() {
        League league = leagueWithUser();
        Season instant = seasonWithAReadyLineup(league);
        Season reference = seasonWithAReadyLineup(league);

        InstantRound round = simulator.playRoundInstantly(instant);
        simulator.simulateRound(reference);

        assertThat(instant.closedResults()).isEqualTo(reference.closedResults());
        assertThat(instant.absences()).isEqualTo(reference.absences());
        assertThat(instant.ratings().entries()).isEqualTo(reference.ratings().entries());
        assertThat(round.userResult()).isEqualTo(userResultOf(reference.closedResults().get(0)));
    }

    @Test
    void theSummaryOfTheUserMatchAgreesWithItsResultAndCarriesTheRatings() {
        Season season = seasonWithAReadyLineup(leagueWithUser());

        InstantRound round = simulator.playRoundInstantly(season);

        assertThat(round.userSummary().officialScore().home()).isEqualTo(round.userResult().homeGoals());
        assertThat(round.userSummary().officialScore().away()).isEqualTo(round.userResult().awayGoals());
        assertThat(round.userSummary().ratings().home()).isNotEmpty();
        assertThat(round.userSummary().ratings().away()).isNotEmpty();
        assertThat(season.closedRoundCount()).isEqualTo(1);
    }

    @Test
    void severalRoundsPlayedInstantlyWithAReadyLineupEveryTimeKeepAbsencesAndRatingsOfSimulateRound() {
        League league = leagueWithUser();
        Season instant = seasonWithAReadyLineup(league);
        Season reference = seasonWithAReadyLineup(league);

        for (int played = 0; played < ROUNDS_COMPARED; played++) {
            rememberAPlayableLineup(instant);
            rememberAPlayableLineup(reference);
            simulator.playRoundInstantly(instant);
            simulator.simulateRound(reference);
        }

        assertThat(instant.closedResults()).isEqualTo(reference.closedResults());
        assertThat(instant.absences()).isEqualTo(reference.absences());
        assertThat(instant.ratings().entries()).isEqualTo(reference.ratings().entries());
    }

    @Test
    void aWaitingCupTurnWithoutTheUserIsPlayedAroundTheRound() {
        Season season = seasonWithTheUserEliminatedAndTheFinalWaiting(leagueWithUser());
        rememberAPlayableLineup(season);

        simulator.playRoundInstantly(season);

        assertThat(season.isOver()).isTrue();
        assertThat(season.pendingCupTurn()).isEmpty();
        assertThat(season.cup().closedTurns()).hasSize(2);
    }

    @Test
    void withoutARememberedLineupTheRoundIsRejectedWithoutAnyEffect() {
        Season season = new Season(leagueWithUser());

        assertThatIllegalStateException().isThrownBy(() -> simulator.playRoundInstantly(season));

        assertNothingIsRegistered(season);
    }

    @Test
    void withAnUnavailableStarterTheRoundIsRejectedWithoutAnyEffect() {
        Season season = seasonWithAnUnavailableStarter(leagueWithUser());
        Absences absencesBefore = season.absences();

        assertThatIllegalStateException().isThrownBy(() -> simulator.playRoundInstantly(season));

        assertThat(season.closedRoundCount()).isZero();
        assertThat(season.absences()).isEqualTo(absencesBefore);
        assertThat(season.ratings().entries()).isEmpty();
    }

    @Test
    void withoutAUserTeamTheRoundIsRejectedWithoutAnyEffect() {
        Season season = new Season(leagueWithoutUser());

        assertThatIllegalStateException().isThrownBy(() -> simulator.playRoundInstantly(season));

        assertNothingIsRegistered(season);
    }

    @Test
    void onAFinishedSeasonTheRoundIsRejected() {
        Season season = seasonWithAReadyLineup(leagueWithUser());
        simulator.simulateSeason(season);

        assertThatIllegalStateException().isThrownBy(() -> simulator.playRoundInstantly(season));
    }

    @Test
    void whileTheCupTurnOfTheUserIsWaitingTheRoundIsRejectedWithoutAnyEffect() {
        Season season = seasonWithTheFirstCupTurnWaiting(leagueWithUser(), Absences.none());
        rememberAPlayableLineup(season);
        int closedRounds = season.closedRoundCount();

        assertThatIllegalStateException().isThrownBy(() -> simulator.playRoundInstantly(season));

        assertThat(season.closedRoundCount()).isEqualTo(closedRounds);
        assertThat(season.cup().closedTurns()).isEmpty();
        assertThat(season.pendingCupTurn()).isEqualTo(OptionalInt.of(1));
    }

    @Test
    void aMissingSeasonIsRejected() {
        assertThatNullPointerException().isThrownBy(() -> simulator.playRoundInstantly(null));
    }

    private static void assertNothingIsRegistered(Season season) {
        assertThat(season.closedRoundCount()).isZero();
        assertThat(season.absences()).isEqualTo(Absences.none());
        assertThat(season.ratings().entries()).isEmpty();
    }
}
