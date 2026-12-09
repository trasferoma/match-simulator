package org.tasktelemetry.matchsimulator.league.presentation;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.tasktelemetry.matchsimulator.coach.lineup.SideSelection;
import org.tasktelemetry.matchsimulator.coach.squad.Squad;
import org.tasktelemetry.matchsimulator.engine.MatchSide;
import org.tasktelemetry.matchsimulator.engine.event.InjurySeverity;
import org.tasktelemetry.matchsimulator.engine.event.MatchTime;
import org.tasktelemetry.matchsimulator.engine.state.MatchPeriod;
import org.tasktelemetry.matchsimulator.engine.state.Score;
import org.tasktelemetry.matchsimulator.engine.team.Player;
import org.tasktelemetry.matchsimulator.league.TestSquads;
import org.tasktelemetry.matchsimulator.league.model.CupDecision;
import org.tasktelemetry.matchsimulator.league.model.CupTie;
import org.tasktelemetry.matchsimulator.league.model.MatchResult;
import org.tasktelemetry.matchsimulator.league.simulation.InstantCupTurn;
import org.tasktelemetry.matchsimulator.league.simulation.InstantRound;
import org.tasktelemetry.matchsimulator.league.simulation.MatchCompetition;
import org.tasktelemetry.matchsimulator.league.simulation.UserMatch;
import org.tasktelemetry.matchsimulator.summary.ContourCounters;
import org.tasktelemetry.matchsimulator.summary.MatchIncident;
import org.tasktelemetry.matchsimulator.summary.MatchSummary;
import org.tasktelemetry.matchsimulator.summary.ScoredGoal;
import org.tasktelemetry.matchsimulator.summary.Suspension;
import org.tasktelemetry.matchsimulator.summary.TeamStatistics;

class LeaguePresenterInstantResultTest {

    private static final int FIRST_GOAL_SECONDS = 12 * 60;
    private static final int SECOND_GOAL_SECONDS = 30 * 60;

    private final LeaguePresenter presenter = LeaguePresenter.italian();
    private final Squad home = TestSquads.squad("Rossi");
    private final Squad away = TestSquads.squad("Verdi");

    @Test
    void aLeagueRoundShowsTheRoundTheOfficialScoreTheScorersAndNoCupLines() {
        List<ScoredGoal> goals = List.of(goal(MatchSide.HOME, false, FIRST_GOAL_SECONDS),
                goal(MatchSide.AWAY, true, SECOND_GOAL_SECONDS));
        MatchSummary summary = summaryWith(goals, null, List.of());
        UserMatch match = leagueMatch(MatchSide.HOME);

        InstantResultView view = presenter.instantRoundResult(match, new InstantRound(resultOf(1, 1), summary));

        assertThat(view.title()).isEqualTo("Giornata 5");
        assertThat(view.homeName()).isEqualTo("Rossi");
        assertThat(view.awayName()).isEqualTo("Verdi");
        assertThat(view.scoreText()).isEqualTo("1 - 1");
        assertThat(view.fieldScoreLine()).isEmpty();
        assertThat(view.shootoutLine()).isEmpty();
        assertThat(view.qualificationLine()).isEmpty();
        assertThat(view.goalsTitle()).isEqualTo("Marcatori");
        assertThat(view.goals()).containsExactly("12' Rossi forward (Rossi)", "30' Verdi forward (Verdi, rigore)");
    }

    @Test
    void aSuspendedRoundShowsTheOfficialScoreAndTheFieldScoreApart() {
        List<ScoredGoal> goals = List.of(goal(MatchSide.HOME, false, FIRST_GOAL_SECONDS));
        Suspension suspension = new Suspension(MatchSide.AWAY, new Score(3, 0), time(SECOND_GOAL_SECONDS));
        MatchSummary summary = summaryWith(goals, suspension, List.of());
        UserMatch match = leagueMatch(MatchSide.HOME);

        InstantResultView view = presenter.instantRoundResult(match, new InstantRound(resultOf(3, 0), summary));

        assertThat(view.scoreText()).isEqualTo("3 - 0");
        assertThat(view.fieldScoreLine()).isEqualTo("Punteggio sul campo: 1 - 0");
    }

    @Test
    void onlyTheIncidentsOfTheUserSideAreShown() {
        Player homePlayer = home.players().get(1);
        Player awayPlayer = away.players().get(2);
        List<MatchIncident> incidents = List.of(
                new MatchIncident.Injured(MatchSide.HOME, homePlayer, InjurySeverity.MEDIUM),
                new MatchIncident.SentOff(MatchSide.HOME, home.players().get(2)),
                new MatchIncident.SentOff(MatchSide.AWAY, awayPlayer));
        MatchSummary summary = summaryWith(List.of(), null, incidents);
        UserMatch match = leagueMatch(MatchSide.HOME);

        InstantResultView view = presenter.instantRoundResult(match, new InstantRound(resultOf(0, 0), summary));

        assertThat(view.incidentsTitle()).isEqualTo("Incidenti della tua squadra");
        assertThat(view.incidents()).containsExactly("Rossi defender: infortunio medio",
                "Rossi midfielder: espulso");
    }

    @Test
    void theIncidentsOfTheAwaySideAreShownWhenTheUserPlaysAway() {
        List<MatchIncident> incidents = List.of(
                new MatchIncident.Injured(MatchSide.HOME, home.players().get(1), InjurySeverity.LIGHT),
                new MatchIncident.Injured(MatchSide.AWAY, away.players().get(1), InjurySeverity.SERIOUS));
        MatchSummary summary = summaryWith(List.of(), null, incidents);
        UserMatch match = leagueMatch(MatchSide.AWAY);

        InstantResultView view = presenter.instantRoundResult(match, new InstantRound(resultOf(0, 0), summary));

        assertThat(view.incidents()).containsExactly("Verdi defender: infortunio grave");
    }

    @Test
    void aCupTurnDecidedByPenaltiesShowsTheShootoutAndWhoGoesThrough() {
        List<ScoredGoal> goals = List.of(goal(MatchSide.HOME, false, FIRST_GOAL_SECONDS),
                goal(MatchSide.AWAY, false, SECOND_GOAL_SECONDS));
        MatchSummary summary = summaryWith(goals, null, List.of());
        CupTie tie = new CupTie("Rossi", "Verdi", 1, 1, 3, 4, "Verdi", CupDecision.PENALTIES);
        UserMatch match = cupMatch(MatchSide.HOME);

        InstantResultView view = presenter.instantCupResult(match, new InstantCupTurn(tie, summary));

        assertThat(view.title()).isEqualTo("Coppa");
        assertThat(view.scoreText()).isEqualTo("1 - 1");
        assertThat(view.shootoutLine()).isEqualTo("Rigori: 3 - 4");
        assertThat(view.qualificationLine()).isEqualTo("Passa il turno: Verdi");
    }

    @Test
    void aCupTurnDecidedInPlayHasNoShootoutLine() {
        List<ScoredGoal> goals = List.of(goal(MatchSide.HOME, false, FIRST_GOAL_SECONDS));
        MatchSummary summary = summaryWith(goals, null, List.of());
        CupTie tie = new CupTie("Rossi", "Verdi", 1, 0, 0, 0, "Rossi", CupDecision.FULL_TIME);
        UserMatch match = cupMatch(MatchSide.HOME);

        InstantResultView view = presenter.instantCupResult(match, new InstantCupTurn(tie, summary));

        assertThat(view.scoreText()).isEqualTo("1 - 0");
        assertThat(view.shootoutLine()).isEmpty();
        assertThat(view.qualificationLine()).isEqualTo("Passa il turno: Rossi");
    }

    @Test
    void missingArgumentsAreRejected() {
        MatchSummary summary = summaryWith(List.of(), null, List.of());
        UserMatch match = leagueMatch(MatchSide.HOME);
        InstantRound round = new InstantRound(resultOf(0, 0), summary);

        assertThatNullPointerException().isThrownBy(() -> presenter.instantRoundResult(null, round));
        assertThatNullPointerException().isThrownBy(() -> presenter.instantRoundResult(match, null));
        assertThatNullPointerException().isThrownBy(() -> presenter.instantCupResult(null, null));
    }

    private UserMatch leagueMatch(MatchSide userSide) {
        return new UserMatch(5, home, away, 7L, userSide);
    }

    private UserMatch cupMatch(MatchSide userSide) {
        return new UserMatch(2, home, away, 7L, userSide, SideSelection.free(), SideSelection.free(), List.of(),
                MatchCompetition.CUP);
    }

    private MatchResult resultOf(int homeGoals, int awayGoals) {
        return new MatchResult(5, "Rossi", "Verdi", homeGoals, awayGoals);
    }

    private ScoredGoal goal(MatchSide side, boolean penalty, int seconds) {
        Squad scoringSquad = side == MatchSide.HOME ? home : away;
        Player scorer = scoringSquad.players().get(3);
        return new ScoredGoal(side, scorer, time(seconds), penalty);
    }

    private MatchTime time(int seconds) {
        return new MatchTime(MatchPeriod.FIRST_HALF, seconds);
    }

    private MatchSummary summaryWith(List<ScoredGoal> goals, Suspension suspension, List<MatchIncident> incidents) {
        TeamStatistics statistics = new TeamStatistics(0, 0, 0.0, 0, ContourCounters.none());
        return new MatchSummary(goals, statistics, statistics, suspension, incidents);
    }
}
