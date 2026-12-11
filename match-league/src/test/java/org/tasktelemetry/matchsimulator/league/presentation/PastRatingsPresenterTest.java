package org.tasktelemetry.matchsimulator.league.presentation;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.tasktelemetry.matchsimulator.league.history.SeasonHistory;
import org.tasktelemetry.matchsimulator.league.history.SeasonRecord;
import org.tasktelemetry.matchsimulator.league.rating.PlayerKey;
import org.tasktelemetry.matchsimulator.league.rating.RatingLedger;
import org.tasktelemetry.matchsimulator.league.rating.SeasonPerformance;

class PastRatingsPresenterTest {

    private static final String TEAM = "a1";
    private static final String PLAYER = "a1 defender";
    private static final int MINUTES_OF_A_MATCH = 90;

    private final PastRatingsPresenter presenter = new PastRatingsPresenter(LeaguePresenter.italianMessages());

    @Test
    void theSeasonsAreListedMostRecentFirstWithTheAverageWeightedOnMinutes() {
        SeasonRecord first = recordOf(1, PLAYER, performanceOf(1, 64));
        SeasonRecord second = recordOf(2, PLAYER, performanceOf(3, 70));
        SeasonHistory history = SeasonHistory.of(List.of(first, second));

        PastRatingsView view = presenter.viewOf(history, TEAM, PLAYER);

        assertThat(view.title()).isEqualTo("Pagelle delle stagioni passate");
        assertThat(view.lines()).containsExactly(
                "Stagione 2: pagella media 7,0 in 3 partite",
                "Stagione 1: pagella media 6,4 in 1 partita");
    }

    @Test
    void aSeasonWithoutRatingsOfThePlayerHasNoLine() {
        SeasonRecord rated = recordOf(1, PLAYER, performanceOf(2, 62));
        SeasonRecord otherPlayer = recordOf(2, "a1 forward", performanceOf(2, 80));
        SeasonRecord noRatings = new SeasonRecord(3, RatingLedger.EMPTY, Optional.empty());
        SeasonHistory history = SeasonHistory.of(List.of(rated, otherPlayer, noRatings));

        PastRatingsView view = presenter.viewOf(history, TEAM, PLAYER);

        assertThat(view.lines()).containsExactly("Stagione 1: pagella media 6,2 in 2 partite");
    }

    @Test
    void aPlayerOfAnotherTeamWithTheSameNameIsNotListed() {
        SeasonRecord otherTeam = recordOfTeam(1, "a2", PLAYER, performanceOf(2, 62));
        SeasonHistory history = SeasonHistory.of(List.of(otherTeam));

        PastRatingsView view = presenter.viewOf(history, TEAM, PLAYER);

        assertThat(view).isEqualTo(PastRatingsView.none());
    }

    @Test
    void withoutAnyLineTheViewIsNoneWithEmptyTitleAndLines() {
        PastRatingsView fromEmptyHistory = presenter.viewOf(SeasonHistory.empty(), TEAM, PLAYER);

        assertThat(fromEmptyHistory).isEqualTo(PastRatingsView.none());
        assertThat(fromEmptyHistory.title()).isEmpty();
        assertThat(fromEmptyHistory.lines()).isEmpty();
    }

    private static SeasonPerformance performanceOf(int matches, int averageTenths) {
        int minutes = matches * MINUTES_OF_A_MATCH;
        long ratingMinutesSum = (long) averageTenths * minutes;
        return new SeasonPerformance(matches, minutes, ratingMinutesSum);
    }

    private static SeasonRecord recordOf(int seasonNumber, String playerName, SeasonPerformance performance) {
        return recordOfTeam(seasonNumber, TEAM, playerName, performance);
    }

    private static SeasonRecord recordOfTeam(int seasonNumber, String teamName, String playerName,
            SeasonPerformance performance) {
        Map<PlayerKey, SeasonPerformance> entries = new LinkedHashMap<>();
        entries.put(new PlayerKey(teamName, playerName), performance);
        RatingLedger ratings = RatingLedger.of(entries);
        return new SeasonRecord(seasonNumber, ratings, Optional.empty());
    }
}
