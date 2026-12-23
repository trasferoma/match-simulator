package org.tasktelemetry.matchsimulator.league.presentation;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.Map;
import java.util.stream.IntStream;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.MethodSource;
import org.tasktelemetry.matchsimulator.league.TestSquads;
import org.tasktelemetry.matchsimulator.league.model.League;
import org.tasktelemetry.matchsimulator.league.model.LeagueGroup;
import org.tasktelemetry.matchsimulator.league.model.MatchResult;
import org.tasktelemetry.matchsimulator.league.model.Season;
import org.tasktelemetry.matchsimulator.league.tracking.TrackedTeams;

class TrackedTeamsPresenterTest {

    private static final long LEAGUE_SEED = 2026L;
    private static final String USER_TEAM = "Rossi";
    private static final int ROUNDS_OF_A_GROUP_OF_FOUR = 6;
    private static final Map<String, Integer> FIRST_ROUND_GOALS = Map.of("Rossi", 1, "Blu", 2, "Neri", 1,
            "Viola", 1);
    private static final Map<String, Integer> SECOND_ROUND_GOALS = Map.of("Rossi", 2, "Blu", 2, "Gialli", 1,
            "Verdi", 1, "Neri", 3, "Viola", 1, "Bianchi", 2);
    private static final Map<String, Integer> NO_GOALS = Map.of();

    private final LeaguePresenter presenter = LeaguePresenter.italian();

    @Test
    void withFiveTrackedTeamsTheButtonOfAnotherTeamIsDisabledUntilOneIsRemoved() {
        Season season = new Season(league());
        season.recordTrackedTeams(new TrackedTeams(List.of("Verdi", "Blu", "Gialli", "Neri", "Bianchi")));

        TeamTrackingView another = presenter.teamTrackingOf(season, "Viola").orElseThrow();
        TeamTrackingView alreadyTracked = presenter.teamTrackingOf(season, "Neri").orElseThrow();

        assertThat(another.enabled()).isFalse();
        assertThat(another.tracked()).isFalse();
        assertThat(alreadyTracked.enabled()).isTrue();
        assertThat(alreadyTracked.tracked()).isTrue();

        TeamTrackingView afterRemoving = presenter.toggleTracking(season, "Neri");

        assertThat(afterRemoving.tracked()).isFalse();
        assertThat(afterRemoving.enabled()).isTrue();
        assertThat(presenter.teamTrackingOf(season, "Viola").orElseThrow().enabled()).isTrue();
    }

    @Test
    void togglingATeamAlternatesTheLabel() {
        Season season = new Season(league());

        TeamTrackingView tracking = presenter.toggleTracking(season, "Verdi");

        assertThat(tracking).isEqualTo(new TeamTrackingView(true, "Non tracciare più", true));

        TeamTrackingView notTracking = presenter.toggleTracking(season, "Verdi");

        assertThat(notTracking).isEqualTo(new TeamTrackingView(false, "Traccia questa squadra", true));
    }

    @ParameterizedTest
    @MethodSource("situationsWithoutButton")
    void thereIsNoButtonForTheUserTeamOrWhenTheSeasonIsOver(String situation, Season season, String teamName) {
        assertThat(presenter.teamTrackingOf(season, teamName)).as(situation).isEmpty();
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
        "Neri|WON|Vittoria|3-1 contro Viola|1° in Serie B - girone 1",
        "Rosa|LOST|Sconfitta|0-2 contro Bianchi|4° in Serie B - girone 1",
        "Bianchi|WON|Vittoria|2-0 contro Rosa|2° in Serie B - girone 1",
        "Viola|LOST|Sconfitta|1-3 contro Neri|3° in Serie B - girone 1",
        "Gialli|DRAWN|Pareggio|1-1 contro Verdi|4° in Serie A",
        "Verdi|DRAWN|Pareggio|1-1 contro Gialli|3° in Serie A",
        "Blu|DRAWN|Pareggio|2-2 contro Rossi|1° in Serie A"})
    void aTrackedTeamHasALineWithOutcomeScoreOpponentPositionAndSeries(String teamName, TrackedOutcome outcome,
            String outcomeLabel, String score, String standing) {
        Season season = seasonAfterTwoRounds();
        season.recordTrackedTeams(new TrackedTeams(List.of(teamName)));

        TrackedRoundView view = presenter.trackedTeamsAfterRoundOf(season).orElseThrow();

        TrackedTeamLineView expectedLine = new TrackedTeamLineView(teamName, outcome, outcomeLabel, score,
                standing);
        assertThat(view.title()).isEqualTo("Le squadre che segui");
        assertThat(view.lines()).containsExactly(expectedLine);
    }

    @Test
    void theLinesFollowTheTrackingOrderAndNameTheGirone() {
        Season season = seasonAfterTwoRounds();
        season.recordTrackedTeams(new TrackedTeams(List.of("Marroni", "Neri", "Rosa")));

        TrackedRoundView view = presenter.trackedTeamsAfterRoundOf(season).orElseThrow();

        assertThat(view.lines()).extracting(TrackedTeamLineView::teamName)
                .containsExactly("Marroni", "Neri", "Rosa");
        assertThat(view.lines().get(0).standing()).endsWith(" in Serie B - girone 2");
        assertThat(view.lines().get(1).standing()).endsWith(" in Serie B - girone 1");
        assertThat(view.lines().get(2).standing()).endsWith(" in Serie B - girone 1");
    }

    @Test
    void afterTheLastRoundTheLineUsesTheFinalPositions() {
        Season season = seasonAfterTwoRounds();
        season.recordTrackedTeams(new TrackedTeams(List.of("Neri")));
        IntStream.range(2, ROUNDS_OF_A_GROUP_OF_FOUR)
                .forEach(round -> closeNextRound(season, NO_GOALS));

        TrackedRoundView view = presenter.trackedTeamsAfterRoundOf(season).orElseThrow();

        assertThat(season.isOver()).isTrue();
        TrackedTeamLineView expectedLine = new TrackedTeamLineView("Neri", TrackedOutcome.DRAWN, "Pareggio",
                "0-0 contro Rosa", "1° in Serie B - girone 1");
        assertThat(view.lines()).containsExactly(expectedLine);
    }

    @Test
    void thereIsNoViewWithoutTrackedTeamsOrBeforeTheFirstClosedRound() {
        Season withoutTracked = seasonAfterTwoRounds();
        Season beforeTheFirstRound = new Season(league());
        beforeTheFirstRound.recordTrackedTeams(new TrackedTeams(List.of("Neri")));

        assertThat(presenter.trackedTeamsAfterRoundOf(withoutTracked)).isEmpty();
        assertThat(presenter.trackedTeamsAfterRoundOf(beforeTheFirstRound)).isEmpty();
    }

    private static Stream<Arguments> situationsWithoutButton() {
        Season finished = new Season(league());
        IntStream.range(0, ROUNDS_OF_A_GROUP_OF_FOUR)
                .forEach(round -> closeNextRound(finished, NO_GOALS));
        return Stream.of(
                Arguments.of("the user team", new Season(league()), USER_TEAM),
                Arguments.of("a finished season", finished, "Verdi"));
    }

    private static Season seasonAfterTwoRounds() {
        Season season = new Season(league());
        closeNextRound(season, FIRST_ROUND_GOALS);
        closeNextRound(season, SECOND_ROUND_GOALS);
        return season;
    }

    private static void closeNextRound(Season season, Map<String, Integer> goalsByTeam) {
        int round = season.nextRound();
        List<MatchResult> results = season.league().groups().stream()
                .flatMap(group -> group.calendar().fixturesOf(round).stream())
                .map(fixture -> new MatchResult(round, fixture.home(), fixture.away(),
                        goalsByTeam.getOrDefault(fixture.home(), 0), goalsByTeam.getOrDefault(fixture.away(), 0)))
                .toList();
        season.closeRound(results);
    }

    private static League league() {
        LeagueGroup serieA = TestSquads.groupOfFour("A", 1, "Rossi", "Verdi", "Blu", "Gialli");
        LeagueGroup firstGroupOfB = TestSquads.groupOfFour("B", 1, "Neri", "Bianchi", "Viola", "Rosa");
        LeagueGroup secondGroupOfB = TestSquads.groupOfFour("B", 2, "Lilla", "Grigi", "Arancio", "Marroni");
        return new League(LEAGUE_SEED, List.of(serieA, firstGroupOfB, secondGroupOfB), USER_TEAM);
    }
}
