package org.tasktelemetry.matchsimulator.league.simulation;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;

import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.tasktelemetry.matchsimulator.coach.lineup.SideSelection;
import org.tasktelemetry.matchsimulator.coach.squad.Squad;
import org.tasktelemetry.matchsimulator.engine.MatchFormat;
import org.tasktelemetry.matchsimulator.engine.MatchSide;
import org.tasktelemetry.matchsimulator.engine.event.InjurySeverity;
import org.tasktelemetry.matchsimulator.engine.event.MatchTime;
import org.tasktelemetry.matchsimulator.engine.state.MatchPeriod;
import org.tasktelemetry.matchsimulator.engine.state.Score;
import org.tasktelemetry.matchsimulator.engine.team.Player;
import org.tasktelemetry.matchsimulator.engine.team.Role;
import org.tasktelemetry.matchsimulator.league.TestSquads;
import org.tasktelemetry.matchsimulator.league.availability.TeamIncident;
import org.tasktelemetry.matchsimulator.league.model.ExternalMatchResult;
import org.tasktelemetry.matchsimulator.summary.ContourCounters;
import org.tasktelemetry.matchsimulator.summary.MatchIncident;
import org.tasktelemetry.matchsimulator.summary.MatchRatings;
import org.tasktelemetry.matchsimulator.summary.MatchSummary;
import org.tasktelemetry.matchsimulator.summary.MatchTallies;
import org.tasktelemetry.matchsimulator.summary.PlayerRating;
import org.tasktelemetry.matchsimulator.summary.PlayerTally;
import org.tasktelemetry.matchsimulator.summary.ScoredGoal;
import org.tasktelemetry.matchsimulator.summary.TeamStatistics;

class UserMatchTest {

    private final Squad home = TestSquads.squad("Rossi");
    private final Squad away = TestSquads.squad("Verdi");

    @Test
    void resultWithTakesTheTeamNamesFromTheSquadsAndTheGoalsFromTheScore() {
        UserMatch match = new UserMatch(3, home, away, 42L, MatchSide.AWAY);

        ExternalMatchResult result = match.resultWith(new Score(2, 1));

        assertThat(result).isEqualTo(new ExternalMatchResult("Rossi", "Verdi", 2, 1));
    }

    @Test
    void resultWithKeepsTheGoalsOnTheirSideWhateverTheUserSide() {
        UserMatch match = new UserMatch(1, home, away, 7L, MatchSide.HOME);

        ExternalMatchResult result = match.resultWith(new Score(0, 4));

        assertThat(result).isEqualTo(new ExternalMatchResult("Rossi", "Verdi", 0, 4));
    }

    @Test
    void resultWithRejectsANullScore() {
        UserMatch match = new UserMatch(1, home, away, 7L, MatchSide.HOME);

        assertThatNullPointerException().isThrownBy(() -> match.resultWith((Score) null));
    }

    @Test
    void aRoundBelowOneIsRejected() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> new UserMatch(0, home, away, 7L, MatchSide.HOME))
                .withMessageContaining("round");
    }

    @Test
    void firstRoundIsAccepted() {
        assertThat(new UserMatch(1, home, away, 7L, MatchSide.HOME).round()).isEqualTo(1);
    }

    @Test
    void nullComponentsAreRejected() {
        assertThatNullPointerException()
                .isThrownBy(() -> new UserMatch(1, null, away, 7L, MatchSide.HOME))
                .withMessageContaining("home");
        assertThatNullPointerException()
                .isThrownBy(() -> new UserMatch(1, home, null, 7L, MatchSide.HOME))
                .withMessageContaining("away");
        assertThatNullPointerException()
                .isThrownBy(() -> new UserMatch(1, home, away, 7L, null))
                .withMessageContaining("user side");
    }

    @Test
    void theFiveArgumentFormHasFreeSelectionsAndNoPrimavera() {
        UserMatch match = new UserMatch(2, home, away, 7L, MatchSide.AWAY);

        assertThat(match.homeSelection()).isEqualTo(SideSelection.free());
        assertThat(match.awaySelection()).isEqualTo(SideSelection.free());
        assertThat(match.youth()).isEmpty();
    }

    @Test
    void theUserSelectionIsTheOneOfTheUserSide() {
        SideSelection homeSelection = SideSelection.of(List.of(home.players().get(0)));
        SideSelection awaySelection = SideSelection.of(List.of(away.players().get(1)));

        UserMatch atHome = new UserMatch(1, home, away, 7L, MatchSide.HOME, homeSelection, awaySelection, List.of());
        UserMatch awayFromHome = new UserMatch(1, home, away, 7L, MatchSide.AWAY, homeSelection, awaySelection,
                List.of());

        assertThat(atHome.userSelection()).isEqualTo(homeSelection);
        assertThat(awayFromHome.userSelection()).isEqualTo(awaySelection);
    }

    @Test
    void theYouthIsCopiedAndTheSelectionsMustNotBeNull() {
        List<Player> youth = new ArrayList<>(List.of(home.players().get(0)));
        UserMatch match = new UserMatch(1, home, away, 7L, MatchSide.HOME, SideSelection.free(),
                SideSelection.free(), youth);
        youth.clear();

        assertThat(match.youth()).hasSize(1);
        assertThatNullPointerException()
                .isThrownBy(() -> new UserMatch(1, home, away, 7L, MatchSide.HOME, null, SideSelection.free(),
                        List.of()))
                .withMessageContaining("home selection");
        assertThatNullPointerException()
                .isThrownBy(() -> new UserMatch(1, home, away, 7L, MatchSide.HOME, SideSelection.free(), null,
                        List.of()))
                .withMessageContaining("away selection");
        assertThatNullPointerException()
                .isThrownBy(() -> new UserMatch(1, home, away, 7L, MatchSide.HOME, SideSelection.free(),
                        SideSelection.free(), null))
                .withMessageContaining("youth");
    }

    @Test
    void theConstructorsWithoutTheCompetitionGiveALeagueMatchPlayedInTheRegularFormat() {
        UserMatch short5 = new UserMatch(1, home, away, 7L, MatchSide.HOME);
        UserMatch eight = new UserMatch(1, home, away, 7L, MatchSide.HOME, SideSelection.free(),
                SideSelection.free(), List.of());

        assertThat(short5.competition()).isEqualTo(MatchCompetition.LEAGUE);
        assertThat(eight.competition()).isEqualTo(MatchCompetition.LEAGUE);
        assertThat(short5.format()).isEqualTo(MatchFormat.REGULAR);
        assertThat(eight.format()).isEqualTo(MatchFormat.REGULAR);
    }

    @Test
    void aCupMatchIsPlayedInTheKnockoutFormat() {
        UserMatch match = new UserMatch(2, home, away, 7L, MatchSide.HOME, SideSelection.free(),
                SideSelection.free(), List.of(), MatchCompetition.CUP);

        assertThat(match.competition()).isEqualTo(MatchCompetition.CUP);
        assertThat(match.format()).isEqualTo(MatchFormat.KNOCKOUT);
        assertThat(match.round()).isEqualTo(2);
    }

    @Test
    void theCompetitionMustNotBeNull() {
        assertThatNullPointerException()
                .isThrownBy(() -> new UserMatch(1, home, away, 7L, MatchSide.HOME, SideSelection.free(),
                        SideSelection.free(), List.of(), null))
                .withMessageContaining("competition");
    }

    @Test
    void resultWithASummaryTakesTheOfficialScoreAndTheIncidentsWithTheTeamNamesOfTheSides() {
        Player homePlayer = home.players().get(0);
        Player awayPlayer = away.players().get(1);
        MatchIncident homeIncident = new MatchIncident.SentOff(MatchSide.HOME, homePlayer);
        MatchIncident awayIncident = new MatchIncident.Injured(MatchSide.AWAY, awayPlayer, InjurySeverity.MEDIUM);
        MatchSummary summary = summaryWith(List.of(goalOf(MatchSide.AWAY), goalOf(MatchSide.AWAY)),
                List.of(homeIncident, awayIncident));
        UserMatch match = new UserMatch(3, home, away, 42L, MatchSide.AWAY);

        ExternalMatchResult result = match.resultWith(summary);

        assertThat(result.home()).isEqualTo("Rossi");
        assertThat(result.away()).isEqualTo("Verdi");
        assertThat(result.homeGoals()).isZero();
        assertThat(result.awayGoals()).isEqualTo(2);
        assertThat(result.incidents()).containsExactly(
                new TeamIncident("Rossi", homeIncident),
                new TeamIncident("Verdi", awayIncident));
    }

    @Test
    void resultWithASummaryLeavesOutTheIncidentsOfThePrimavera() {
        Player rosterPlayer = home.players().get(0);
        Player primavera = TestSquads.squad("Primavera").players().get(1);
        MatchIncident rosterIncident = new MatchIncident.SentOff(MatchSide.HOME, rosterPlayer);
        MatchIncident primaveraIncident = new MatchIncident.Injured(MatchSide.HOME, primavera, InjurySeverity.LIGHT);
        MatchSummary summary = summaryWith(List.of(), List.of(primaveraIncident, rosterIncident));
        UserMatch match = new UserMatch(1, home, away, 7L, MatchSide.HOME, SideSelection.free(),
                SideSelection.free(), List.of(primavera));

        ExternalMatchResult result = match.resultWith(summary);

        assertThat(result.incidents()).containsExactly(new TeamIncident("Rossi", rosterIncident));
    }

    @Test
    void resultWithASummaryCarriesItsRatingsAndTheOtherFormsHaveNone() {
        PlayerRating rating = new PlayerRating("Rossi", home.players().get(0).name(), Role.GOALKEEPER, 90, 65);
        MatchRatings ratings = new MatchRatings(List.of(rating), List.of());
        MatchSummary summary = summaryWith(List.of(), List.of()).withRatings(ratings);
        UserMatch match = new UserMatch(1, home, away, 7L, MatchSide.HOME);

        ExternalMatchResult fromSummary = match.resultWith(summary);
        ExternalMatchResult fromScore = match.resultWith(new Score(0, 0));

        assertThat(fromSummary.ratings()).isEqualTo(ratings);
        assertThat(fromScore.ratings()).isEqualTo(new MatchRatings(List.of(), List.of()));
    }

    @Test
    void resultWithASummaryCarriesItsTalliesAndTheScoreFormHasNone() {
        PlayerTally scorer = new PlayerTally("Rossi", home.players().get(3).name(), 90, 1, 0, 0);
        PlayerTally goalkeeper = new PlayerTally("Verdi", away.players().get(0).name(), 90, 0, 90, 1);
        MatchTallies tallies = new MatchTallies(List.of(scorer), List.of(goalkeeper));
        MatchSummary summary = summaryWith(List.of(), List.of()).withTallies(tallies);
        UserMatch match = new UserMatch(1, home, away, 7L, MatchSide.HOME);

        ExternalMatchResult fromSummary = match.resultWith(summary);
        ExternalMatchResult fromScore = match.resultWith(new Score(0, 0));

        assertThat(fromSummary.tallies()).isEqualTo(tallies);
        assertThat(fromScore.tallies()).isEqualTo(MatchTallies.none());
    }

    @Test
    void resultWithASummaryRejectsNull() {
        UserMatch match = new UserMatch(1, home, away, 7L, MatchSide.HOME);

        assertThatNullPointerException().isThrownBy(() -> match.resultWith((MatchSummary) null));
    }

    private ScoredGoal goalOf(MatchSide side) {
        MatchTime time = new MatchTime(MatchPeriod.FIRST_HALF, 600);
        return new ScoredGoal(side, home.players().get(3), time);
    }

    private static MatchSummary summaryWith(List<ScoredGoal> goals, List<MatchIncident> incidents) {
        TeamStatistics statistics = new TeamStatistics(0, 0, 0.0, 0, ContourCounters.none());
        return new MatchSummary(goals, statistics, statistics, null, incidents);
    }
}
