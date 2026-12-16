package org.tasktelemetry.matchsimulator.league.presentation;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.tasktelemetry.matchsimulator.league.TestSquads;
import org.tasktelemetry.matchsimulator.league.history.SeasonHistory;
import org.tasktelemetry.matchsimulator.league.history.SeasonRecord;
import org.tasktelemetry.matchsimulator.league.management.ManagementApproval;
import org.tasktelemetry.matchsimulator.league.model.League;
import org.tasktelemetry.matchsimulator.league.model.LeagueGroup;
import org.tasktelemetry.matchsimulator.league.model.PlayerId;
import org.tasktelemetry.matchsimulator.league.model.Season;
import org.tasktelemetry.matchsimulator.league.rating.RatingLedger;
import org.tasktelemetry.matchsimulator.league.rating.SeasonPerformance;

class PlayerDetailPastRatingsTest {

    private static final int DEFENDER_INDEX = 1;
    private static final int FORWARD_INDEX = 3;
    private static final int MINUTES_OF_A_MATCH = 90;
    private static final int THIRD_SEASON = 3;
    private static final League LEAGUE = userLeague();

    private final LeaguePresenter presenter = LeaguePresenter.italian();

    @Test
    void pastSeasonsAreListedMostRecentFirstWithTheWeightedAverage() {
        Season season = seasonWithTwoPastSeasons();

        PlayerDetailView view = presenter.playerDetail(season, DEFENDER_INDEX);

        assertThat(view.pastRatings().title()).isEqualTo("Pagelle delle stagioni passate");
        assertThat(view.pastRatings().lines()).containsExactly(
                "Stagione 2: pagella media 7,0 in 3 partite",
                "Stagione 1: pagella media 6,4 in 1 partita");
    }

    @Test
    void aPlayerWithoutRatingsInThePastSeasonsHasNoPastRatings() {
        Season season = seasonWithTwoPastSeasons();

        PlayerDetailView view = presenter.playerDetail(season, FORWARD_INDEX);

        assertThat(view.pastRatings()).isEqualTo(PastRatingsView.none());
    }

    @Test
    void aSeasonWithoutHistoryHasNoPastRatings() {
        League league = userLeague();

        PlayerDetailView view = presenter.playerDetail(new Season(league), DEFENDER_INDEX);

        assertThat(view.pastRatings()).isEqualTo(PastRatingsView.none());
    }

    @Test
    void thePlayerOfAnotherTeamShowsItsOwnPastRatings() {
        Season season = seasonWithTwoPastSeasons();

        PlayerDetailView ofOtherTeam = presenter.playerDetailOf(season, "a2", DEFENDER_INDEX);
        PlayerDetailView ofUserTeam = presenter.playerDetailOf(season, "a1", DEFENDER_INDEX);

        assertThat(ofOtherTeam.pastRatings().lines()).containsExactly("Stagione 2: pagella media 5,5 in 2 partite");
        assertThat(ofUserTeam.pastRatings().lines()).hasSize(2);
    }

    @Test
    void thePreviewOfALeagueHasNoPastRatings() {
        PlayerDetailView view = presenter.playerDetailOf(userLeague(), "a1", DEFENDER_INDEX);

        assertThat(view.pastRatings()).isEqualTo(PastRatingsView.none());
    }

    private static Season seasonWithTwoPastSeasons() {
        SeasonRecord first = recordOf(1, entry("a1", "a1 defender", 1, 64));
        SeasonRecord second = recordOf(2, entry("a1", "a1 defender", 3, 70), entry("a2", "a2 defender", 2, 55));
        SeasonHistory history = SeasonHistory.of(List.of(first, second));
        return Season.started(userLeague(), THIRD_SEASON, ManagementApproval.opening(), history);
    }

    private static Map.Entry<PlayerId, SeasonPerformance> entry(String team, String player, int matches,
            int averageTenths) {
        int minutes = matches * MINUTES_OF_A_MATCH;
        SeasonPerformance performance = new SeasonPerformance(matches, minutes, (long) averageTenths * minutes);
        PlayerId id = LEAGUE.idOf(team, player);
        return Map.entry(id, performance);
    }

    @SafeVarargs
    private static SeasonRecord recordOf(int seasonNumber, Map.Entry<PlayerId, SeasonPerformance>... entries) {
        Map<PlayerId, SeasonPerformance> byPlayer = new LinkedHashMap<>();
        for (Map.Entry<PlayerId, SeasonPerformance> entry : entries) {
            byPlayer.put(entry.getKey(), entry.getValue());
        }
        RatingLedger ratings = RatingLedger.of(byPlayer);
        return new SeasonRecord(seasonNumber, ratings, Optional.empty());
    }

    private static League userLeague() {
        LeagueGroup group = TestSquads.groupOfFour("A", 1, "a1", "a2", "a3", "a4");
        League league = new League(7L, List.of(group), null);
        return league.withUserTeam("a1");
    }
}
