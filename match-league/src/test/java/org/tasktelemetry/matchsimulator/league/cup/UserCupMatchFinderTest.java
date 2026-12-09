package org.tasktelemetry.matchsimulator.league.cup;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;

import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.tasktelemetry.matchsimulator.league.CupSeasons;
import org.tasktelemetry.matchsimulator.league.TestSquads;
import org.tasktelemetry.matchsimulator.league.availability.Absences;
import org.tasktelemetry.matchsimulator.league.model.Fixture;
import org.tasktelemetry.matchsimulator.league.model.League;
import org.tasktelemetry.matchsimulator.league.model.LeagueGroup;
import org.tasktelemetry.matchsimulator.league.model.Season;
import org.tasktelemetry.matchsimulator.league.seed.MatchSeedDeriver;

class UserCupMatchFinderTest {

    private static final long LEAGUE_SEED = 77L;

    private final UserCupMatchFinder finder = UserCupMatchFinder.standard();
    private final MatchSeedDeriver seeds = new MatchSeedDeriver();

    @Test
    void withAWaitingTurnItIsTheTieOfTheUserDrawnForTheTurnWithItsCupSeed() {
        Season season = CupSeasons.firstTurnWaiting(league("Rossi"), Absences.none());
        CupDraw draw = CupDrawer.standard().draw(LEAGUE_SEED, 1, season.cupSurvivors());
        int tieIndex = draw.tieIndexOf("Rossi").orElseThrow();

        UserCupMatch match = finder.waitingMatchOf(season).orElseThrow();

        assertThat(match.turn()).isEqualTo(1);
        assertThat(match.survivorsAtStart()).isEqualTo(4);
        assertThat(match.tie()).isEqualTo(draw.ties().get(tieIndex));
        assertThat(match.seed()).isEqualTo(seeds.cupSeedOf(LEAGUE_SEED, 1, tieIndex));
    }

    @Test
    void theSameSeasonGivesTheSameMatchEveryTime() {
        Season season = CupSeasons.firstTurnWaiting(league("Rossi"), Absences.none());

        Optional<UserCupMatch> first = finder.waitingMatchOf(season);
        Optional<UserCupMatch> second = UserCupMatchFinder.standard().waitingMatchOf(season);

        assertThat(second).isEqualTo(first);
    }

    @Test
    void thereIsNoMatchWhenTheUserIsOutOfTheWaitingTurn() {
        Season season = CupSeasons.finalWaitingWithTheUserEliminated(league("Rossi"), "Rossi");

        assertThat(season.pendingCupTurn()).isPresent();
        assertThat(finder.waitingMatchOf(season)).isEmpty();
    }

    @Test
    void thereIsNoMatchWhenNoTurnIsWaitingOrTheLeagueHasNoUserTeam() {
        Season noTurnWaiting = Season.started(league("Rossi"));
        Season withoutUser = CupSeasons.firstTurnWaiting(league(null), Absences.none());

        assertThat(finder.waitingMatchOf(noTurnWaiting)).isEmpty();
        assertThat(finder.waitingMatchOf(withoutUser)).isEmpty();
    }

    @Test
    void thereIsNoMatchWhenTheSeasonIsOver() {
        League twoSeries = CupSeasons.twoSeriesLeague("a2");
        Season over = CupSeasons.finishedWithCup(twoSeries, "a2", CupSeasons.NEVER);

        assertThat(finder.waitingMatchOf(over)).isEmpty();
    }

    @Test
    void theMatchRejectsATurnBelowOneAndFewerThanTwoSurvivors() {
        Fixture tie = new Fixture("Rossi", "Verdi");

        assertThatIllegalArgumentException().isThrownBy(() -> new UserCupMatch(0, 4, tie, 1L));
        assertThatIllegalArgumentException().isThrownBy(() -> new UserCupMatch(1, 1, tie, 1L));
        assertThatNullPointerException().isThrownBy(() -> new UserCupMatch(1, 4, null, 1L));
    }

    private static League league(String userTeamName) {
        LeagueGroup group = TestSquads.groupOfFour("A", 1, "Rossi", "Verdi", "Blu", "Gialli");
        return new League(LEAGUE_SEED, List.of(group), userTeamName);
    }
}
