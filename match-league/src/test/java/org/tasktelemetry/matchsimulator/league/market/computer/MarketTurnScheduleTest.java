package org.tasktelemetry.matchsimulator.league.market.computer;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;
import static org.tasktelemetry.matchsimulator.league.market.computer.ComputerSeasons.BRAVO;
import static org.tasktelemetry.matchsimulator.league.market.computer.ComputerSeasons.CHARLIE;
import static org.tasktelemetry.matchsimulator.league.market.computer.ComputerSeasons.DELTA;
import static org.tasktelemetry.matchsimulator.league.market.computer.ComputerSeasons.USER;
import static org.tasktelemetry.matchsimulator.league.market.computer.ComputerSeasons.THREE_STARS_LEVEL;

import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.tasktelemetry.matchsimulator.league.market.MarketProfile;
import org.tasktelemetry.matchsimulator.league.model.League;
import org.tasktelemetry.matchsimulator.league.model.Season;

class MarketTurnScheduleTest {

    private static final int TURN_EVERY = 3;

    private final MarketTurnSchedule schedule = MarketTurnSchedule.of(MarketProfile.defaults().computer());
    private final Season season = seasonOfFourClubs();

    @Test
    void theComputerClubsAreTheOnesOfTheLeagueExceptTheUserInAlphabeticalOrder() {
        List<String> clubs = schedule.computerClubsOf(season);

        assertThat(clubs).containsExactly(BRAVO, CHARLIE, DELTA);
    }

    @Test
    void everyClubMovesOnceEveryThreeRounds() {
        List<String> movers = new ArrayList<>();
        for (int round = 1; round <= TURN_EVERY * 2; round++) {
            movers.addAll(schedule.movesAfter(season, round));
        }

        assertThat(movers).containsExactlyInAnyOrder(BRAVO, BRAVO, CHARLIE, CHARLIE, DELTA, DELTA);
    }

    @Test
    void theTurnsAreStaggeredByTheAlphabeticalPositionOfTheClub() {
        assertThat(schedule.movesAfter(season, 3)).containsExactly(BRAVO);
        assertThat(schedule.movesAfter(season, 4)).containsExactly(CHARLIE);
        assertThat(schedule.movesAfter(season, 5)).containsExactly(DELTA);
        assertThat(schedule.movesAfter(season, 6)).containsExactly(BRAVO);
    }

    @Test
    void theUserTeamNeverHasATurn() {
        for (int round = 0; round <= TURN_EVERY * 2; round++) {
            assertThat(schedule.movesAfter(season, round)).doesNotContain(USER);
        }
    }

    @Test
    void whenEveryRoundIsATurnEveryComputerClubMovesInAlphabeticalOrder() {
        MarketTurnSchedule everyRound = MarketTurnSchedule.of(ComputerSeasons.marketWithTurnEvery(1).computer());

        List<String> movers = everyRound.movesAfter(season, 1);

        assertThat(movers).containsExactly(BRAVO, CHARLIE, DELTA);
    }

    @Test
    void theOrderOfTheClubsInTheLeagueDoesNotChangeTheTurns() {
        League shuffled = ComputerSeasons.league(List.of(
                ComputerSeasons.standardSquad(USER, THREE_STARS_LEVEL),
                ComputerSeasons.standardSquad(DELTA, THREE_STARS_LEVEL),
                ComputerSeasons.standardSquad(CHARLIE, THREE_STARS_LEVEL),
                ComputerSeasons.standardSquad(BRAVO, THREE_STARS_LEVEL)));
        Season shuffledSeason = Season.started(shuffled);

        assertThat(schedule.movesAfter(shuffledSeason, 4)).containsExactly(CHARLIE);
    }

    @Test
    void aNegativeRoundIsRefused() {
        assertThatIllegalArgumentException().isThrownBy(() -> schedule.movesAfter(season, -1))
                .withMessageContaining("-1");
    }

    @Test
    void aMissingProfileOrSeasonIsRefused() {
        assertThatNullPointerException().isThrownBy(() -> MarketTurnSchedule.of(null));
        assertThatNullPointerException().isThrownBy(() -> schedule.movesAfter(null, 1));
    }

    private static Season seasonOfFourClubs() {
        League league = ComputerSeasons.league(
                ComputerSeasons.standardSquad(USER, THREE_STARS_LEVEL),
                ComputerSeasons.standardSquad(BRAVO, THREE_STARS_LEVEL),
                ComputerSeasons.standardSquad(CHARLIE, THREE_STARS_LEVEL),
                ComputerSeasons.standardSquad(DELTA, THREE_STARS_LEVEL));
        return Season.started(league);
    }
}
