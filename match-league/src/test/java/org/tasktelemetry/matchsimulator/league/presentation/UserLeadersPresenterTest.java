package org.tasktelemetry.matchsimulator.league.presentation;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Map;
import java.util.TreeMap;

import org.junit.jupiter.api.Test;
import org.tasktelemetry.matchsimulator.league.CupSeasons;
import org.tasktelemetry.matchsimulator.league.model.League;
import org.tasktelemetry.matchsimulator.league.model.PlayerId;
import org.tasktelemetry.matchsimulator.league.model.Season;
import org.tasktelemetry.matchsimulator.league.tally.SeasonTally;
import org.tasktelemetry.matchsimulator.league.tally.TallyLedger;

class UserLeadersPresenterTest {

    private static final int ROUNDS_PLAYED = 6;
    private static final int MINUTES_PLAYED = 540;

    private final LeaguePresenter presenter = LeaguePresenter.italian();

    @Test
    void theUserPlayersOnTheTopPlaceAreAnnouncedAsTheLeaderOfTheGroup() {
        Season season = seasonOfTheUser("a1");

        SeasonReviewView view = presenter.seasonReview(season);

        assertThat(view.leadersTitle()).isEqualTo("I tuoi giocatori in classifica");
        assertThat(view.leadersLines()).containsExactly(
                "Capocannoniere del girone: a1 forward, 9 gol",
                "Miglior portiere del girone: a1 goalkeeper, 0,50 gol subiti ogni 90 minuti");
    }

    @Test
    void theUserPlayersBelowTheTopPlaceHaveTheirPositionAndTheLeadersOfOtherTeamsAreLeftOut() {
        Season season = seasonOfTheUser("a2");

        SeasonReviewView view = presenter.seasonReview(season);

        assertThat(view.leadersLines()).containsExactly(
                "a2 forward: 2° nella classifica cannonieri, 5 gol",
                "a2 goalkeeper: 2° nella classifica portieri, 0,83 gol subiti ogni 90 minuti");
    }

    @Test
    void withoutUserPlayersOnThePodiumsThereAreNoLines() {
        Season season = seasonOfTheUser("b1");

        SeasonReviewView view = presenter.seasonReview(season);

        assertThat(view.leadersLines()).isEmpty();
    }

    private static Season seasonOfTheUser(String userTeam) {
        League league = CupSeasons.twoSeriesLeague(userTeam);
        Season season = CupSeasons.finishedWithoutCup(league);
        season.recordTallies(tallies(league));
        return season;
    }

    private static TallyLedger tallies(League league) {
        Map<PlayerId, SeasonTally> byId = new TreeMap<>();
        byId.put(league.idOf("a1", "a1 forward"), scorer(9));
        byId.put(league.idOf("a2", "a2 forward"), scorer(5));
        byId.put(league.idOf("a1", "a1 goalkeeper"), goalkeeper(3));
        byId.put(league.idOf("a2", "a2 goalkeeper"), goalkeeper(5));
        return TallyLedger.of(byId);
    }

    private static SeasonTally scorer(int goals) {
        return new SeasonTally(ROUNDS_PLAYED, MINUTES_PLAYED, goals, 0, 0);
    }

    private static SeasonTally goalkeeper(int goalsConceded) {
        return new SeasonTally(ROUNDS_PLAYED, MINUTES_PLAYED, 0, MINUTES_PLAYED, goalsConceded);
    }
}
