package org.tasktelemetry.matchsimulator.league.simulation;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalStateException;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;
import static org.tasktelemetry.matchsimulator.league.simulation.InstantMatchSeasons.USER_TEAM;
import static org.tasktelemetry.matchsimulator.league.simulation.InstantMatchSeasons.absencesWithAnInjuredStarter;
import static org.tasktelemetry.matchsimulator.league.simulation.InstantMatchSeasons.confirmTheCompleteLineup;
import static org.tasktelemetry.matchsimulator.league.simulation.InstantMatchSeasons.leagueWithUser;
import static org.tasktelemetry.matchsimulator.league.simulation.InstantMatchSeasons.leagueWithoutUser;
import static org.tasktelemetry.matchsimulator.league.simulation.InstantMatchSeasons.rememberAPlayableLineup;
import static org.tasktelemetry.matchsimulator.league.simulation.InstantMatchSeasons.seasonWithTheFirstCupTurnWaiting;
import static org.tasktelemetry.matchsimulator.league.simulation.InstantMatchSeasons.seasonWithTheUserEliminatedAndTheFinalWaiting;
import static org.tasktelemetry.matchsimulator.league.simulation.InstantMatchSeasons.startedSeasonWithAReadyLineup;

import java.util.List;
import java.util.OptionalInt;

import org.junit.jupiter.api.Test;
import org.tasktelemetry.matchsimulator.league.availability.Absences;
import org.tasktelemetry.matchsimulator.league.model.CupDecision;
import org.tasktelemetry.matchsimulator.league.model.CupTie;
import org.tasktelemetry.matchsimulator.league.model.CupTurnResult;
import org.tasktelemetry.matchsimulator.league.model.League;
import org.tasktelemetry.matchsimulator.league.model.Season;
import org.tasktelemetry.matchsimulator.summary.ContourCounters;
import org.tasktelemetry.matchsimulator.summary.MatchSummary;
import org.tasktelemetry.matchsimulator.summary.TeamStatistics;

class InstantCupTurnTest {

    private static final CupTie TIE = new CupTie("Reds", "Blues", 1, 1, 4, 3, "Reds", CupDecision.PENALTIES);

    private final LeagueSimulator simulator = LeagueSimulator.standard();

    private static MatchSummary summary() {
        TeamStatistics statistics = new TeamStatistics(0, 0, 0.0, 0, ContourCounters.none());
        return new MatchSummary(List.of(), statistics, statistics);
    }

    @Test
    void anInstantCupTurnKeepsTheTieAndTheSummaryOfTheUserMatch() {
        MatchSummary summary = summary();

        InstantCupTurn turn = new InstantCupTurn(TIE, summary);

        assertThat(turn.userTie()).isEqualTo(TIE);
        assertThat(turn.userSummary()).isSameAs(summary);
    }

    @Test
    void aMissingTieOrSummaryIsRejected() {
        assertThatNullPointerException().isThrownBy(() -> new InstantCupTurn(null, summary()));
        assertThatNullPointerException().isThrownBy(() -> new InstantCupTurn(TIE, null));
    }

    @Test
    void playCupTurnInstantlyClosesTheTurnLikeTheSimulationOfTheRound() {
        League league = leagueWithUser();
        Season instant = seasonWithTheFirstCupTurnWaiting(league, Absences.none());
        rememberAPlayableLineup(instant);
        Season reference = seasonWithTheFirstCupTurnWaiting(league, Absences.none());
        rememberAPlayableLineup(reference);

        InstantCupTurn turn = simulator.playCupTurnInstantly(instant);
        simulator.simulateRound(reference);

        CupTurnResult closedTurn = instant.cup().closedTurns().get(0);
        assertThat(closedTurn).isEqualTo(reference.cup().closedTurns().get(0));
        assertThat(closedTurn.ties()).contains(turn.userTie());
    }

    @Test
    void theTieIsTheOneOfTheUserAndTheSummaryCarriesTheKnockoutOutcomeAndTheRatings() {
        Season season = seasonWithTheFirstCupTurnWaiting(leagueWithUser(), Absences.none());
        rememberAPlayableLineup(season);

        InstantCupTurn turn = simulator.playCupTurnInstantly(season);

        boolean userPlays = turn.userTie().home().equals(USER_TEAM) || turn.userTie().away().equals(USER_TEAM);
        assertThat(userPlays).isTrue();
        assertThat(turn.userSummary().knockoutResult()).isPresent();
        assertThat(turn.userSummary().ratings().home()).isNotEmpty();
        assertThat(turn.userSummary().ratings().away()).isNotEmpty();
    }

    @Test
    void theTurnIsClosedWithoutClosingARoundNorTouchingAbsencesAndRatings() {
        Season season = seasonWithTheFirstCupTurnWaiting(leagueWithUser(), Absences.none());
        rememberAPlayableLineup(season);
        int closedRounds = season.closedRoundCount();

        simulator.playCupTurnInstantly(season);

        assertThat(season.pendingCupTurn()).isEmpty();
        assertThat(season.cup().closedTurns()).hasSize(1);
        assertThat(season.closedRoundCount()).isEqualTo(closedRounds);
        assertThat(season.absences()).isEqualTo(Absences.none());
        assertThat(season.ratings().entries()).isEmpty();
    }

    @Test
    void withoutAWaitingTurnTheCupTurnIsRejected() {
        Season season = startedSeasonWithAReadyLineup(leagueWithUser());

        assertThatIllegalStateException().isThrownBy(() -> simulator.playCupTurnInstantly(season));

        assertThat(season.cup().closedTurns()).isEmpty();
    }

    @Test
    void withoutAUserTeamTheCupTurnIsRejected() {
        Season season = Season.started(leagueWithoutUser());

        assertThatIllegalStateException().isThrownBy(() -> simulator.playCupTurnInstantly(season));

        assertThat(season.cup().closedTurns()).isEmpty();
    }

    @Test
    void whenTheUserIsOutOfTheWaitingTurnTheCupTurnIsRejected() {
        Season season = seasonWithTheUserEliminatedAndTheFinalWaiting(leagueWithUser());
        rememberAPlayableLineup(season);

        assertThatIllegalStateException().isThrownBy(() -> simulator.playCupTurnInstantly(season));

        assertThat(season.cup().closedTurns()).hasSize(1);
        assertThat(season.pendingCupTurn()).isEqualTo(OptionalInt.of(2));
    }

    @Test
    void withoutARememberedLineupTheCupTurnIsRejectedWithoutAnyEffect() {
        Season season = seasonWithTheFirstCupTurnWaiting(leagueWithUser(), Absences.none());

        assertThatIllegalStateException().isThrownBy(() -> simulator.playCupTurnInstantly(season));

        assertTheTurnIsStillWaiting(season);
    }

    @Test
    void withAnUnavailableStarterTheCupTurnIsRejectedWithoutAnyEffect() {
        League league = leagueWithUser();
        Absences injuredStarter = absencesWithAnInjuredStarter(league);
        Season season = seasonWithTheFirstCupTurnWaiting(league, injuredStarter);
        confirmTheCompleteLineup(season);

        assertThatIllegalStateException().isThrownBy(() -> simulator.playCupTurnInstantly(season));

        assertTheTurnIsStillWaiting(season);
    }

    @Test
    void aMissingSeasonIsRejectedByTheCupTurn() {
        assertThatNullPointerException().isThrownBy(() -> simulator.playCupTurnInstantly(null));
    }

    private static void assertTheTurnIsStillWaiting(Season season) {
        assertThat(season.pendingCupTurn()).isEqualTo(OptionalInt.of(1));
        assertThat(season.cup().closedTurns()).isEmpty();
    }
}
