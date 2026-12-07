package org.tasktelemetry.matchsimulator.league.model;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.tasktelemetry.matchsimulator.league.TestSquads;

class SeasonTest {

    private static final int ROUND_COUNT = 6;

    @Test
    void aNewSeasonHasNoClosedRound() {
        Season season = new Season(league());

        assertThat(season.closedRoundCount()).isZero();
        assertThat(season.nextRound()).isEqualTo(1);
        assertThat(season.isOver()).isFalse();
        assertThat(season.closedResults()).isEmpty();
        assertThat(season.league()).isEqualTo(league());
    }

    @Test
    void closingARoundAdvancesTheSeason() {
        Season season = new Season(league());

        season.closeRound(resultsOfRound(1));

        assertThat(season.closedRoundCount()).isEqualTo(1);
        assertThat(season.nextRound()).isEqualTo(2);
        assertThat(season.closedResults()).containsExactly(resultsOfRound(1));
    }

    @Test
    void theSeasonIsOverWhenEveryRoundIsClosed() {
        Season season = new Season(league());

        closeAllRounds(season);

        assertThat(season.isOver()).isTrue();
        assertThat(season.closedRoundCount()).isEqualTo(ROUND_COUNT);
    }

    @Test
    void resultsAreKeptByGroupThenByCalendarOrderWhateverTheOrderGiven() {
        Season season = new Season(league());
        List<MatchResult> reversed = new ArrayList<>(resultsOfRound(1));
        Collections.reverse(reversed);

        season.closeRound(reversed);

        assertThat(season.closedResults().get(0)).isEqualTo(resultsOfRound(1));
    }

    @Test
    void aRoundMissingAResultIsRejectedWithoutAnyEffect() {
        Season season = new Season(league());
        List<MatchResult> missingOne = new ArrayList<>(resultsOfRound(1));
        missingOne.remove(3);

        assertThatThrownBy(() -> season.closeRound(missingOne))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("round 1")
                .hasMessageContaining("b3");

        assertThat(season.closedRoundCount()).isZero();
        assertThat(season.closedResults()).isEmpty();
        season.closeRound(resultsOfRound(1));
        assertThat(season.closedRoundCount()).isEqualTo(1);
    }

    @Test
    void aRoundWithAnExtraResultIsRejectedWithoutAnyEffect() {
        Season season = new Season(league());
        List<MatchResult> withExtra = new ArrayList<>(resultsOfRound(1));
        withExtra.add(new MatchResult(1, "a1", "a3", 1, 0));

        assertThatThrownBy(() -> season.closeRound(withExtra))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("a1");

        assertThat(season.closedRoundCount()).isZero();
        assertThat(season.closedResults()).isEmpty();
    }

    @Test
    void aRoundWithADuplicatedResultIsRejectedWithoutAnyEffect() {
        Season season = new Season(league());
        List<MatchResult> duplicated = new ArrayList<>(resultsOfRound(1));
        duplicated.set(1, duplicated.get(0));

        assertThatThrownBy(() -> season.closeRound(duplicated))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("more than one result");

        assertThat(season.closedRoundCount()).isZero();
        assertThat(season.closedResults()).isEmpty();
    }

    @Test
    void resultsOfAnotherRoundAreRejectedWithoutAnyEffect() {
        Season season = new Season(league());

        assertThatThrownBy(() -> season.closeRound(resultsOfRound(2)))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("round 1");

        assertThat(season.closedRoundCount()).isZero();
        assertThat(season.closedResults()).isEmpty();
    }

    @Test
    void aResultOfAFixtureNotInTheNextRoundIsRejectedWithoutAnyEffect() {
        Season season = new Season(league());
        List<MatchResult> reversedFixture = new ArrayList<>(resultsOfRound(1));
        reversedFixture.set(0, new MatchResult(1, "a2", "a1", 0, 0));

        assertThatThrownBy(() -> season.closeRound(reversedFixture))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("a2");

        assertThat(season.closedRoundCount()).isZero();
        assertThat(season.closedResults()).isEmpty();
    }

    @Test
    void anEmptyListIsRejectedWithoutAnyEffect() {
        Season season = new Season(league());

        assertThatThrownBy(() -> season.closeRound(List.of()))
                .isInstanceOf(IllegalArgumentException.class);

        assertThat(season.closedRoundCount()).isZero();
    }

    @Test
    void aFailedCloseAfterSomeRoundsLeavesThoseRoundsUntouched() {
        Season season = new Season(league());
        season.closeRound(resultsOfRound(1));
        List<List<MatchResult>> before = season.closedResults();

        assertThatThrownBy(() -> season.closeRound(resultsOfRound(1)))
                .isInstanceOf(IllegalArgumentException.class);

        assertThat(season.closedResults()).isEqualTo(before);
        assertThat(season.nextRound()).isEqualTo(2);
    }

    @Test
    void nullResultsAndNullElementsAreRejected() {
        Season season = new Season(league());
        List<MatchResult> withNull = new ArrayList<>(resultsOfRound(1));
        withNull.set(0, null);

        assertThatNullPointerException().isThrownBy(() -> season.closeRound(null))
                .withMessage("round results must not be null");
        assertThatNullPointerException().isThrownBy(() -> season.closeRound(withNull))
                .withMessage("round results must not contain null");
        assertThat(season.closedRoundCount()).isZero();
    }

    @Test
    void closingARoundOfAFinishedSeasonIsRefused() {
        Season season = new Season(league());
        closeAllRounds(season);

        assertThatThrownBy(() -> season.closeRound(resultsOfRound(1)))
                .isInstanceOf(IllegalStateException.class);
        assertThat(season.closedRoundCount()).isEqualTo(ROUND_COUNT);
    }

    @Test
    void theNextRoundOfAFinishedSeasonIsRefused() {
        Season season = new Season(league());
        closeAllRounds(season);

        assertThatThrownBy(season::nextRound).isInstanceOf(IllegalStateException.class);
    }

    @Test
    void aSeasonBuiltWithClosedRoundsClosesThemInOrder() {
        Season season = new Season(league(), List.of(resultsOfRound(1), resultsOfRound(2)));

        assertThat(season.closedRoundCount()).isEqualTo(2);
        assertThat(season.nextRound()).isEqualTo(3);
        assertThat(season.closedResults()).containsExactly(resultsOfRound(1), resultsOfRound(2));
    }

    @Test
    void aSeasonBuiltWithRoundsOutOfOrderIsRejected() {
        List<List<MatchResult>> outOfOrder = List.of(resultsOfRound(2), resultsOfRound(1));

        assertThatThrownBy(() -> new Season(league(), outOfOrder))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("round 1");
    }

    @Test
    void aSeasonBuiltWithMoreRoundsThanTheCalendarIsRejected() {
        List<List<MatchResult>> tooMany = new ArrayList<>();
        for (int round = 1; round <= ROUND_COUNT; round++) {
            tooMany.add(resultsOfRound(round));
        }
        tooMany.add(resultsOfRound(1));

        assertThatThrownBy(() -> new Season(league(), tooMany))
                .isInstanceOf(IllegalStateException.class);
    }

    @Test
    void aSeasonRejectsNullArguments() {
        assertThatNullPointerException().isThrownBy(() -> new Season(null))
                .withMessage("season league must not be null");
        assertThatNullPointerException().isThrownBy(() -> new Season(league(), null))
                .withMessage("season closed rounds must not be null");
    }

    @Test
    void closedResultsCannotBeUsedToChangeTheSeason() {
        Season season = new Season(league());
        season.closeRound(resultsOfRound(1));

        List<List<MatchResult>> exposed = season.closedResults();

        assertThatThrownBy(() -> exposed.add(resultsOfRound(2)))
                .isInstanceOf(UnsupportedOperationException.class);
        assertThatThrownBy(() -> exposed.get(0).clear())
                .isInstanceOf(UnsupportedOperationException.class);
    }

    @Test
    void thereIsNoUserFixtureWithoutAUserTeam() {
        Season season = new Season(league());

        assertThat(season.userFixtureOfNextRound()).isEmpty();
    }

    @Test
    void theUserFixtureIsTheOneOfTheNextRound() {
        Season season = new Season(league().withUserTeam("b3"));

        assertThat(season.userFixtureOfNextRound()).contains(new Fixture("b3", "b4"));
        season.closeRound(resultsOfRound(1));
        assertThat(season.userFixtureOfNextRound()).contains(new Fixture("b1", "b3"));
    }

    @Test
    void thereIsNoUserFixtureWhenTheSeasonIsOver() {
        Season season = new Season(league().withUserTeam("a1"));
        closeAllRounds(season);

        assertThat(season.userFixtureOfNextRound()).isEmpty();
    }

    @Test
    void resultsOfAGroupAreOnlyItsOwnInRoundOrder() {
        League league = league();
        Season season = new Season(league, List.of(resultsOfRound(1), resultsOfRound(2)));
        LeagueGroup second = league.groups().get(1);

        List<MatchResult> results = season.resultsOf(second);

        assertThat(results).extracting(MatchResult::round).containsExactly(1, 1, 2, 2);
        assertThat(results).extracting(MatchResult::home).containsExactly("b1", "b3", "b1", "b4");
    }

    @Test
    void aSeasonWithoutClosedRoundsHasNoResultsForAGroup() {
        League league = league();
        Season season = new Season(league);

        assertThat(season.resultsOf(league.groups().get(0))).isEmpty();
    }

    @Test
    void resultsOfAForeignGroupAreRefused() {
        Season season = new Season(league());
        LeagueGroup foreign = TestSquads.groupOfFour("Z", 1, "z1", "z2", "z3", "z4");

        assertThatThrownBy(() -> season.resultsOf(foreign))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("group is not part of the season league: Z-1");
    }

    private League league() {
        LeagueGroup first = TestSquads.groupOfFour("A", 1, "a1", "a2", "a3", "a4");
        LeagueGroup second = TestSquads.groupOfFour("B", 1, "b1", "b2", "b3", "b4");
        return new League(7L, List.of(first, second), null);
    }

    private List<MatchResult> resultsOfRound(int round) {
        List<MatchResult> results = new ArrayList<>();
        for (LeagueGroup group : league().groups()) {
            for (Fixture fixture : group.calendar().fixturesOf(round)) {
                results.add(new MatchResult(round, fixture.home(), fixture.away(), 1, 0));
            }
        }
        return results;
    }

    private void closeAllRounds(Season season) {
        for (int round = 1; round <= ROUND_COUNT; round++) {
            season.closeRound(resultsOfRound(round));
        }
    }
}
